//
//  CollapsedBorderConflict.swift
//  Wave 57 (lane L11, U6) — border conflict resolution of the collapsing model
//  (CSS 2.1 §17.6.2.1) for the tables TableSpanGrid places.
//
//  Two neighbours and, on the outside, the table compete for every grid line.
//  Each box used to draw its own: css-tables/border-conflict-resolution showed
//  the red, dotted and dashed borders that lose. The rewrite hands every cell the
//  WINNER of each side and turns the table into a separated one with no spacing
//  and no border of its own. Every line belongs to ONE cell, whole: the one left of
//  or above it. (CSS splits it half and half; the content stands at the same place
//  either way, and one owner draws the crossings without a step.)
//
//  Twin of the Compose CollapsedBorderConflict.kt.
//

import Foundation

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
    private static let borderTypes: Set<String> = Set(Side.allCases.flatMap { side in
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
    private static func edge(_ c: IRComponent, _ side: Side) -> Edge? {
        let value = { (part: String) in
            c.properties.last(where: { $0.type == "Border\(side.rawValue)\(part)" })?.data
        }
        let style = ValueExtractors.normalize(ValueExtractors.extractKeyword(value("Style")))
        guard !style.isEmpty else { return nil }
        // A painted style without a readable width is `medium`: 3 px (css-backgrounds-3 §3.3).
        let px = ValueExtractors.extractPx(value("Width")).map(Double.init) ?? 3
        return Edge(px: px, style: style, color: value("Color"))
    }

    /// `table` with resolved borders, or nil when it is left alone: not
    /// collapsing, no span, or a case one border per cell side cannot express.
    /// The result is a separated table, so it is never resolved twice.
    static func resolve(_ table: IRComponent) -> IRComponent? {
        let collapse = table.properties.last(where: { $0.type == "BorderCollapse" })?.data
        guard ValueExtractors.normalize(ValueExtractors.extractKeyword(collapse)) == "COLLAPSE",   // cheap test first
              let grid = TableSpanGrid.of(table) else { return nil }
        let framed = Side.allCases.contains { edge(table, $0) != nil }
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
        // Cells stand on one left and one upper line: unequal outer borders would shift them.
        let lefts = Set(grid.cells.filter { $0.col == 0 }.compactMap { resolved[$0.component.id]?[.left]?.px })
        let tops = Set(grid.cells.filter { $0.row == 0 }.compactMap { resolved[$0.component.id]?[.top]?.px })
        guard lefts.count <= 1, tops.count <= 1 else { return nil }
        let kept = table.properties.filter { !borderTypes.contains($0.type) && !spacingTypes.contains($0.type) }
        let zero = IRProperty(type: "BorderSpacing", data: .object(["type": .string("single"), "px": .double(0)]))
        return table.with(properties: kept + [zero],
                          children: table.children?.map { withBorders($0, resolved) })
    }

    /// The border `cell` draws on `side`: the winner, if this cell owns the line;
    /// nil when the line is not uniform along the cell.
    private static func line(_ grid: TableSpanGrid.Grid, _ at: [TableSpanGrid.Slot: TableSpanGrid.Cell],
                             _ cell: TableSpanGrid.Cell, _ side: Side, _ tableEdge: Edge?) -> Edge? {
        let endRow = cell.row + cell.rowSpan, endCol = cell.col + cell.colSpan
        let outer: Bool
        let beyond: [TableSpanGrid.Slot]                                                 // the slots across the line
        switch side {
        case .top:
            outer = cell.row == 0
            beyond = (cell.col..<endCol).map { .init(row: cell.row - 1, col: $0) }
        case .bottom:
            outer = endRow == grid.rows
            beyond = (cell.col..<endCol).map { .init(row: endRow, col: $0) }
        case .left:
            outer = cell.col == 0
            beyond = (cell.row..<endRow).map { .init(row: $0, col: cell.col - 1) }
        case .right:
            outer = endCol == grid.cols
            beyond = (cell.row..<endRow).map { .init(row: $0, col: endCol) }
        }
        let mine = edge(cell.component, side)
        if outer { return winner(mine, tableEdge) ?? nothing }                           // the whole line is this cell's
        let leads = side == .right || side == .bottom                                    // left of / above the line
        let winners = beyond.map { slot -> Edge in
            let other = at[slot].flatMap { edge($0.component, side.facing) }
            return (leads ? winner(mine, other) : winner(other, mine)) ?? nothing
        }
        guard let line = winners.first, winners.allSatisfy({ $0 == line }) else { return nil }
        if beyond.allSatisfy({ at[$0] == nil }) { return line }                          // no neighbour owns it
        return leads ? line : nothing                                                    // one owner per line
    }

    /// `box` with the borders of `resolved` on every cell below it.
    private static func withBorders(_ box: IRComponent, _ resolved: [String: [Side: Edge]]) -> IRComponent {
        guard let edges = resolved[box.id] else {
            return box.with(properties: box.properties, children: box.children?.map { withBorders($0, resolved) })
        }
        var props = box.properties.filter { !borderTypes.contains($0.type) }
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
