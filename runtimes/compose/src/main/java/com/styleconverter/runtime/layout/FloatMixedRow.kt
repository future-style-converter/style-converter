package com.styleconverter.runtime.layout

// Wave 59 (lane L9) — left and right floats beside each other (a page header:
// `<img style="float:left"><nav style="float:right">`). FloatRowPacking ends a run
// where the side changes, and its runs stack, so the second float stood one row too
// low. CSS 2.1 §9.5.1 rules 1, 3 and 8: each goes to its own edge, as high as it fits.
//
// Simplification: a float that no longer fits starts a new band below the highest box
// of the last one; Chrome may put it earlier beside a higher box.
// Pure; the adapter is FloatRowLayout. Twin of the iOS FloatMixedRow.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

/** NONE and BOTH go with one row of both sides; ONE_SIDE (in the box or below it) starts beside the other side. */
enum class FloatClearing { NONE, BOTH, ONE_SIDE }

internal object FloatMixedRow {
    /** `clear` of [box], and of the boxes in it: those may move up to the floats too (CSS 2.1 §9.5.2). */
    fun clearing(box: IRComponent): FloatClearing {
        val own = ValueExtractors.extractKeyword(box.properties.lastOrNull { it.type == "Clear" }?.data)?.uppercase()
        return when {
            own != null && own != "NONE" && own != "BOTH" -> FloatClearing.ONE_SIDE
            box.children.orEmpty().any { clearing(it) == FloatClearing.ONE_SIDE } -> FloatClearing.ONE_SIDE
            own == "BOTH" -> FloatClearing.BOTH
            else -> FloatClearing.NONE
        }
    }

    /**
     * The segments with neighbouring float segments of both sides joined into one. A float
     * whose width is no absolute length and no content width stays out: a run measures
     * its boxes without the containing block (FloatRowPacking.ChildFacts.fixedWidth). So
     * do floats that clear, and floats before a box that clears one side only: a row is
     * as high as its highest box, and that box starts below the floats of its side.
     */
    fun joined(segments: List<FloatRowPacking.Segment>, facts: List<FloatRowPacking.ChildFacts>): List<FloatRowPacking.Segment> {
        val out = mutableListOf<FloatRowPacking.Segment>()
        val group = mutableListOf<FloatRowPacking.Segment>()
        fun flush() {
            val all = group.flatMap { it.indices }
            val rights = all.filter { facts[it].floatsRight }.toSet()
            val apart = all.any { facts[it].relativeWidth || facts[it].clearing != FloatClearing.NONE } ||
                all.isNotEmpty() && facts.drop(all.last() + 1).any { it.clearing == FloatClearing.ONE_SIDE }
            if (rights.isEmpty() || rights.size == all.size || apart) out.addAll(group)
            else out.add(FloatRowPacking.Segment(all, isRun = true, strutted = group.last().strutted, rights = rights))
            group.clear()
        }
        for (s in segments) {
            if (s.indices.all { facts[it].floatsLeft || facts[it].floatsRight }) { group.add(s); continue }
            flush()
            out.add(s)
        }
        flush()
        return out
    }

    /** Where the boxes stand on a [line] of this width; without one, their own sum. */
    fun layout(right: List<Boolean>, widths: List<Double>, heights: List<Double>, line: Double?, strutPx: Double): FloatRowPacking.RunLayout {
        val room = line ?: widths.sum()
        var left = 0.0
        var end = room
        var top = 0.0
        var bottom = 0.0
        val x = mutableListOf<Double>()
        val y = mutableListOf<Double>()
        for (i in widths.indices) {
            // Rule 7: the first box of a band stands there even when it is too wide.
            if ((left > 0 || end < room) && widths[i] > end - left + 0.01) { top = bottom; left = 0.0; end = room }
            if (right[i]) { end -= widths[i]; x.add(end) } else { x.add(left); left += widths[i] }
            y.add(top)
            bottom = maxOf(bottom, top + heights[i])
        }
        return FloatRowPacking.RunLayout(x, y, room, maxOf(bottom, strutPx))
    }
}
