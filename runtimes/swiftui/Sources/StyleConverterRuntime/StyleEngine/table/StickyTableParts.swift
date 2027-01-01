//
//  StickyTableParts.swift
//  StyleEngine/table — wave 63: the sticky cells, rows and groups of a table on shared tracks.
//
//  TableSpanLayout has cells and no boxes for rows and groups. So whatever sticks is handed to the cells in it, each with
//  the place of the whole part (`Area`): a cell with a rowspan is longer than its row, and a lower row of a two-row head
//  must stop with the upper one. A moved part is painted over the table as one stacking context (CSS 2.1 Appendix E), and
//  what belongs to the table stays behind: its collapsed lines, and the colour of a row whose `th` alone sticks.
//
//  Pure. StickyTable draws it.
//

import SwiftUI

struct StickyTableParts {

    /// Tracks of the table.
    struct Area: Equatable {
        let rows, cols: Range<Int>
        init(rows: Range<Int>, cols: Range<Int>) { (self.rows, self.cols) = (rows, cols) }
        init(_ cell: TableSpanGrid.Cell) { self.init(rows: cell.row..<(cell.row + cell.rowSpan), cols: cell.col..<(cell.col + cell.colSpan)) }
    }

    /// A group, a row or a cell that is painted by itself; it sticks when it has insets.
    struct Part {
        let box: IRComponent
        let area: Area
        let level: Double
        let insets: StickyInsets?
    }

    let parts: [Part]
    /// The cells with a sticky box in them: it is held by the edges of the cell.
    let holders: [Int]
    /// Per cell the parts it is in, outermost first.
    let chains: [[Int]]
    /// Per cell how many of those also move the colour of its row or group, where not all of them do; else nil.
    let grounds: [Int?]
    let order: [TableCellLayers.Layer]

    /// The parts that move `layer`. The collapsed lines are the table's (CSS 2.1 §17.6.2).
    func movers(_ layer: TableCellLayers.Layer) -> [Int] {
        let all: [Int]
        switch layer {
        case .box(let i), .content(let i), .whole(let i): all = chains[i]
        case .ground(let i): all = Array(chains[i].prefix(grounds[i] ?? 0))
        case .lines, .area: all = []
        }
        return all.filter { parts[$0].insets != nil }
    }

    /// Does `cell` stick by itself?
    func isMoved(_ cell: IRComponent) -> Bool { parts.contains { $0.box.id == cell.id && $0.insets != nil } }

    /// nil for a table in which nothing sticks. `insets` reads a box that may stick, nil for one that stays.
    /// `always`: also a table that only has positioned cells.
    static func of(_ grid: TableSpanGrid.Grid, _ force: PlacedInForce, always: Bool = false, insets: (IRComponent) -> StickyInsets?) -> StickyTableParts? {
        let wide = 0..<grid.cols
        var parts: [Part] = [], ofGroup: [Int: Int] = [:], ofRow: [Int: Int] = [:]
        func add(_ written: IRComponent, _ area: Area) -> Int? {
            let box = force.of(written)
            // Its own level: a plain part does not take the one of what is inside.
            let level = StickyPaint.level(box.withChildren(nil))
            guard level != 0 || StickyPaint.isSticky(box) else { return nil }
            parts.append(Part(box: box, area: area, level: level, insets: StickyPaint.isSticky(box) ? insets(box) : nil))
            return parts.count - 1
        }
        for band in grid.bands.groups where !band.range.isEmpty {
            guard let n = add(band.box, Area(rows: band.range, cols: wide)) else { continue }
            for row in band.range { ofGroup[row] = n }
        }
        for band in grid.bands.rows {
            if let n = add(band.box, Area(rows: band.range, cols: wide)) { ofRow[band.range.lowerBound] = n }
        }
        var chains: [[Int]] = [], grounds: [Int?] = []
        for cell in grid.cells {
            let chain = [ofGroup[cell.row], ofRow[cell.row], add(cell.component, Area(cell))].compactMap { $0 }
            chains.append(chain)
            // The colour moves with its owner and with what is around that.
            let owner = cell.component.meta?.groundOf
            let isRow = owner != nil && owner == grid.bands.rows.first { $0.range.contains(cell.row) }?.box.id
            let around = [ofGroup[cell.row], isRow ? ofRow[cell.row] : nil].compactMap { $0 }
            let moves = { (n: Int) in parts[n].insets != nil }
            grounds.append(owner != nil && chain.filter(moves).count > around.filter(moves).count ? around.count : nil)
        }
        let holders = grid.cells.indices.filter { StickyLimit.reaches(grid.cells[$0].component.children ?? []) }
        guard always && !parts.isEmpty || !holders.isEmpty || parts.contains(where: { $0.insets != nil }) else { return nil }
        let plan = StickyTableParts(parts: parts, holders: holders, chains: chains, grounds: grounds, order: [])
        return StickyTableParts(parts: parts, holders: holders, chains: chains, grounds: grounds, order: plan.joined(plan.painted(TableCellLayers.order(grid)), grid, force))
    }

