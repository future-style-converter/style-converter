//
//  CollapsedBorderConflict.swift
//  Wave 57 (lane L11, U6) — border conflict resolution of the collapsing model
//  (CSS 2.1 §17.6.2.1) for the tables TableSpanGrid places. Wave 58 (L7 U2): also
//  for a table without a span, and with the borders of rows, groups and columns.
//
//  All boxes that touch a line and, on the outside, the table compete for every grid line.
//  Each box used to draw its own: css-tables/border-conflict-resolution showed
//  the red, dotted and dashed borders that lose. The rewrite hands every cell the
//  WINNER of each side and turns the table into a separated one with no spacing
//  and no border of its own. Every line belongs to ONE cell, whole: the one left of
//  or above it. (CSS splits it half and half; the content stands at the same place
//  either way, and one owner draws the crossings without a step.)
//
//  Twin of the Compose CollapsedBorderConflict.kt.
//

import SwiftUI

enum CollapsedBorderConflict {

    /// One declared border. Style NONE draws nothing and loses to everything.
    struct Edge: Equatable {
        let px: Double
        let style: String
        let color: IRValue?
    }

    /// The physical sides, in the wire's clockwise order.
    enum Side: String, CaseIterable {
        case top = "Top", right = "Right", bottom = "Bottom", left = "Left"
        /// The neighbour's side on the same line.
        var facing: Side {
            switch self {
            case .top: return .bottom
            case .bottom: return .top
            case .left: return .right
            case .right: return .left
            }
        }
    }

    /// §17.6.2.1 rule 3: the order of the styles at equal width, strongest first.
    private static let styleOrder =
        ["DOUBLE", "SOLID", "DASHED", "DOTTED", "RIDGE", "OUTSET", "GROOVE", "INSET"]

    /// `border-style: hidden` won: the line is not drawn, whoever else asks for it.
    private static let hidden = Edge(px: 0, style: "HIDDEN", color: nil)
    /// No border on this line.
    private static let nothing = Edge(px: 0, style: "NONE", color: nil)

    /// What resolve() replaces on the table and on every cell.
    static let borderTypes: Set<String> = Set(Side.allCases.flatMap { side in
        ["Width", "Style", "Color"].map { "Border\(side.rawValue)\($0)" }
    })
    /// The declarations of the collapsing model that end with this rewrite.
    private static let spacingTypes: Set<String> = ["BorderCollapse", "BorderSpacing"]

    /// §17.6.2.1. `stronger` is the edge the rules prefer when nothing else
    /// decides: the cell before the table, the left or upper cell before the other.
    static func winner(_ stronger: Edge?, _ weaker: Edge?) -> Edge? {
        if stronger?.style == "HIDDEN" || weaker?.style == "HIDDEN" { return hidden }   // rule 1
        // Rule 2: `none`, and a border without a width, loses.
        let painted = { (e: Edge?) -> Edge? in e.flatMap { styleOrder.contains($0.style) && $0.px > 0 ? $0 : nil } }
        guard let a = painted(stronger) else { return painted(weaker) }
        guard let b = painted(weaker) else { return a }
        if a.px != b.px { return a.px > b.px ? a : b }                                   // rule 3: the wider
        // Rule 3 again: the style; rule 4: the stronger origin or position.
        let rankA = styleOrder.firstIndex(of: a.style) ?? 0
        let rankB = styleOrder.firstIndex(of: b.style) ?? 0
        return rankB < rankA ? b : a
    }

    /// The declared border of `c` on `side`; nil when none is declared.
    static func edge(_ c: IRComponent, _ side: Side) -> Edge? {
        let value = { (part: String) in
            c.properties.last(where: { $0.type == "Border\(side.rawValue)\(part)" })?.data
        }
        let style = ValueExtractors.normalize(ValueExtractors.extractKeyword(value("Style")))
        guard !style.isEmpty else { return nil }
        // A painted style without a readable width is `medium`: 3 px (css-backgrounds-3 §3.3).
        let px = ValueExtractors.extractPx(value("Width")).map(Double.init) ?? 3
        return Edge(px: px, style: style, color: value("Color"))
    }

    /// Did `resolve` write this table? Its zero spacing says so, and nothing on
    /// the wire does: TableSpanGrid then places it without a span.
    static func isResolved(_ table: IRComponent) -> Bool {
        table.properties.last(where: { $0.type == "BorderSpacing" })?.data["lines"]?.stringValue == "resolved"
    }

