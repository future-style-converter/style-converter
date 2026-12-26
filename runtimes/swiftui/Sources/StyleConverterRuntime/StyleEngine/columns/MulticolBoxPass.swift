//
//  MulticolBoxPass.swift
//  StyleEngine/columns — wave 58 lane L4. The walk behind MulticolBoxFlow.
//

import Foundation

/// Lays boxes through columns of the given heights and records the pieces and
/// the numbers that balancing needs. One value is one walk.
///
/// A position is (column, y). A box with a declared height ends where that
/// height ends; its children go on from its start on their own, so content that
/// is taller than its parent runs into further columns beside the parent's next
/// sibling (css-break-3 §4.4, "parallel fragmentation flows").
struct MulticolBoxPass {
    typealias Box = MulticolBoxFlow.Box
    typealias Piece = MulticolBoxFlow.Piece
    typealias Refused = MulticolBoxFlow.Refused

    struct At { var column: Int, y: Double }

    /// The part of each column that content may use: less inside a cloned border.
    struct Room { var top: (Int) -> Double, bottom: (Int) -> Double }

    /// A piece, with x and y counted from its column.
    struct Placed { var column: Int, piece: Piece }

    private static let maxColumns = 400

    let columnWidthPx: Double
    let heightOf: (Int) -> Double

    private(set) var columnsUsed = 0
    /// The smallest extra column height that would let something more fit.
    private(set) var shortagePx = Double.infinity
    /// How far down each column is used, and the tallest thing in it that must stay whole.
    private var runs: [Int: Double] = [:]
    private var whole: [Int: Double] = [:]

    init(columnWidthPx: Double, heightOf: @escaping (Int) -> Double) {
        self.columnWidthPx = columnWidthPx
        self.heightOf = heightOf
    }

    var tallestPx: Double { runs.values.max() ?? 0 }
    func runs(from column: Int) -> [Double] {
        column < columnsUsed ? (column..<columnsUsed).map { runs[$0] ?? 0 } : []
    }
    func whole(from column: Int) -> Double { whole.filter { $0.key >= column }.values.max() ?? 0 }

    mutating func run(_ root: Box) throws -> [Placed] {
        var out: [Placed] = []
        _ = try children(root, At(column: 0, y: 0), 0, columnWidthPx, Room(top: { _ in 0 }, bottom: heightOf), &out)
        return out
    }

    mutating func reach(_ column: Int, _ y: Double) {
        columnsUsed = max(columnsUsed, column + 1)
        runs[column] = max(runs[column] ?? 0, y)
    }

    mutating func lacks(_ px: Double) {
        if px > MulticolBoxFlow.eps { shortagePx = min(shortagePx, px) }
    }

