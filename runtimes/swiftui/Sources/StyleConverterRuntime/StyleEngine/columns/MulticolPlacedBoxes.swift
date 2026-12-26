//
//  MulticolPlacedBoxes.swift
//  StyleEngine/columns — wave 59 lane L1.
//
//  A multicol container whose columns hold absolute boxes that hang on a box
//  INSIDE the columns. css-break-3 §3: the containing block is cut at the
//  column edges, so its absolute boxes are cut there too. The runtimes drew
//  each of them whole, at the place it has in the first piece of its container
//  (css-anchor-position/anchor-position-multicol-012: a green bar of 200px down
//  the first column, red in the second).
//
//  THE MODEL. When every box has a px size, the whole content is one strip:
//  each box, in flow or absolute, is a range on the block axis of that strip.
//  The columns are bands of it, and a box shows one piece per band it meets
//  (§5.4 `slice`: the box is painted as if whole and cut). The strip has an
//  axis, not a direction, so vertical columns are the same thing turned.
//
//  MulticolPlacedReader makes the strip from the document and refuses shapes it
//  does not know, this file cuts it, MulticolPlacedView draws it. Not as Chrome
//  has it: an inset from the start of a border or padding whose box a column edge
//  cuts (Chrome counts from the border edge there), and the height of balanced
//  columns after a spanner inside the containing block (Chrome counts the box in).
//  Plain in-flow boxes stay with MulticolBoxFlow. Compose twin:
//  MulticolPlacedBoxes.kt, same test rows.
//

import Foundation

enum MulticolPlacedBoxes {

    /// A shape the reader does not know to the pixel: the caller keeps its old path.
    struct Refused: Error { let reason: String }

    /// The writing mode's axes as physical names: `Top` in `PaddingTop`.
    struct Axes: Equatable {
        var vertical = false
        /// Blocks go from right to left (`vertical-rl`).
        var reversed = false
        var blockStart: String { reversed ? "Right" : vertical ? "Left" : "Top" }
        var blockEnd: String { reversed ? "Left" : vertical ? "Right" : "Bottom" }
        var lineStart: String { vertical ? "Top" : "Left" }
        var lineEnd: String { vertical ? "Bottom" : "Right" }
        var blockSize: String { vertical ? "Width" : "Height" }
        var lineSize: String { vertical ? "Height" : "Width" }
        /// The wire word of the writing mode.
        var word: String { reversed ? "VERTICAL_RL" : vertical ? "VERTICAL_LR" : "HORIZONTAL_TB" }
    }

    /// One painted border box in the strip: `start..<end` on the block axis,
    /// `line` from the line-start edge of its column.
    struct Placed {
        var component: IRComponent
        var start: Double, end: Double, line: Double, width: Double
    }

    /// A `column-span: all` box, between the content before and after `at`.
    struct Spanner {
        var component: IRComponent
        var at: Double, size: Double, width: Double
    }

    /// The strip of a container.
    struct Strip {
        var axes: Axes
        /// The content box of the container on the two axes.
        var roomPx: Double, linePx: Double
        var count: Int, gapPx: Double, fillAuto: Bool
        /// False for a box without columns: nothing is cut, content that is too long sticks out.
        var breaks = true
        /// How long the in-flow content is.
        var lengthPx = 0.0
        /// In paint order (CSS 2.1 Appendix E): boxes in flow, then positioned ones.
        var flow: [Placed] = [], above: [Placed] = []
        var spanners: [Spanner] = []
        /// Borders and paddings around content: a column edge in one is refused,
        /// because a browser does not cut there but moves things.
        var bands: [ClosedRange<Double>] = []

        var columnPx: Double { (linePx - Double(count - 1) * gapPx) / Double(count) }
    }

    /// One piece: a window on the container's content box, and where the whole
    /// border box (`fullWidth` x `fullHeight`) stands behind it.
    struct Piece {
        var component: IRComponent
        var x: Double, y: Double, width: Double, height: Double
        var shiftX = 0.0, shiftY = 0.0
        var fullWidth: Double, fullHeight: Double
    }

    struct Plan {
        var pieces: [Piece]
        var width: Double, height: Double
    }

    /// The columns between two spanners: `from..<to` of the strip, in bands of `height`.
    private struct Row { var from: Double, to: Double, at: Double, height: Double, isLast: Bool }

    private static let eps = 1e-6
    /// Chrome lays out in 64ths of a pixel; a balanced height is rounded up to one.
    private static let units = 64.0
    private static let maxColumns = 400

    /// The plan of `container`, or nil when it is another shape. `inherited`
    /// holds the properties that reach the container.
    static func plan(_ container: IRComponent, inherited: [IRProperty],
                     logRefusal: (String) -> Void = { _ in }) -> Plan? {
        // Cheap facts first: almost every component stops here.
        let columns = container.properties.contains { $0.type == "ColumnCount" }
            && (container.children ?? []).contains(where: MulticolPlacedReader.holdsAbsolute)
        guard columns || MulticolPlacedReader.isAbsoluteVerticalBlock(container, inherited) else { return nil }
        do {
            return try cut(MulticolPlacedReader.strip(of: container, inherited: inherited))
        } catch {
            logRefusal((error as? Refused)?.reason ?? "\(error)")
            return nil
        }
    }

