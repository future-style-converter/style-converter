// Wave 59 lane L2 — absolute boxes in columns, for MulticolBoxFlow.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.EPS
import com.styleconverter.runtime.columns.MulticolBoxFlow.Insets
import com.styleconverter.runtime.columns.MulticolBoxFlow.Refused
import com.styleconverter.runtime.columns.MulticolBoxPass.At
import com.styleconverter.runtime.columns.MulticolBoxPass.Hold
import com.styleconverter.runtime.columns.MulticolBoxPass.Placed
import com.styleconverter.runtime.columns.MulticolBoxPass.Room

/**
 * The padding box of a containing block, and the boxes that wait for its end.
 *
 * css-break-3 §2: an absolute box whose containing block stands in the columns
 * is fragmented with it. Its insets count along the block axis as if the
 * columns were one strip, so `top: -300px` is three columns of 100px back.
 * SwiftUI twin: MulticolBoxFrame.swift, same test rows.
 */
internal class MulticolBoxFrame(private val start: At, private val x: Double, private val width: Double) {

    /** A box with its static place. */
    class Waiting(val box: Box, val at: At, val x: Double, val hold: Hold)

    val waiting = ArrayList<Waiting>()

    /** Places what waits; the containing block ends at [end]. */
    fun placeWaiting(pass: MulticolBoxPass, end: At, room: Room, out: MutableList<Placed>) {
        if (waiting.isEmpty()) return
        val length = end.y - start.y + (start.column until end.column).sumOf { room.bottom(it) }
        for (w in waiting) {
            val insets = w.box.insets ?: Insets()
            val from = when {
                insets.top != null -> shifted(pass, insets.top, room)
                insets.bottom != null -> shifted(pass, length - insets.bottom - w.box.blockSize, room)
                else -> w.at
            }
            if ((from.y < 0 || (insets.top ?: 0.0) < 0) && holdsWhole(w.box))
                throw Refused("an uncuttable box above the columns")
            val atEnd = from.y >= room.bottom(from.column) - EPS
            // A percentage counts from the containing block, not from the parent.
            val used = if (w.box.widthIsPercent && w.box.width != null)
                w.box.copy(width = w.box.width * width / 100, widthIsPercent = false) else w.box
            pass.place(used, from, insets.left?.let { x + it } ?: w.x, used.usedWidth(0.0), room, out,
                if (atEnd) Hold.CUT else w.hold)
        }
    }

    private fun holdsWhole(box: Box): Boolean = box.whole || box.avoid || box.children.any(::holdsWhole)

    /** The place [px] further along the strip of all columns. */
    private fun shifted(pass: MulticolBoxPass, px: Double, room: Room): At {
        if (px >= 0) return pass.advance(start, px, room)
        var column = start.column
        var y = start.y + px
        while (y < 0 && column > 0) { column--; y += room.bottom(column) }
        return At(column, y)
    }
}
