//
//  MulticolBoxNested.swift
//  StyleEngine/columns — wave 58 lane L4. Columns in a column, for MulticolBoxFlow.
//
//  css-multicol-1 §2 and css-multicol-2 (rows): the inner columns end where the
//  outer column ends and go on in the next one. MulticolBoxGate lists what is
//  admitted; there the places are Chrome's on 3694 random pages. Compose twin:
//  MulticolBoxNested.kt, same test rows.
//

import Foundation

extension MulticolBoxPass {
    /// A multicol container in a column: every outer column it reaches holds
    /// rows of its own columns.
    mutating func nested(_ box: Box, _ inner: MulticolBoxFlow.Inner, _ start: At, _ x: Double,
                         _ width: Double, _ room: Room, _ out: inout [Placed]) throws -> At {
        let eps = MulticolBoxFlow.eps
        // The rows so far; `left` is what a row still owes when its column ended.
        var rows: [(at: At, height: Double, left: Double)] = []
        func add(_ at: At) {
            let most = room.bottom(at.column) - at.y
            let owed = rows.last.map { $0.left > eps ? $0.left : nil } ?? nil
            guard let wanted = owed ?? inner.rowHeightPx else { rows.append((at, most, 0)); return }
            rows.append((at, min(wanted, most), max(0, wanted - most)))
        }
        func row(_ index: Int) -> (at: At, height: Double, left: Double) {
            while rows.count <= index {
                let last = rows[rows.count - 1]
                let next = At(column: last.at.column + 1, y: room.top(last.at.column + 1))
                guard let h = inner.rowHeightPx, last.left <= eps else { add(next); continue }
                // A further row that does not fit moves whole; only the first one is cut.
                let y = last.at.y + last.height + inner.rowGapPx
                add(y + h <= room.bottom(last.at.column) + eps ? At(column: last.at.column, y: y) : next)
            }
            return rows[index]
        }
        add(start)
        let count = Double(inner.count)
        let columnWidth = (width - (count - 1) * inner.gapPx) / count
        var content = box
        content.columns = nil
        let heights = try MulticolBoxFlow.rowHeights(
            content, count: inner.count, columnWidthPx: columnWidth, wraps: true,
            balance: !inner.fillAuto, balanceOpen: true) { row($0).height }
        var pass = MulticolBoxPass(columnWidthPx: columnWidth) { heights[min($0 / inner.count, heights.count - 1)] }
        let placed = try pass.run(content)
        lacks(pass.shortagePx)
        let last = heights.count - 1
        // Unbalanced columns of `auto` height are as high as their content.
        let filled = placed.filter { $0.column / inner.count == last }.map { $0.piece.y + $0.piece.height }.max()
        let auto = inner.fillAuto ? filled ?? 0 : heights[last]
        let used = inner.rowHeightPx == nil ? auto : row(last).height
        let end = At(column: row(last).at.column, y: row(last).at.y + used)
        var offset = 0.0
        var spans: [(column: Int, top: Double, height: Double)] = []
        for c in start.column...end.column {
            let top = c == start.column ? start.y : room.top(c)
            spans.append((c, top, (c == end.column ? end.y : room.bottom(c)) - top))
        }
        let full = spans.reduce(0) { $0 + $1.height }
        for s in spans {
            reach(s.column, s.top + s.height)
            out.append(Placed(column: s.column, piece: Piece(
                id: box.id, x: x, y: s.top, width: width, height: s.height, offsetPx: offset, fullPx: full)))
            offset += s.height
        }
        for p in placed {
            let place = row(p.column / inner.count).at
            var piece = p.piece
            piece.x += x + Double(p.column % inner.count) * (columnWidth + inner.gapPx)
            piece.y += place.y
            out.append(Placed(column: place.column, piece: piece))
        }
        return end
    }
}
