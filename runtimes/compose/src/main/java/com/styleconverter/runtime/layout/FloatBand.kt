package com.styleconverter.runtime.layout

// ── Wave 60 (floats, step S3) — the floats a block sees ──────────────────
//
// Rectangles from the corner of the block's own content box (CSS 2.1 §9.5): how much
// of a line is free beside them, where the next one goes, and what `clear` asks for.
// A plain value: equal bands are equal, so handing the same one down draws nothing again.
//
// Browsers count lengths in 1/64 px and cut the rest off; a line that touches a float by
// one such unit is already short. Measured: fixtures/float-flow.
//
// Twin: layout/FloatBand.swift on SwiftUI, same names.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlin.math.floor

internal enum class FloatEdge { LEFT, RIGHT }

/** `clear`, as sides (CSS 2.1 §9.5.2). Logical words are resolved for left-to-right text. */
internal data class FloatClear(val left: Boolean = false, val right: Boolean = false) {

    operator fun contains(edge: FloatEdge): Boolean = if (edge == FloatEdge.LEFT) left else right

    companion object {
        val NONE = FloatClear()
        val BOTH = FloatClear(left = true, right = true)

        fun extract(properties: List<IRProperty>): FloatClear =
            when (ValueExtractors.extractKeyword(properties.lastOrNull { it.type == "Clear" }?.data)?.uppercase()?.replace('-', '_')) {
                "BOTH" -> BOTH
                "LEFT", "INLINE_START" -> FloatClear(left = true)
                "RIGHT", "INLINE_END" -> FloatClear(right = true)
                else -> NONE
            }
    }
}

/** @property width the content box that looks at the floats. */
internal data class FloatBand(val width: Double, val rects: List<Rect> = emptyList()) {

    /** The margin box of one float, and the [shape] its lines follow instead (css-shapes-1 §3). */
    data class Rect(val edge: FloatEdge, val x0: Double, val y0: Double, val x1: Double, val y1: Double, val shape: FloatShape? = null)

    /** The free part of a line: x of its two ends. */
    data class Room(val left: Double, val right: Double) {
        val width: Double get() = maxOf(0.0, right - left)
    }

    /** The floats beside a line (or a box) of height [h] at [y]. */
    fun beside(y: Double, h: Double): List<Rect> {
        // A box without height still asks for the floats at its top edge.
        val end = y + maxOf(h, 1.0 / 64)
        return rects.filter { it.y0 < end - SLACK && it.y1 > y + SLACK }
    }

    fun room(y: Double, h: Double): Room {
        var left = 0.0
        var right = width
        for (rect in beside(y, h)) if (rect.edge == FloatEdge.LEFT) left = maxOf(left, rect.x1) else right = minOf(right, rect.x0)
        return Room(left, right)
    }

    /** [room] for a line: only lines follow the shape of a float (css-shapes-1 §3). */
    fun lineRoom(y: Double, h: Double): Room {
        if (rects.none { it.shape != null }) return room(y, h)
        var left = 0.0
        var right = width
        for (rect in beside(y, h)) {
            val across = if (rect.shape == null) 0.0..rect.x1 - rect.x0 else rect.shape.across(y - rect.y0, y + h - rect.y0) ?: continue
            if (rect.edge == FloatEdge.LEFT) left = maxOf(left, rect.x0 + across.endInclusive) else right = minOf(right, rect.x0 + across.start)
        }
        return Room(left, right)
    }

    /** [nextLine] for a line: beside a shape the room may change with every css px. */
    fun nextRoom(y: Double, h: Double): Double? = beside(y, h).minOfOrNull { if (it.shape == null) it.y1 else minOf(it.y1, y + it.shape.unit) }

    /** Where the lowest float ends, or null without floats. */
    val bottom: Double? get() = rects.maxOfOrNull { it.y1 }

    /** The next `y` below which a float beside this line has ended; null when none is beside it. */
    fun nextLine(y: Double, h: Double): Double? = beside(y, h).minOfOrNull { it.y1 }

    /** `clear`: the lowest end of the floats of those sides. */
    fun clearLine(clear: FloatClear): Double? = rects.filter { it.edge in clear }.maxOfOrNull { it.y1 }

    /**
     * The place of the next float with a margin box of [w] × [h], not above [top] (§9.5.1): never higher than
     * an earlier float (rule 5), at the first line where it fits (rules 7 and 8), or below all floats when it
     * fits nowhere.
     */
    fun placed(edge: FloatEdge, w: Double, h: Double, top: Double): Rect {
        var y = maxOf(top, rects.maxOfOrNull { it.y0 } ?: top)
        while (!fits(w, y)) y = nextLine(y, 0.0) ?: break
        val free = room(y, 0.0)
        val x = if (edge == FloatEdge.LEFT) free.left else free.right - w
        return Rect(edge, x, y, x + w, y + h)
    }

    /** Is there room for a box of width [w] at [y]? */
    fun fits(w: Double, y: Double): Boolean = room(y, 0.0).let { it.right - it.left + SLACK >= w }

    operator fun plus(rect: Rect): FloatBand = FloatBand(width, rects + rect)

    /**
     * The band as a block inside sees it: its content box starts at ([left], [top]) and is [width] wide. Floats
     * that end above it are gone; the others stay even when they lie outside its sides, because `clear` still
     * looks at them.
     */
    fun inside(left: Double, top: Double, width: Double): FloatBand = FloatBand(width,
        rects.filter { it.y1 > top + SLACK }.map { it.copy(x0 = it.x0 - left, y0 = it.y0 - top, x1 = it.x1 - left, y1 = it.y1 - top) })

    /** True when some line of this block has less than its whole width. */
    val shortensLines: Boolean
        get() = rects.any { if (it.edge == FloatEdge.LEFT) it.x1 > SLACK else it.x0 < width - SLACK }

    companion object {
        /** Half a layout unit: an overlap of one whole unit counts, equal edges do not. */
        const val SLACK = 1.0 / 128

        /** Cut to 1/64 px, the unit browsers lay out in. */
        fun units(px: Double): Double = floor(px * 64 + 1e-6) / 64
    }
}
