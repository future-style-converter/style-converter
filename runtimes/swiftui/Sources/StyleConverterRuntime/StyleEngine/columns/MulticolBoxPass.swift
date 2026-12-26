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

    /// What a box may do when its start does not fit: move to the next column;
    /// be cut, and only a `whole` box moves; or stay in any case.
    enum Hold { case free, cut, stay }

    private static let maxColumns = 400

    let columnWidthPx: Double
    let heightOf: (Int) -> Double

    private(set) var columnsUsed = 0
    /// The smallest extra column height that would let something more fit.
    private(set) var shortagePx = Double.infinity
    /// How far down each column is used, and the tallest thing in it that must stay whole.
    private var runs: [Int: Double] = [:]
    private var whole: [Int: Double] = [:]
    /// The containing blocks around the box being placed, and what waits for them.
    var frames: [MulticolBoxFrame] = []
    /// The box being placed is an absolute one or in one.
    var inAbsolute = false
    /// The missing height is not known to be the one a browser would try.
    var isUnsure = false
    /// An opening border took a whole column: how a browser cuts it is not known.
    private(set) var borderFills = false
    /// The bottom of an uncuttable box that is taller than its column: the
    /// boxes around it are not cut above that (Chrome's rule).
    private var stretched: [Int: Double] = [:]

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

    /// No break is allowed between a box and its first child, so what holds the
    /// box holds the first boxes in it.
    mutating func place(_ box: Box, _ start: At, _ x: Double, _ width: Double, _ room: Room,
                        _ out: inout [Placed], hold: Hold = .free) throws -> At {
        let eps = MulticolBoxFlow.eps
        if box.absolute {
            // Its containing block lies outside the columns: it is not cut.
            out.append(Placed(column: start.column, piece: Piece(
                id: box.id, x: x, y: start.y, width: width, height: box.blockSize,
                offsetPx: 0, fullPx: box.blockSize)))
            return start
        }
        var column = start.column, y = start.y
        if box.breakBefore { column += 1; y = room.top(column); reach(column, y) }
        // At the column's end, or behind an uncuttable box that ran out of it.
        let isPast = hold == .cut ? y >= room.bottom(column) - eps : hold == .free && y > room.bottom(column) + eps
        if isPast && y > room.top(column) + eps { column += 1; y = room.top(column) }
        let lead = Self.leadPx(box, space: room.bottom(column) - y)
        let space = room.bottom(column) - y
        let isBorder = Self.leadIsBorder(box, space: space)
        if lead > 0 { lacksLead(box, lead, space: space, isBorder: isBorder, atTop: y <= room.top(column) + eps) }
        let fits = lead <= space + (isBorder ? -eps : eps)
        let moves = hold == .free || (hold == .cut && box.whole)
        if lead > 0 && !fits && y > room.top(column) + eps && moves { column += 1; y = room.top(column) }
        // Which break inside it a browser then takes needs a search.
        let isStiff = !box.whole && (box.avoid || Self.firstAvoids(box))
        if isStiff && hold == .free && lead > room.bottom(column) - room.top(column) + eps {
            throw Refused(reason: "a box that avoids breaks, taller than its column")
        }
        whole[column] = max(whole[column] ?? 0, lead)
        if box.whole {
            reach(column, y + box.blockSize)
            if y + box.blockSize > room.bottom(column) + eps {
                stretched[column] = max(stretched[column] ?? 0, y + box.blockSize)
            }
            out += Self.wholePieces(box, x: x, y: y, width: width).map { Placed(column: column, piece: $0) }
            return At(column: column, y: y + box.blockSize)
        }
        if let inner = box.columns {
            return try nested(box, inner, At(column: column, y: y), x, width, room, &out)
        }
        let innerX = x + box.left, innerWidth = width - box.left - box.right
        if hold != .free && box.top > 0 && y + box.top > room.bottom(column) + eps {
            throw Refused(reason: "a column edge in the opening border or padding")
        }
        let isTop = y <= room.top(column) + eps
        if isTop && box.top > 0 && box.contentSize > 0 && y + box.top >= room.bottom(column) - eps { borderFills = true }
        let from = At(column: column, y: y + box.top)
        if box.relative { frames.append(MulticolBoxFrame(start: from, x: innerX, width: innerWidth)) }
        // The box ends in this column, whatever runs out of it: its first box stays too.
        let isFull = y >= room.bottom(column) - eps
        let left = isFull ? room.bottom(column + 1) - room.top(column + 1) : room.bottom(column) - y
        let ends = box.height != nil && box.blockSize <= left + eps
        // A lead taller than a whole column must break somewhere: a browser takes
        // the last place, behind all borders and in front of the uncuttable box.
        let isTooTall = hold == .free && y + lead > room.bottom(column) + eps
        if isTooTall && box.clone { throw Refused(reason: "a cloned border before a box taller than its column") }
        if isTooTall && inAbsolute && box.top > 0 {
            throw Refused(reason: "a border before a box taller than its column, in an absolute box")
        }
        let inside: Hold = ends ? .stay : isTooTall ? .cut : hold
        let outerStretched = stretched
        stretched = [:]
        // The box paints below its content: its pieces go first, once its end is known.
        let slot = out.count
        let end: At
        var bottom = room.bottom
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
            let content = try children(box, from, innerX, innerWidth, room, &out, hold: inside)
            let own = stretched
            if !own.isEmpty { bottom = { max(room.bottom($0), own[$0] ?? 0) } }
            let grown = Room(top: room.top, bottom: bottom)
            end = try box.height.map { try advance(from, $0, grown, tail: box.bottom) } ?? content
            if box.bottom > 0 && end.y + box.bottom > bottom(end.column) + eps {
                throw Refused(reason: "a column edge in the closing border or padding")
            }
        }
        if box.clone && !stretched.isEmpty {
            throw Refused(reason: "a cloned border around a box taller than its column")
        }
        let last = At(column: end.column, y: end.y + box.bottom)
        // What runs out below the box's own end does not stretch the boxes around it.
        stretched = stretched.filter { $0.key < last.column }
        if last.y > room.bottom(last.column) + eps { stretched[last.column] = last.y }
        let holdsTall = !stretched.isEmpty
        stretched.merge(outerStretched) { max($0, $1) }
        let spans = (column...max(column, last.column)).map { c -> (column: Int, top: Double, height: Double) in
            let top = c == column ? y : room.top(c)
            return (c, top, (c == last.column ? last.y : bottom(c)) - top)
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
        if box.relative { try placeWaiting(end, bottom, room, &out) }
        if holdsTall && !frames.isEmpty { frames[frames.count - 1].holdsTall = true }
        return last
    }

    /// The room inside a cloned border, whose box ends in `lastColumn`.
    private static func cloned(_ box: Box, _ room: Room, lastColumn: Int) -> Room {
        Room(top: { $0 > lastColumn ? room.top($0) : room.top($0) + box.top },
             bottom: { $0 >= lastColumn ? room.bottom($0) : room.bottom($0) - box.bottom })
    }

    private mutating func children(_ box: Box, _ start: At, _ x: Double, _ width: Double, _ room: Room,
                                   _ out: inout [Placed], hold: Hold = .free) throws -> At {
        var at = start
        for line in 0..<box.lineCount {
            let over = at.y + box.linePx - room.bottom(at.column)
            lacks(over)
            // A line is never cut (css-break-3 §4.1).
            if line == 0 && over > MulticolBoxFlow.eps && hold == .stay {
                throw Refused(reason: "a line that runs out of its box")
            }
            if over > MulticolBoxFlow.eps && at.y > room.top(at.column) + MulticolBoxFlow.eps {
                at = At(column: at.column + 1, y: room.top(at.column + 1))
            }
            at.y += box.linePx
            reach(at.column, at.y)
        }
        var first = box.lineCount == 0 ? hold : .free
        var previous: Box?
        for child in box.children {
            if child.insets != nil { try wait(child, at, x, hold: first == .stay ? .stay : .cut); continue }
            // From the end of a column a break leads to the next one, but behind an empty
            // box or one that content runs out of, Chrome is a column further already.
            let past = at.y - room.bottom(at.column)
            let isKnown = previous?.whole == true || (past <= MulticolBoxFlow.eps && (previous?.blockSize ?? 0) > 0)
            if child.breakBefore && past >= -MulticolBoxFlow.eps && !isKnown {
                throw Refused(reason: "a forced break right at the end of a column")
            }
            if child.takesRoom { previous = child }
            let outer = stretched
            let next = try place(child, at, x, child.usedWidth(width), room, &out, hold: child.takesRoom ? first : .free)
            if child.floats { stretched = outer } else { at = next }
            if child.takesRoom { first = .free }
        }
        return at
    }

    /// `px` of a box that may be cut anywhere, from `start`. What is missing then is
    /// the rest of it with the `tail` behind it; nil: this is a place, not a box.
    mutating func advance(_ start: At, _ px: Double, _ room: Room, tail: Double? = 0) throws -> At {
        var at = start, left = px
        while at.y + left > room.bottom(at.column) + MulticolBoxFlow.eps {
            left -= max(0, room.bottom(at.column) - at.y)
            if let tail { lacks(left + tail) }
            at.column += 1
            at.y = room.top(at.column)
            if at.column > Self.maxColumns { throw Refused(reason: "more than \(Self.maxColumns) columns") }
        }
        return At(column: at.column, y: at.y + left)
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
