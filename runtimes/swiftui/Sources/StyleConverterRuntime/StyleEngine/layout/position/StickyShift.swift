//
//  StickyShift.swift
//  StyleEngine/layout/position — wave 63: how far a `position: sticky` box stands from its normal place.
//
//  css-position-3 §3.4: a side with an inset is moved inward when the box would leave the view on that side, as far as
//  the margin box stays inside the containing block. One axis for each call; no state, no log, nothing rounded.
//
//  Twin: StickyShift.kt. Both are tested with tools/titan/fixtures/sticky-shift/table.json, whose numbers are Chrome's.
//

import CoreGraphics

enum StickyShift {

    /// Min is the top or the left side, Max the bottom or the right one. All numbers have one origin.
    /// `box`, `size`: the border box at its normal place. `block…`: the containing block's content box. `view…`: the
    /// scrollport before the insets. An inset is nil for `auto`. `maxWins`: the Max side is the start side.
    static func of(box: CGFloat, size: CGFloat, marginMin: CGFloat, marginMax: CGFloat,
                   blockMin: CGFloat, blockMax: CGFloat, viewMin: CGFloat, viewMax: CGFloat,
                   insetMin: CGFloat?, insetMax: CGFloat?, maxWins: Bool) -> CGFloat {
        var from = insetMin.map { viewMin + $0 }
        var to = insetMax.map { viewMax - $0 }
        // No room for both insets: the end side gives way.
        if let start = from, let end = to, end - start < size {
            if maxWins { from = end - size } else { to = start + size }
        }
        if let to, box + size > to {
            // A box that sticks out of its block already is not pulled back.
            let room = max(0, box - marginMin - blockMin)
            return -min(box + size - to, room)
        }
        if let from, box < from {
            let room = max(0, blockMax - marginMax - size - box)
            return min(from - box, room)
        }
        return 0
    }
}
