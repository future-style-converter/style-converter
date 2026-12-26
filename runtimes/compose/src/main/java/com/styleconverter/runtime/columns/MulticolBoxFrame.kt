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

    /** A box in it, but not a child, holds an uncuttable box that runs out of its column. */
    var holdsTall = false

    /**
     * Places what waits; the containing block ends at [end]. [ends] says where
     * its own piece ends in every column before that: below the column's end
     * when an uncuttable box in it runs out of the column. Places count along
     * the pieces, and then along the columns, so a place below a column's end
     * lies in the next column (Chrome does the same).
     */
    fun placeWaiting(pass: MulticolBoxPass, end: At, ends: Room, room: Room, out: MutableList<Placed>) {
        if (waiting.isEmpty()) return
        if (holdsTall) throw Refused("an absolute box beside a box that runs out of its column")
        fun along(at: At) = at.y - start.y + (start.column until at.column).sumOf { ends.bottom(it) }
        val length = along(end)
        val outer = pass.inAbsolute
        pass.inAbsolute = true
        // Like a float, such a box does not stretch the boxes around it.
        val around = HashMap(pass.stretched)
        for (w in waiting) {
            val insets = w.box.insets ?: Insets()
            val px = insets.top ?: insets.bottom?.let { length - it - w.box.blockSize } ?: along(w.at)
            val from = shifted(pass, px, room)
            // Chrome counts the border of a box that hangs above its containing block.
            val counts = insets.top == null || room.bottom(from.column) <= EPS
            val isHung = from.y < 0 && counts && MulticolBoxGate.bordered(w.box)
            if (isHung || (from.y < 0 || (insets.top ?: 0.0) < 0) && holdsWhole(w.box))
                throw Refused("an uncuttable box above the columns")
            // Behind a box that runs out of its column a browser moves it to a place of its own.
            if (w.box.avoid && insets.top == null && insets.bottom == null && from.column != w.at.column)
                throw Refused("an absolute box that avoids breaks, behind a box taller than its column")
            val atEnd = from.y >= room.bottom(from.column) - EPS
            // A percentage counts from the containing block, not from the parent.
            val used = if (w.box.widthIsPercent && w.box.width != null)
                w.box.copy(width = w.box.width * width / 100, widthIsPercent = false) else w.box
            pass.place(used, from, insets.left?.let { x + it } ?: w.x, used.usedWidth(0.0), room, out,
                if (atEnd) Hold.CUT else w.hold)
            pass.stretched = HashMap(around)
        }
        pass.inAbsolute = outer
    }

    private fun holdsWhole(box: Box): Boolean = box.whole || box.avoid || box.children.any(::holdsWhole)

    /** The place [px] further along the strip of all columns. */
    private fun shifted(pass: MulticolBoxPass, px: Double, room: Room): At {
        if (px >= 0) return pass.advance(start, px, room, tail = null)
        var column = start.column
        var y = start.y + px
        while (y < 0 && column > 0) { column--; y += room.bottom(column) }
        return At(column, y)
    }
}
