//
//  MulticolBoxFrame.swift
//  StyleEngine/columns — wave 59 lane L2. Absolute boxes in columns, for MulticolBoxFlow.
//
//  css-break-3 §2: an absolute box whose containing block stands in the columns
//  is fragmented with it. Its insets count along the block axis as if the
//  columns were one strip, so `top: -300px` is three columns of 100px back.
//  Compose twin: MulticolBoxFrame.kt, same test rows.
//

import Foundation

/// The padding box of a containing block, and the boxes that wait for its end.
struct MulticolBoxFrame {
    let start: MulticolBoxPass.At
    let x: Double, width: Double
    /// Each box with its static place.
    var waiting: [(box: MulticolBoxFlow.Box, at: MulticolBoxPass.At, x: Double, hold: MulticolBoxPass.Hold)] = []
}

extension MulticolBoxPass {
    /// An absolute box is placed once the height of its containing block is known.
    mutating func wait(_ box: Box, _ at: At, _ x: Double, hold: Hold) throws {
        guard !frames.isEmpty else { throw Refused(reason: "an absolute box without its containing block") }
        frames[frames.count - 1].waiting.append((box, at, x, hold))
    }

    /// Places what waits for the innermost containing block, which ends at `end`.
    mutating func placeWaiting(_ end: At, _ room: Room, _ out: inout [Placed]) throws {
        let frame = frames.removeLast()
        if frame.waiting.isEmpty { return }
        var length = end.y - frame.start.y
        for c in frame.start.column..<max(end.column, frame.start.column) { length += room.bottom(c) }
        for (box, at, x, hold) in frame.waiting {
            let insets = box.insets ?? .init()
            var start = at
            if let top = insets.top {
                start = try shifted(frame.start, top, room)
            } else if let bottom = insets.bottom {
                start = try shifted(frame.start, length - bottom - box.blockSize, room)
            }
            let isAbove = start.y < 0 || (insets.top ?? 0) < 0
            if isAbove && Self.holdsWhole(box) { throw Refused(reason: "an uncuttable box above the columns") }
            let atEnd = start.y >= room.bottom(start.column) - MulticolBoxFlow.eps
            var used = box
            if box.widthIsPercent, let share = box.width {
                used.width = share * frame.width / 100
                used.widthIsPercent = false
            }
            _ = try place(used, start,
                          insets.left.map { frame.x + $0 } ?? x, used.usedWidth(0), room, &out, hold: atEnd ? .cut : hold)
        }
    }

    private static func holdsWhole(_ box: Box) -> Bool { box.whole || box.avoid || box.children.contains(where: holdsWhole) }

    /// The place `px` further along the strip of all columns.
    private mutating func shifted(_ start: At, _ px: Double, _ room: Room) throws -> At {
        if px >= 0 { return try advance(start, px, room) }
        var at = At(column: start.column, y: start.y + px)
        while at.y < 0 && at.column > 0 {
            at.column -= 1
            at.y += room.bottom(at.column)
        }
        return at
    }
}
