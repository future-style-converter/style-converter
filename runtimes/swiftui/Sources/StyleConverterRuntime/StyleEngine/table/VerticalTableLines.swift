//
//  VerticalTableLines.swift
//  StyleEngine/table — wave 58 (lane L6): the collapsed borders of a VERTICAL
//  table (CSS 2.1 §17.6.2).
//
//  Every grid line has one border, the winner of all boxes that touch it
//  (§17.6.2.1), and it lies half on each side of the line: a cell keeps half of
//  each of its lines free, the table half of its outer ones. So in css-tables/
//  collapsed-border-vertical-rtl-overflow the 40 px lines of one row reach past
//  the 2 px lines of the other. A border per cell cannot say that; the lines are
//  boxes of their own here, drawn over the backgrounds and under the contents.
//
//  Compose twin: table/VerticalTableLines.kt.
//

import Foundation

struct VerticalTableLines {
    typealias Edge = CollapsedBorderConflict.Edge
    typealias Side = CollapsedBorderConflict.Side

    /// `rows[r][c]` is the line before row r (after the last one for r = count)
    /// along column c. Nil: no border.
    let rows: [[Edge?]]
    /// `cols[r][c]` is the line before column c along row r.
    let cols: [[Edge?]]

    /// One painted stretch of a line, on the flow axes.
    struct Segment {
        let edge: Edge
        let betweenRows: Bool
        let inlineFrom: Double, inlineTo: Double
        let blockFrom: Double, blockTo: Double
    }

    /// The physical names of the flow sides.
    struct Sides {
        let blockStart: Side, blockEnd: Side, inlineStart: Side, inlineEnd: Side
        init(_ s: VerticalFlowSides) {
            blockStart = s.blockStartRight ? .right : .left
            blockEnd = s.blockStartRight ? .left : .right
            inlineStart = s.inlineStartBottom ? .bottom : .top
            inlineEnd = s.inlineStartBottom ? .top : .bottom
        }
    }

    /// The table's own frame: half of its widest outer line on each side.
    var blockStart: Double { (rows.first ?? []).map(Self.half).max() ?? 0 }
    var blockEnd: Double { (rows.last ?? []).map(Self.half).max() ?? 0 }
    var inlineStart: Double { cols.map { Self.half($0.first ?? nil) }.max() ?? 0 }
    var inlineEnd: Double { cols.map { Self.half($0.last ?? nil) }.max() ?? 0 }

    private static func half(_ e: Edge?) -> Double { (e?.px ?? 0) / 2 }

    /// The winner of every line. `table` is the table with its used declarations.
    init(_ grid: VerticalTableGrid.Grid, table: IRComponent) {
        let s = Sides(grid.sides)
        let last = grid.rows
        // §17.6.2.1 rule 4: cell, row, row group, table; of two alike, the one at the start.
        let best = { (edges: [Edge?]) -> Edge? in
            var out: Edge?
            for e in edges { out = CollapsedBorderConflict.winner(out, e) }
            return out
        }
        let edge = { (c: IRComponent?, side: Side) -> Edge? in c.flatMap { CollapsedBorderConflict.edge($0, side) } }
        var rows: [[Edge?]] = []
        for r in 0...last {
            let over = r > 0 ? grid.rowBoxes[r - 1] : nil, under = r < last ? grid.rowBoxes[r] : nil
            let groupOver = r > 0 ? grid.groupOf[r - 1] : nil, groupUnder = r < last ? grid.groupOf[r] : nil
            // Between two rows of one group the group has no edge.
            let sameGroup = groupOver != nil && groupOver?.id == groupUnder?.id
            var line: [Edge?] = []
            for c in 0..<grid.cols {
                var edges = [edge(grid.at(r - 1, c)?.component, s.blockEnd), edge(grid.at(r, c)?.component, s.blockStart)]
                edges += [edge(over, s.blockEnd), edge(under, s.blockStart)]
                if !sameGroup { edges += [edge(groupOver, s.blockEnd), edge(groupUnder, s.blockStart)] }
                if r == 0 { edges.append(edge(table, s.blockStart)) }
                if r == last { edges.append(edge(table, s.blockEnd)) }
                line.append(best(edges))
            }
            rows.append(line)
        }
        var cols: [[Edge?]] = []
        for r in 0..<last {
            let outer: [IRComponent?] = [grid.rowBoxes[r], grid.groupOf[r], table]
            var line: [Edge?] = []
            for c in 0...grid.cols {
                var edges = [edge(grid.at(r, c - 1)?.component, s.inlineEnd), edge(grid.at(r, c)?.component, s.inlineStart)]
                if c == 0 { edges += outer.map { edge($0, s.inlineStart) } }
                if c == grid.cols { edges += outer.map { edge($0, s.inlineEnd) } }
                line.append(best(edges))
            }
            cols.append(line)
        }
        self.rows = rows
        self.cols = cols
    }