    /// May the row, group or column box `c` be reduced to its borders? Anything
    /// that paints, positions or sizes would be lost with the box.
    private static func isBorderBand(_ c: IRComponent) -> Bool {
        guard (c.selectors ?? []).isEmpty, (c.media ?? []).isEmpty else { return false }
        // A row height counts when no cell says its own (§17.5.3): not modelled.
        let cells = (c.children ?? []).flatMap { child -> [IRComponent] in
            TableBoxTree.roleOf(child.properties, sourceTag: child.meta?.sourceTag) == .row ? (child.children ?? []) : [child]
        }
        let sized = !cells.isEmpty && cells.allSatisfy { $0.properties.contains { $0.type == "Height" } }
        return c.properties.allSatisfy { p in
            let word = ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data))
            switch p.type {
            case "Width", "Height": return sized || TableTrackSizes.isTrackSize(p, of: c)
                                                                          // else                          // a baked copy of what the cells say
            case "Position": return word == "STATIC" || TrackPaintsNothing.holds(p, on: c)
            case "OverflowX", "OverflowY": return TableOverflow.doesNothing(p)
            case "BackgroundColor":
                if case .srgb(_, _, _, let alpha) = extractColor(p.data) { return alpha == 0 }
                return false                                              // not surely transparent
            // Neither padding nor margin applies to these boxes (§8.3, §8.4).
            default: return borderTypes.contains(p.type) || InertInitialValue.isBoxSizing(p) || p.type.hasPrefix("Padding") || p.type.hasPrefix("Margin")
                || ["Display", "BoxSizing", "WillChange", "VerticalAlign"].contains(p.type) || TrackPaintsNothing.holds(p, on: c)
            }
        }
    }

    /// `table` with resolved borders, or nil when it is left alone: not
    /// collapsing, borders that CollapsedTableGeometry already shares, or a case
    /// one border per cell side cannot express. The result is a separated table,
    /// so it is never resolved twice.
    static func resolve(_ source: IRComponent) -> IRComponent? {
        let collapse = source.properties.last(where: { $0.type == "BorderCollapse" })?.data
        guard ValueExtractors.normalize(ValueExtractors.extractKeyword(collapse)) == "COLLAPSE" else { return nil }  // cheap
        let table = TableRowStyles.onCells(CollapsedTableBands.withRows(source))
        guard let grid = TableSpanGrid.slots(table, accepts: isBorderBand) else { return nil }
        // One border everywhere and no span: the overlap draws that already, unless the
        // columns have to be found (wave 59).
        let spans = grid.cells.contains { $0.rowSpan > 1 || $0.colSpan > 1 }
        // The overlap knows no mirrored columns, and (wave 63) no lines that stay when a cell sticks.
        if !spans, !TableSharedColumns.sticks(grid, table.children ?? []), !TableSpanGrid.isMirrored(table), !TableSharedColumns.fromText(table, grid), CollapsedTableGeometry.overlap(properties: table.properties, sourceTag: table.meta?.sourceTag,
                                                  children: table.children) != nil { return nil }
        // A baked `0px none` is no frame.
        let framed = Side.allCases.contains { side in edge(table, side).map { $0.px > 0 && $0.style != "NONE" } ?? false }
        // The table border lies half outside the declared width; that sum is not made here.
        if grid.tableWidth != nil && framed { return nil }
        var at: [TableSpanGrid.Slot: TableSpanGrid.Cell] = [:]                           // slot → cell
        for c in grid.cells {
            for y in c.row..<(c.row + c.rowSpan) {
                for x in c.col..<(c.col + c.colSpan) { at[.init(row: y, col: x)] = c }
            }
        }
        // An empty slot at the edge would leave a gap in the table's own border.
        if framed && at.count != grid.rows * grid.cols { return nil }
        var resolved: [String: [Side: Edge]] = [:]
        for c in grid.cells {
            for side in Side.allCases {
                guard let e = line(grid, at, c, side, edge(table, side)) else { return nil }
                resolved[c.component.id, default: [:]][side] = e
            }
        }
        // No line at all: nothing collapses, and the table keeps its ordinary path.
        guard spans || resolved.values.contains(where: { $0.values.contains { $0.px > 0 } }) else { return nil }
        // Cells stand on one upper line: unequal ones would shift them. (Lines at the sides: TableSpanGrid.Grid.outerGaps.)
        let tops = Set(grid.cells.filter { $0.row == 0 }.compactMap { resolved[$0.component.id]?[.top]?.px })
        guard tops.count <= 1 else { return nil }
        // Wave 60: in a right-to-left table the first column is the right one (CSS 2.1 §17.5), and what the grid calls
        // the left line of a cell is drawn on its right side.
        if TableSpanGrid.isMirrored(table) {
            resolved = resolved.mapValues { edges in
                Dictionary(uniqueKeysWithValues: edges.map { side, edge in (side == .left ? .right : side == .right ? .left : side, edge) })
            }
        }
        let kept = table.properties.filter { !borderTypes.contains($0.type) && !spacingTypes.contains($0.type) }
        let zero = IRProperty(type: "BorderSpacing", data: .object([
            "type": .string("single"), "px": .double(0), "lines": .string("resolved")]))
        // A column has no box (§17.2), but its width counts, and then the place of every other column counts, too.
        let sized = (table.children ?? []).contains(where: TableTrackSizes.sizesColumns)
        let boxes = (table.children ?? []).filter {
            TableBoxTree.roleOf($0.properties, sourceTag: $0.meta?.sourceTag) != .none
                || sized && TableBoxTree.generatesNoBoxes($0.meta?.sourceTag)
        }
        return table.with(properties: kept + [zero],
                          children: boxes.map { withBorders($0, resolved, align: nil) })
    }

    /// The border `cell` draws on `side`: the winner, if this cell owns the line;
    /// nil when the line is not uniform along the cell.
    private static func line(_ grid: TableSpanGrid.Grid, _ at: [TableSpanGrid.Slot: TableSpanGrid.Cell],
                             _ cell: TableSpanGrid.Cell, _ side: Side, _ tableEdge: Edge?) -> Edge? {
        let endRow = cell.row + cell.rowSpan, endCol = cell.col + cell.colSpan
        let horizontal = side == .top || side == .bottom
        let last = horizontal ? grid.rows : grid.cols                                    // the table's far line
        let n: Int                                                                       // the line's number
        switch side {
        case .top: n = cell.row
        case .bottom: n = endRow
        case .left: n = cell.col
        case .right: n = endCol
        }
        let along = horizontal ? cell.col..<endCol : cell.row..<endRow
        let leads = side == .right || side == .bottom                                    // left of / above the line
        let mine = edge(cell.component, side)
        var owned = true                                                                 // no neighbour draws it
        var winners: [Edge] = []
        for i in along {
            // The slot across the line (outside the table there is none).
            let slot = horizontal ? TableSpanGrid.Slot(row: leads ? n : n - 1, col: i)
                : TableSpanGrid.Slot(row: i, col: leads ? n : n - 1)
            let other = at[slot]
            if other != nil { owned = false }
            let facing = other.flatMap { edge($0.component, side.facing) }
            // Rule 4: cells, rows, row groups, columns, column groups, the table.
            var best = leads ? winner(mine, facing) : winner(facing, mine)
            let bands = horizontal ? grid.bands.onHorizontal(n, col: i, last: last)
                : grid.bands.onVertical(n, row: i, last: last)
            for band in bands { best = winner(best, edge(band.box, band.side)) }
            if n == 0 || n == last { best = winner(best, tableEdge) }
            winners.append(best ?? nothing)
        }
        guard let line = winners.first, winners.allSatisfy({ $0 == line }) else { return nil }
        if owned { return line }                                                         // the whole line is this cell's
        return leads ? line : nothing                                                    // one owner per line
    }

    /// `box` with the borders of `resolved` on every cell below it. The boxes
    /// between table and cell keep their display only; their `vertical-align`
    /// goes to the cells (HTML §15.3.8: `td { vertical-align: inherit }`).
    private static func withBorders(_ box: IRComponent, _ resolved: [String: [Side: Edge]],
                                    align: IRProperty?) -> IRComponent {
        let own = box.properties.last(where: { $0.type == "VerticalAlign" }) ?? align
        guard let edges = resolved[box.id] else {
            return box.with(properties: box.properties.filter { $0.type == "Display" || TableTrackSizes.isTrackSize($0, of: box) || TrackPaintsNothing.isSticky($0, on: box) },
                            children: box.children?.map { withBorders($0, resolved, align: own) })
        }
        var props = box.properties.filter { !borderTypes.contains($0.type) && $0.type != "VerticalAlign" }
        if let own { props.append(own) }
        for side in Side.allCases {
            guard let e = edges[side], e.px > 0 else { continue }                        // nothing to draw
            let name = "Border\(side.rawValue)"
            props.append(IRProperty(type: name + "Width", data: .object(["px": .double(e.px)])))
            props.append(IRProperty(type: name + "Style", data: .string(e.style)))
            if let color = e.color { props.append(IRProperty(type: name + "Color", data: color)) }  // absent: currentColor
        }
        return box.with(properties: props, children: box.children)
    }
}