    private mutating func place(_ box: Box, _ start: At, _ x: Double, _ width: Double, _ room: Room,
                                _ out: inout [Placed]) throws -> At {
        let eps = MulticolBoxFlow.eps
        if box.absolute {
            // Its containing block lies outside the columns: it is not cut.
            out.append(Placed(column: start.column, piece: Piece(
                id: box.id, x: x, y: start.y, width: width, height: box.blockSize,
                offsetPx: 0, fullPx: box.blockSize)))
            return start
        }
        var column = start.column, y = start.y
        if box.breakBefore && (column > 0 || y > 0) { column += 1; y = room.top(column) }
        let lead = Self.leadPx(box)
        if lead > 0 { lacks(y + lead - room.bottom(column)) }
        // No break between a border and the first content behind it, so a
        // border alone at the end of a column moves too.
        let bands = box.top + box.bottom > 0 && !box.avoid && !box.whole
            && box.inFlow.contains { $0.blockSize > 0 }
        let fits = y + lead <= room.bottom(column) + (bands ? -eps : eps)
        if lead > 0 && !fits && y > room.top(column) + eps { column += 1; y = room.top(column) }
        if lead > room.bottom(column) - room.top(column) + eps {
            throw Refused(reason: "a whole box taller than its column")
        }
        whole[column] = max(whole[column] ?? 0, lead)
        if box.whole {
            reach(column, y + box.blockSize)
            out += Self.wholePieces(box, x: x, y: y, width: width).map { Placed(column: column, piece: $0) }
            return At(column: column, y: y + box.blockSize)
        }
        if let inner = box.columns {
            return try nested(box, inner, At(column: column, y: y), x, width, room, &out)
        }
        let innerX = x + box.left, innerWidth = width - box.left - box.right
        let from = At(column: column, y: y + box.top)
        // The box paints below its content: its pieces go first, once its end is known.
        let slot = out.count
        let end: At
        if box.clone {
            let inside = Self.cloned(box, room, lastColumn: .max)
            if let height = box.height {
                end = try advance(from, height, inside)
                // Behind the last piece there is no cloned border to leave room for.
                _ = try children(box, from, innerX, innerWidth,
                                 Self.cloned(box, room, lastColumn: end.column), &out)
            } else {
                end = try children(box, from, innerX, innerWidth, inside, &out)
            }
        } else {
            let declared = try box.height.map { try advance(from, $0, room) }
            let content = try children(box, from, innerX, innerWidth, room, &out)
            end = declared ?? content
            if box.bottom > 0 && end.y + box.bottom > room.bottom(end.column) + eps {
                throw Refused(reason: "a column edge in the closing border or padding")
            }
        }
        let last = At(column: end.column, y: end.y + box.bottom)
        let spans = (column...last.column).map { c -> (column: Int, top: Double, height: Double) in
            let top = c == column ? y : room.top(c)
            return (c, top, (c == last.column ? last.y : room.bottom(c)) - top)
        }
        let full = spans.reduce(0) { $0 + $1.height }
        var offset = 0.0
        var pieces: [Placed] = []
        for s in spans {
            pieces.append(Placed(column: s.column, piece: Piece(
                id: box.id, x: x, y: s.top, width: width, height: s.height,
                offsetPx: box.clone ? 0 : offset, fullPx: box.clone ? s.height : full)))
            offset += s.height
        }
        out.insert(contentsOf: pieces, at: slot)
        if full > 0 { reach(last.column, last.y) }
        return last
    }

    /// The room inside a cloned border, whose box ends in `lastColumn`.
    private static func cloned(_ box: Box, _ room: Room, lastColumn: Int) -> Room {
        Room(top: { $0 > lastColumn ? room.top($0) : room.top($0) + box.top },
             bottom: { $0 >= lastColumn ? room.bottom($0) : room.bottom($0) - box.bottom })
    }

    private mutating func children(_ box: Box, _ start: At, _ x: Double, _ width: Double, _ room: Room,
                                   _ out: inout [Placed]) throws -> At {
        var at = start
        for _ in 0..<box.lineCount {
            let over = at.y + box.linePx - room.bottom(at.column)
            lacks(over)
            // A line is never cut (css-break-3 §4.1).
            if over > MulticolBoxFlow.eps && at.y > room.top(at.column) + MulticolBoxFlow.eps {
                at = At(column: at.column + 1, y: room.top(at.column + 1))
            }
            at.y += box.linePx
            reach(at.column, at.y)
        }
        for child in box.children {
            at = try place(child, at, x, child.usedWidth(width), room, &out)
        }
        return at
    }

    /// `px` of a box that may be cut anywhere, from `start`.
    private mutating func advance(_ start: At, _ px: Double, _ room: Room) throws -> At {
        var at = start, left = px
        while at.y + left > room.bottom(at.column) + MulticolBoxFlow.eps {
            left -= max(0, room.bottom(at.column) - at.y)
            lacks(left)
            at.column += 1
            at.y = room.top(at.column)
            if at.column > Self.maxColumns { throw Refused(reason: "more than \(Self.maxColumns) columns") }
        }
        return At(column: at.column, y: at.y + left)
    }

    /// What must stay together at the start of `box`.
    static func leadPx(_ box: Box) -> Double {
        if box.absolute { return 0 }
        if box.whole || box.avoid { return box.blockSize }
        let bands = box.top + (box.clone ? box.bottom : 0)
        if box.lineCount > 0 { return bands + box.linePx }
        return bands + (box.inFlow.first.map(leadPx) ?? 0)
    }

    /// `box` and what is in it, uncut, at one place.
    static func wholePieces(_ box: Box, x: Double, y: Double, width: Double) -> [Piece] {
        var out = [Piece(id: box.id, x: x, y: y, width: width, height: box.blockSize,
                         offsetPx: 0, fullPx: box.blockSize)]
        var childY = y + box.top
        let innerWidth = width - box.left - box.right
        for child in box.children {
            out += wholePieces(child, x: x + box.left, y: childY, width: child.usedWidth(innerWidth))
            if !child.absolute { childY += child.blockSize }
        }
        return out
    }
}