    /// `cell` with the room its half lines take, as borders that paint nothing.
    func inset(_ cell: VerticalTableGrid.Cell, _ sides: VerticalFlowSides) -> IRComponent {
        let s = Sides(sides), r = cell.row, c = cell.col
        let room = [(s.blockStart, rows[r][c]), (s.blockEnd, rows[r + 1][c]),
                    (s.inlineStart, cols[r][c]), (s.inlineEnd, cols[r][c + 1])]
        var props = Self.withoutBorder(cell.component.properties)
        for (side, e) in room where Self.half(e) > 0 {
            let name = "Border\(side.rawValue)"
            props.append(IRProperty(type: name + "Width", data: .object(["px": .double(Self.half(e))])))
            props.append(IRProperty(type: name + "Style", data: .string("SOLID")))
            props.append(IRProperty(type: name + "Color", data: TableSpanGrid.transparent))
        }
        return cell.component.with(properties: props, children: cell.component.children)
    }

    static func withoutBorder(_ properties: [IRProperty]) -> [IRProperty] {
        properties.filter { !CollapsedBorderConflict.borderTypes.contains($0.type) }
    }

    /// Every line with a border, the weakest first, so that a stronger one covers it where they cross.
    func segments(rowTracks: VerticalTableGrid.Tracks, colTracks: VerticalTableGrid.Tracks) -> [Segment] {
        var out: [Segment] = []
        // The crossing lines at a corner; nil outside the table.
        let col = { (r: Int, c: Int) -> Edge? in cols.indices.contains(r) ? cols[r][c] : nil }
        let row = { (r: Int, c: Int) -> Edge? in rows[r].indices.contains(c) ? rows[r][c] : nil }
        for r in rows.indices {
            for c in rows[r].indices {
                guard let e = rows[r][c], e.px > 0 else { continue }
                let at = rowTracks.line(r), end = colTracks.starts[c] + colTracks.sizes[c]
                out.append(Segment(edge: e, betweenRows: true,
                                   inlineFrom: colTracks.line(c) - reach(e, col(r - 1, c), col(r, c)),
                                   inlineTo: end + reach(e, col(r - 1, c + 1), col(r, c + 1)),
                                   blockFrom: at - e.px / 2, blockTo: at + e.px / 2))
            }
        }
        for r in cols.indices {
            for c in cols[r].indices {
                guard let e = cols[r][c], e.px > 0 else { continue }
                let at = colTracks.line(c), end = rowTracks.starts[r] + rowTracks.sizes[r]
                out.append(Segment(edge: e, betweenRows: false,
                                   inlineFrom: at - e.px / 2, inlineTo: at + e.px / 2,
                                   blockFrom: rowTracks.starts[r] - reach(e, row(r, c - 1), row(r, c)),
                                   blockTo: end + reach(e, row(r + 1, c - 1), row(r + 1, c))))
            }
        }
        // Equals keep their order (Swift's sort alone does not promise it).
        return out.enumerated()
            .sorted { $0.element.edge.px == $1.element.edge.px ? $0.offset < $1.offset : $0.element.edge.px < $1.element.edge.px }
            .map(\.element)
    }

    /// How far a stretch goes past a crossing: over it, or back from a wider line.
    private func reach(_ e: Edge, _ a: Edge?, _ b: Edge?) -> Double {
        let widest = max(Self.half(a), Self.half(b))
        return widest * 2 > e.px ? -widest : widest
    }
}