    /// `layers` with one layer for every cell that is painted as a whole.
    private func joined(_ layers: [TableCellLayers.Layer], _ grid: TableSpanGrid.Grid, _ force: PlacedInForce) -> [TableCellLayers.Layer] {
        let wholes = Set(grid.cells.indices.filter { i in
            let cell = grid.cells[i].component
            return chains[i].contains { parts[$0].box.id == cell.id } && Self.isWhole(force.of(cell), force)
        })
        return layers.compactMap { layer in
            switch layer {
            case .box(let i) where wholes.contains(i): return .whole(i)
            case .content(let i) where wholes.contains(i): return nil
            default: return layer
            }
        }
    }

    /// Back to front: the table's own layers, and between them the parts, each as a whole. `base` is the order in which
    /// nothing sticks.
    private func painted(_ base: [TableCellLayers.Layer]) -> [TableCellLayers.Layer] {
        let lines = base.filter { if case .lines = $0 { return true } else { return false } }
        return painted(Array(chains.indices), base, depth: 0, lines: Set(lines.map(\.cell)))
    }

    private func painted(_ cells: [Int], _ base: [TableCellLayers.Layer], depth: Int, lines: Set<Int>) -> [TableCellLayers.Layer] {
        let deeper = Dictionary(grouping: cells.filter { chains[$0].count > depth }) { chains[$0][depth] }
        let own = Set(cells.filter { chains[$0].count == depth })
        let plain = cells.filter { grounds[$0] == depth }.map(TableCellLayers.Layer.ground) + base.filter { layer in
            if case .lines(let i) = layer { return lines.contains(i) }
            return own.contains(layer.cell)
        }
        // Equal levels keep the order of the document, which is the one the parts were found in for each kind; a row comes
        // before what is in it.
        let units = deeper.keys.sorted { (parts[$0].level, first($0), $0) < (parts[$1].level, first($1), $1) }
        let layers = units.map { n in (parts[n].level, painted(deeper[n] ?? [], base, depth: depth + 1, lines: [])) }
        return layers.filter { $0.0 < 0 }.flatMap(\.1) + plain + layers.filter { $0.0 >= 0 }.flatMap(\.1)
    }

    /// The first cell of a part.
    private func first(_ n: Int) -> Int { chains.firstIndex { $0.contains(n) } ?? 0 }
}

extension StickyTableParts {

    /// Ground and text of a cell are two layers, and the second is as high as the text. That is wrong where something is
    /// done to the cell as one box: it fades, turns, throws a shadow, stands beside its place, has an outline, or holds an
    /// absolute box, which counts from the edges of the cell (css-position-3 §2.1).
    static func isWhole(_ cell: IRComponent, _ force: PlacedInForce) -> Bool {
        let effects = cell.properties.filter { !["Position", "ZIndex"].contains($0.type) }
        if StackingContext.establishes(effects) || StickyLimit.mayTurn(cell) { return true }
        if cell.properties.contains(where: { $0.type.hasPrefix("Outline") }) { return true }
        let position = StickyPaint.position(cell)
        if position == "RELATIVE", cell.properties.contains(where: { StickyInsets.types.contains($0.type) }) { return true }
        // A `::before` or `::after` that is absolute is a child by now (PositionedPseudo).
        return ["RELATIVE", "STICKY"].contains(position) && holdsAbsolute(cell, force)
    }

    /// The cell as one box. The collapsed lines are the table's, so they are only room, and its colour ends at them.
    static func whole(_ cell: IRComponent, _ grid: TableSpanGrid.Grid) -> IRComponent {
        guard grid.resolved else { return cell }
        let colours = CollapsedBorderConflict.Side.allCases.map { "Border\($0.rawValue)Color" }
        let sides = CollapsedBorderConflict.Side.allCases.filter { CollapsedBorderConflict.edge(cell, $0) != nil }
        return cell.withProperties(cell.properties.filter { !colours.contains($0.type) }
            + sides.map { IRProperty(type: "Border\($0.rawValue)Color", data: TableSpanGrid.transparent) }
            + [IRProperty(type: "BackgroundClip", data: .array([.string("PADDING_BOX")]))])
    }

