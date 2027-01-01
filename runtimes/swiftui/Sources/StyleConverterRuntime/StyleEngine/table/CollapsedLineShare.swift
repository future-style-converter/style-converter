//
//  CollapsedLineShare.swift
//  StyleEngine/table — wave 63: how wide a column is for CSS, and how wide its track is.
//
//  A cell of a collapsed table ends in the middle of its lines (CSS 2.1 §17.6.2). The tracks give each line whole to the
//  cell before it, and the outer one whole to the first cell (CollapsedBorderConflict). So the first track holds a whole
//  line more than its column. The room of the table is shared out between the columns: shared out between the tracks, the
//  first one got too much of it, and every line after it stood too far right.
//

import Foundation

extension TableSpanGrid.Grid {

    /// Per track what it holds beside its column: half the line at its end, and at its start half the outer line, or less
    /// the half that the track before it holds. The sum is the half of both outer lines, which belongs to the table.
    var lineShares: [Double] {
        guard resolved, cols > 0 else { return [Double](repeating: 0, count: cols) }
        let first: CollapsedBorderConflict.Side = isMirrored ? .right : .left
        var ends = [Double](repeating: 0, count: cols), start = 0.0
        for cell in cells {
            let last = cell.col + cell.colSpan - 1
            ends[last] = max(ends[last], CollapsedBorderConflict.edge(cell.component, first.facing)?.px ?? 0)
            if cell.col == 0 { start = max(start, CollapsedBorderConflict.edge(cell.component, first)?.px ?? 0) }
        }
        return ends.indices.map { c in (ends[c] + (c == 0 ? start : -ends[c - 1])) / 2 }
    }

    /// Per cell how far it stands inside its tracks at both ends of its row. The outer lines of all rows have one middle,
    /// and the widest makes the room (CSS 2.1 §17.6.2): beside a thicker one a cell ends in half the difference.
    var outerGaps: [(start: Double, end: Double)] {
        guard resolved else { return cells.map { _ in (0, 0) } }
        let first: CollapsedBorderConflict.Side = isMirrored ? .right : .left
        func line(_ cell: TableSpanGrid.Cell, _ side: CollapsedBorderConflict.Side) -> Double { CollapsedBorderConflict.edge(cell.component, side)?.px ?? 0 }
        let isLast = { (cell: TableSpanGrid.Cell) in cell.col + cell.colSpan == cols }
        let start = cells.filter { $0.col == 0 }.map { line($0, first) }.max() ?? 0
        let end = cells.filter(isLast).map { line($0, first.facing) }.max() ?? 0
        return cells.map { cell in
            (cell.col == 0 ? (start - line(cell, first)) / 2 : 0, isLast(cell) ? (end - line(cell, first.facing)) / 2 : 0)
        }
    }
}

extension TableFittedColumns.Want {
    /// The same with `px` beside the cell.
    func wider(by px: Double) -> TableFittedColumns.Want {
        var out = self
        (out.least, out.line, out.declared, out.band) = (least + px, line + px, declared + px, band + px)
        return out
    }

    /// The same without `px` of lines that belong to others.
    func less(_ px: Double) -> TableFittedColumns.Want {
        var out = self
        (out.least, out.line, out.declared) = (max(0, least - px), max(0, line - px), max(0, declared - px))
        return out
    }
}
