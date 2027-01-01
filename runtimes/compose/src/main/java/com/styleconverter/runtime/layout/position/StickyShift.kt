package com.styleconverter.runtime.layout.position

import kotlin.math.max
import kotlin.math.min

/**
 * Wave 63: how far a `position: sticky` box is moved from its normal place
 * (css-position-3 §3.4), along ONE axis; vertical and horizontal are two calls.
 * Pure. Twin: SwiftUI StickyShift.swift. Both read their test rows from
 * tools/titan/fixtures/sticky-shift/table.json.
 *
 * All numbers have one unit and one origin. Min is top or left, Max is bottom or
 * right; down and right are positive. Nothing is rounded here.
 */
internal object StickyShift {
    /**
     * @param box the border box's start at its normal place, with the shifts of the sticky boxes round it.
     * @param marginMin its own CSS margins, also when they collapsed away.
     * @param blockMin the content box of its containing block (StickyLimit).
     * @param viewMin what is visible at the moment (StickyScroller), before the insets.
     * @param insetMin null is `auto`.
     * @param maxWins the Max side is the start side: a horizontal axis in a right-to-left block.
     */
    fun of(
        box: Float, size: Float, marginMin: Float, marginMax: Float, blockMin: Float, blockMax: Float,
        viewMin: Float, viewMax: Float, insetMin: Float?, insetMax: Float?, maxWins: Boolean,
    ): Float {
        var from = insetMin?.let { viewMin + it }
        var to = insetMax?.let { viewMax - it }
        // Too little room between the two insets: the end side gives way.
        if (from != null && to != null && to - from < size) {
            if (maxWins) from = to - size else to = from + size
        }
        // The margin box stays inside the block; a box that already sticks out of it is not pulled back.
        if (to != null && box + size > to) return -min(box + size - to, max(0f, box - marginMin - blockMin))
        if (from != null && box < from) return min(from - box, max(0f, blockMax - marginMax - size - box))
        return 0f
    }
}
