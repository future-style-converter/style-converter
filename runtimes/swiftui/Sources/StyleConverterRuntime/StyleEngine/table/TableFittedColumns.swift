//
//  TableFittedColumns.swift
//  Wave 59 (lane L9) — the column widths of a table that has less room, or more,
//  than its cells want.
//
//  The text of a cell is broken into lines before any layout runs, so its column
//  has to be known first: a long sentence in a table was broken at the width of
//  the page and ran out at the right, and `width: 100%` lost whole columns.
//
//  The rule is css-tables-3 §3.9.3 as browsers have it. Four guesses, each wider
//  than the one before: every column at its least width; the percentages; the
//  declared widths; every column at its one-line width. A room between two
//  guesses takes the same share of the difference in every column; room beyond
//  the last one goes to the columns without a width, by their one-line widths.
//
//  Pure: numbers in, numbers out. TableCellExtents measures the cells.
//

import Foundation

enum TableFittedColumns {

    /// What one cell, or one column, asks for in px: least, on one line, and as declared.
    struct Want: Equatable {
        var least = 0.0
        var line = 0.0
        /// The width comes from a declaration in px.
        var fixed = false
        /// `width: 30%` as 30.
        var percent: Double?
        /// What the cell's `width` does not count: padding and borders, of a content box.
        var band = 0.0
    }

    /// The used width of every column. `room` is what the columns may take, `width`
    /// the declared table width without the gaps, nil for `auto`.
    static func widths(_ columns: [Want], room: Double, width: Double?) -> [Double] {
        let least = columns.map(\.least)
        let line = columns.map { max($0.least, $0.line) }
        // §3.9.1: an automatic table is as wide as its content, inside the room.
        let natural = columns.contains(where: { $0.percent != nil }) ? percentWidth(columns, line) : line.reduce(0, +)
        let target = max(width ?? min(natural, room), least.reduce(0, +))
        let share = columns.map { column in column.percent.map { max(column.least, target * $0 / 100) } }
        let guesses = [
            least,
            columns.indices.map { share[$0] ?? least[$0] },
            columns.indices.map { share[$0] ?? (columns[$0].fixed ? line[$0] : least[$0]) },
            columns.indices.map { share[$0] ?? line[$0] },
        ]
        for (small, large) in zip(guesses, guesses.dropFirst()) {
            let from = small.reduce(0, +), to = large.reduce(0, +)
            guard target < to else { continue }
            let part = max(0, target - from) / (to - from)
            return zip(small, large).map { $0 + ($1 - $0) * part }
        }
        return widened(guesses[3], columns, target)
    }

    /// Room beyond the last guess: for the automatic columns, else the declared, else all.
    private static func widened(_ widths: [Double], _ columns: [Want], _ target: Double) -> [Double] {
        let lack = target - widths.reduce(0, +)
        guard lack > 0 else { return widths }
        let automatic = columns.indices.filter { !columns[$0].fixed && columns[$0].percent == nil }
        let declared = columns.indices.filter { columns[$0].fixed && columns[$0].percent == nil }
        let open = !automatic.isEmpty ? automatic : (!declared.isEmpty ? declared : Array(columns.indices))
        let sum = open.reduce(0) { $0 + widths[$1] }
        var out = widths
        for c in open { out[c] += sum > 0 ? lack * widths[c] / sum : lack / Double(open.count) }
        return out
    }

    /// The width at which every percentage column holds its line, and the others the rest.
    private static func percentWidth(_ columns: [Want], _ line: [Double]) -> Double {
        var widest = 0.0, percent = 0.0, rest = 0.0
        for (column, px) in zip(columns, line) {
            guard let p = column.percent, p > 0 else { rest += px; continue }
            widest = max(widest, px * 100 / p)
            percent += p
        }
        // All 100 % are given away: whatever else there is asks for the whole room.
        guard percent < 100 else { return rest > 0 ? .greatestFiniteMagnitude : widest }
        return max(widest, rest * 100 / (100 - percent))
    }

    /// The columns' wants from the cells'. A spanning cell widens the columns it covers (§3.9.2).
    static func columns(_ grid: TableSpanGrid.Grid, cells: [Want], spacing: Double) -> [Want] {
        var plain = grid
        plain.tableWidth = nil
        let least = TableSpanGrid.columnWidths(plain, natural: cells.map(\.least), spacing: spacing)
        let line = TableSpanGrid.columnWidths(plain, natural: cells.map { max($0.least, $0.line) }, spacing: spacing)
        return (0..<grid.cols).map { c in
            let own = grid.cells.indices.filter { grid.cells[$0].col == c && grid.cells[$0].colSpan == 1 }
            return Want(least: least[c], line: line[c], fixed: own.contains { cells[$0].fixed },
                        percent: own.compactMap { cells[$0].percent }.max())
        }
    }
}