    /// The cell as its content layer, without what its part does for it. It stays positioned, for the boxes in it.
    static func resting(_ cell: IRComponent) -> IRComponent {
        let own = cell.properties.filter { !StickyInsets.types.contains($0.type) }
        return cell.with(properties: own.map { $0.type == "Position" ? IRProperty(type: "Position", data: .string("RELATIVE")) : $0 },
                         children: cell.children)
    }

    /// Does an absolute box in the row or group `part` count from that? No cell can carry it.
    static func holdsAbsolute(_ part: IRComponent, _ force: PlacedInForce) -> Bool {
        (part.children ?? []).contains { written in
            let box = force.of(written)
            if ComponentRenderer.isOutOfFlow(box) { return true }
            // Below a box that contains absolute boxes there is none left (css-position-3 §2.1).
            return !StickyScroller.containsAbsolute(box) && !force.moves(box) && holdsAbsolute(box, force)
        }
    }

    /// From the table's outer box to the edges a sticky part cannot pass: its border and its padding, and of a collapsed
    /// table half of the outer lines (CSS 2.1 §17.6.2). The spacing of the borders is not taken off, as in browsers.
    static func bands(_ table: IRComponent, _ style: ComponentStyle) -> EdgeInsets {
        // With a caption the outer box is the one around both (TableCaptionWrapper).
        guard let grid = (table.children ?? []).first(where: TableCaptionWrapper.isGrid) else { return edges(table, style) }
        let used = CollapsedBorderConflict.resolve(grid) ?? grid
        return edges(used, StyleBuilder.build(from: used.properties))
    }

    private static func edges(_ table: IRComponent, _ style: ComponentStyle) -> EdgeInsets {
        var out = StyleBuilder.backgroundBoxInsets(style, contentBox: true)
        guard CollapsedBorderConflict.isResolved(table), let grid = TableSpanGrid.of(table) else { return out }
        let half = halfLines(grid, Area(rows: 0..<grid.rows, cols: 0..<grid.cols))
        // `leading` is the left side here, and what the grid calls the left line of a mirrored table is on its right.
        let isMirrored = TableSpanGrid.isMirrored(table)
        return out + EdgeInsets(top: half.top, leading: isMirrored ? half.trailing : half.leading,
                                bottom: half.bottom, trailing: isMirrored ? half.leading : half.trailing)
    }

    /// CSS 2.1 §17.6.2: the box of a cell ends in the middle of its collapsed lines. The tracks give every line whole to the
    /// cell before it, the first ones to the first cells. So this is what `area` has too much of on each side (less than 0:
    /// too little); `leading` is the side of the first column.
    static func halfLines(_ grid: TableSpanGrid.Grid, _ area: Area) -> EdgeInsets {
        guard grid.resolved else { return EdgeInsets() }
        func half(_ side: (TableSpanGrid.Cell) -> EdgeInsets, _ edge: KeyPath<EdgeInsets, CGFloat>, _ touches: (Area) -> Bool) -> CGFloat {
            (grid.cells.filter { touches(Area($0)) }.map { side($0)[keyPath: edge] }.max() ?? 0) / 2
        }
        let lines = { (cell: TableSpanGrid.Cell) in ownLines(cell.component, grid) }
        let rows = { (a: Area) in a.rows.overlaps(area.rows) }, cols = { (a: Area) in a.cols.overlaps(area.cols) }
        return EdgeInsets(
            top: area.rows.lowerBound == 0 ? half(lines, \.top) { $0.rows.lowerBound == 0 && cols($0) }
                : -half(lines, \.bottom) { $0.rows.upperBound == area.rows.lowerBound && cols($0) },
            // The outer lines at the sides have one middle in all rows (TableSpanGrid.Grid.outerGaps).
            leading: area.cols.lowerBound == 0 ? half(lines, \.leading) { $0.cols.lowerBound == 0 }
                : -half(lines, \.trailing) { $0.cols.upperBound == area.cols.lowerBound && rows($0) },
            bottom: half(lines, \.bottom) { $0.rows.upperBound == area.rows.upperBound && cols($0) },
            trailing: half(lines, \.trailing) { $0.cols.upperBound == area.cols.upperBound && (area.cols.upperBound == grid.cols || rows($0)) })
    }

    /// The room of the lines that `cell` draws, `leading` on the side of the first column.
    static func ownLines(_ cell: IRComponent, _ grid: TableSpanGrid.Grid) -> EdgeInsets {
        guard grid.resolved else { return EdgeInsets() }
        func px(_ side: CollapsedBorderConflict.Side) -> CGFloat { CGFloat(CollapsedBorderConflict.edge(cell, side)?.px ?? 0) }
        return EdgeInsets(top: px(.top), leading: px(grid.isMirrored ? .right : .left), bottom: px(.bottom), trailing: px(grid.isMirrored ? .left : .right))
    }
}