    static func cut(_ strip: Strip) throws -> Plan {
        let rows = try rows(strip)
        if strip.breaks { for band in strip.bands { try check(band, rows) } }
        var pieces: [Piece] = []
        for box in strip.flow { pieces += try self.pieces(of: box, rows, strip) }
        for (box, at) in zip(strip.spanners, spannerPlaces(strip, rows)) {
            pieces.append(piece(box.component, strip, block: at, line: 0, shown: box.size,
                                offset: 0, full: box.size, width: box.width))
        }
        for box in strip.above { pieces += try self.pieces(of: box, rows, strip) }
        let axes = strip.axes
        return Plan(pieces: pieces, width: axes.vertical ? strip.roomPx : strip.linePx,
                    height: axes.vertical ? strip.linePx : strip.roomPx)
    }

    /// Where every run of columns stands (css-multicol-1 §6.1: content before a
    /// spanner is balanced; §7.1: the rest as `column-fill` says).
    private static func rows(_ strip: Strip) throws -> [Row] {
        var out: [Row] = []
        var from = 0.0, at = 0.0
        let count = Double(strip.count)
        let deepest = (strip.flow + strip.above).map(\.end).max() ?? 0
        for (index, end) in (strip.spanners.map(\.at) + [strip.lengthPx]).enumerated() {
            let isLast = index == strip.spanners.count
            // Without content in flow there are columns only when a box hangs in them.
            if end - from > eps || (isLast && (index == 0 || deepest > end + eps)) {
                let left = strip.roomPx - at
                if left <= eps { throw Refused(reason: "no room for columns") }
                let balance = !(isLast && strip.fillAuto)
                let share = ((end - from) / count * units - eps).rounded(.up) / units
                let height = balance ? min(left, share) : left
                // Which height a browser balances to is known for flow content only.
                if balance && isLast && deepest > end + eps { throw Refused(reason: "a box past balanced columns") }
                if height <= eps { throw Refused(reason: "columns of no height") }
                out.append(Row(from: from, to: end, at: at, height: height, isLast: isLast))
                at += height
            }
            if !isLast { at += strip.spanners[index].size }
            from = end
        }
        return out
    }

    private static func spannerPlaces(_ strip: Strip, _ rows: [Row]) -> [Double] {
        var before = 0.0
        return strip.spanners.map { spanner in
            let columns = rows.filter { !$0.isLast && $0.to <= spanner.at + eps }.reduce(0) { $0 + $1.height }
            defer { before += spanner.size }
            return columns + before
        }
    }

    private static func check(_ band: ClosedRange<Double>, _ rows: [Row]) throws {
        for row in rows {
            var edge = row.from + row.height
            while edge < min(row.isLast ? .infinity : row.to, band.upperBound) - eps {
                if edge > band.lowerBound + eps { throw Refused(reason: "a column edge in a border or padding") }
                edge += row.height
            }
        }
    }

    private static func pieces(of box: Placed, _ rows: [Row], _ strip: Strip) throws -> [Piece] {
        let full = box.end - box.start
        guard strip.breaks else {
            return [piece(box.component, strip, block: box.start, line: box.line, shown: full,
                          offset: 0, full: full, width: box.width)]
        }
        var out: [Piece] = []
        for row in rows {
            var column = 0
            while true {
                let top = row.from + Double(column) * row.height
                if top >= box.end - eps || (!row.isLast && top >= row.to - eps) { break }
                let bottom = row.isLast ? top + row.height : min(top + row.height, row.to)
                let start = max(box.start, top), end = min(box.end, bottom)
                if end - start > eps {
                    let line = Double(column) * (strip.columnPx + strip.gapPx) + box.line
                    out.append(piece(box.component, strip, block: row.at + start - top, line: line, shown: end - start,
                                     offset: start - box.start, full: full, width: box.width))
                }
                column += 1
                if column > maxColumns { throw Refused(reason: "more than \(maxColumns) columns") }
            }
        }
        return out
    }

    /// `shown` px of a box, from `offset` on, at (`block`, `line`): the one place that turns the axes.
    private static func piece(_ component: IRComponent, _ strip: Strip, block: Double, line: Double, shown: Double,
                              offset: Double, full: Double, width: Double) -> Piece {
        guard strip.axes.vertical else {
            return Piece(component: component, x: line, y: block, width: width, height: shown,
                         shiftY: -offset, fullWidth: width, fullHeight: full)
        }
        let reversed = strip.axes.reversed
        return Piece(component: component, x: reversed ? strip.roomPx - block - shown : block, y: line,
                     width: shown, height: width, shiftX: reversed ? offset + shown - full : -offset,
                     fullWidth: full, fullHeight: width)
    }
}
