package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.KnownFloatContext.collapse
import com.styleconverter.runtime.layout.KnownFloatContext.isBox
import com.styleconverter.runtime.layout.KnownFloatContext.keyword
import com.styleconverter.runtime.layout.KnownFloatContext.pixels
import com.styleconverter.runtime.layout.KnownFloatContext.px
import kotlinx.serialization.json.JsonPrimitive

/**
 * The block layout of one formatting context whose sizes are all px (CSS 2.1
 * §9.4.1, §9.5, §8.3.1), for [KnownFloatContext]. Every function answers null for
 * a case it does not know. Coordinates start at the context's content edge.
 * Twin: SwiftUI KnownFloatFlow.swift.
 */
internal class KnownFloatFlow {

    /** Where the flow stands after some boxes, and the margins still open there (§8.3.1). */
    class End(val y: Float, val held: List<Float>)

    /** The margin box of a float. */
    private class Placed(val left: Boolean, val x0: Float, val y0: Float, val x1: Float, val y1: Float)

    private val floats = mutableListOf<Placed>()
    private val blocks = mutableListOf<IRComponent>()
    private val floated = mutableListOf<IRComponent>()
    private val lines = mutableListOf<IRComponent>()
    private val waiting = mutableListOf<IRComponent>()
    private val positioned = mutableListOf<IRComponent>()

    /** The content may reach down to here: below a line's baseline stands a strut of unknown depth (§10.8.1). */
    var leastSure = 0f
        private set

    fun floatBottom() = floats.maxOfOrNull { it.y1 } ?: 0f

    fun painted() = blocks + floated + lines + positioned

    /**
     * Lays [kids] out in a box whose content edge is at [left], [top] and [width] wide.
     * [taken]: the box stood at the collapsed margin of its first block already.
     */
    fun children(kids: List<IRComponent>, left: Float, width: Float, top: Float, taken: Boolean = false): End? {
        var y = top
        var held = emptyList<Float>()
        var skipMargin = taken
        for (kid in kids) when {
            isAbsolute(kid) -> waiting += kid
            leastSure > 0f -> return null                       // the place after a line is not known
            isFloat(kid) -> if (held.any { it != 0f } || !float(kid, left, width, y)) return null
            keyword(kid, "Display") == "INLINE_BLOCK" -> {
                if (kids.count { !isAbsolute(it) && !isFloat(it) } != 1) return null
                y = line(kid, left, width, y) ?: return null
            }
            else -> {
                val end = block(kid, left, width, y, held, skipMargin) ?: return null
                y = end.y
                held = end.held
                skipMargin = false
            }
        }
        return End(y, held)
    }

    private fun block(c: IRComponent, left: Float, width: Float, y: Float, held: List<Float>, taken: Boolean): End? {
        if (!isBox(c, BLOCK) || keyword(c, "Display") !in setOf(null, "BLOCK")) return null
        val group = if (taken) emptyList() else topMargins(c) ?: return null
        // §9.5.2: clearance puts the border edge at the bottom of the floats; past them the margins stand.
        val at = maxOf(y + collapse(held + group), clearLine(c))
        val ml = px(c, "MarginLeft") ?: 0f
        val w = px(c, "Width") ?: (width - ml - (px(c, "MarginRight") ?: 0f))
        val own = blocks.size
        val inner = children(c.children.orEmpty(), left + ml, w, at, taken = true) ?: return null
        val bottom = px(c, "MarginBottom") ?: 0f
        val height = px(c, "Height") ?: (inner.y - at)
        // An empty box of automatic height lets margins through: not modelled.
        if (height == 0f && (group + inner.held + bottom + held).any { it != 0f }) return null
        paint(c, left + ml, at, w, height)?.let { blocks.add(own, it) }
        return if (px(c, "Height") != null) End(at + height, listOf(bottom)) else End(inner.y, inner.held + bottom)
    }

    /** §8.3.1: the top margin of [c] and of the first blocks inside it, which nothing separates. */
    private fun topMargins(c: IRComponent): List<Float>? {
        val first = c.children.orEmpty().firstOrNull { !isAbsolute(it) && !isFloat(it) }
            ?.takeIf { keyword(it, "Display") != "INLINE_BLOCK" }
        val own = listOf(px(c, "MarginTop") ?: 0f)
        if (first == null) return own
        // A clearing box in there would pull the floats of its parents along: FloatClearance's case.
        if (keyword(first, "Clear") !in setOf(null, "NONE")) return null
        return own + (topMargins(first) ?: return null)
    }

    private fun clearLine(c: IRComponent): Float {
        val clear = keyword(c, "Clear") ?: "NONE"
        return floats.filter { clear == "BOTH" || clear == (if (it.left) "LEFT" else "RIGHT") }.maxOfOrNull { it.y1 }
            ?: Float.NEGATIVE_INFINITY
    }

    /** §9.5.1: as high as possible, not above an earlier float, then as far to its side as possible. */
    private fun float(c: IRComponent, left: Float, width: Float, y: Float): Boolean {
        if (!isBox(c, FLOATED) || !c.children.isNullOrEmpty()) return false
        val side = keyword(c, "Float")
        val clears = keyword(c, "Clear")
        if (side !in setOf("LEFT", "RIGHT") || clears !in setOf(null, "NONE", "LEFT", "RIGHT", "BOTH")) return false
        val ml = px(c, "MarginLeft") ?: 0f
        val mt = px(c, "MarginTop") ?: 0f
        val w = px(c, "Width") ?: return false
        val h = px(c, "Height") ?: return false
        val outerW = ml + w + (px(c, "MarginRight") ?: 0f)
        val outerH = mt + h + (px(c, "MarginBottom") ?: 0f)
        if (outerW <= 0f || outerH <= 0f) return false
        var at = maxOf(y, floats.maxOfOrNull { it.y0 } ?: y, clearLine(c))
        while (true) {
            val (from, to) = room(left, width, at, outerH)
            val beside = beside(at, outerH)
            if (to - from >= outerW || beside.isEmpty()) {
                val x = if (side == "LEFT") from else to - outerW
                floats += Placed(side == "LEFT", x, at, x + outerW, at + outerH)
                paint(c, x + ml, at + mt, w, h)?.let(floated::add)
                return true
            }
            at = beside.minOf { it.y1 }
        }
    }

    /** One inline-block alone on its line, which the floats beside it shorten (§9.5). */
    private fun line(c: IRComponent, left: Float, width: Float, y: Float): Float? {
        if (!isBox(c, ATOM, setOf(null, "div", "span")) || !c.children.isNullOrEmpty()) return null
        val w = px(c, "Width") ?: return null
        val h = px(c, "Height") ?: return null
        val (from, to) = room(left, width, y, h)
        // Higher than the text would be, it stands at the top of its line.
        if (h < ASCENT || to - from < w) return null
        paint(c, from, y, w, h)?.let(lines::add)
        leastSure = y + h + DESCENT
        return y + h
    }

    private fun beside(y: Float, h: Float) = floats.filter { it.y0 < y + h && it.y1 > y }

    private fun room(left: Float, width: Float, y: Float, h: Float): Pair<Float, Float> {
        val (starts, ends) = beside(y, h).partition { it.left }
        return maxOf(left, starts.maxOfOrNull { it.x1 } ?: left) to minOf(left + width, ends.minOfOrNull { it.x0 } ?: (left + width))
    }

    /** §10.3.7, §10.6.4 with a side and a size on each axis; the context is the containing block. */
    fun placePositioned(width: Float, height: Float): Boolean = waiting.all { c ->
        val w = px(c, "Width")
        val h = px(c, "Height")
        val x = px(c, "Left") ?: px(c, "Right")?.let { r -> w?.let { width - r - it } }
        val y = px(c, "Top") ?: px(c, "Bottom")?.let { b -> h?.let { height - b - it } }
        val known = isBox(c, ABSOLUTE) && c.children.isNullOrEmpty() && keyword(c, "Position") == "ABSOLUTE"
        if (known && w != null && h != null && x != null && y != null) {
            paint(c, x, y, w, h)?.let(positioned::add)
            true
        } else false
    }

    /** [c] as an absolute box at its place, null when it paints nothing. */
    private fun paint(c: IRComponent, x: Float, y: Float, w: Float, h: Float): IRComponent? {
        val fill = c.properties.lastOrNull { it.type == "BackgroundColor" } ?: return null
        if (w <= 0f || h <= 0f) return null
        return c.copy(children = null, properties = listOf(fill, IRProperty("Position", JsonPrimitive("ABSOLUTE")),
            pixels("Left", x), pixels("Top", y), pixels("Width", w), pixels("Height", h)))
    }

    private fun isAbsolute(c: IRComponent) = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")
    private fun isFloat(c: IRComponent) = !isAbsolute(c) && keyword(c, "Float") !in setOf(null, "NONE")

    private companion object {
        /** More than the ascent of a 16 px line, and more than what it has below its baseline. */
        const val ASCENT = 24f
        const val DESCENT = 8f
        val MARGINS = setOf("MarginTop", "MarginRight", "MarginBottom", "MarginLeft")
        val ATOM = setOf("Display", "Width", "Height", "BackgroundColor")
        val BLOCK = ATOM + MARGINS + "Clear"
        val FLOATED = BLOCK + "Float"
        val ABSOLUTE = ATOM + setOf("Position", "Top", "Right", "Bottom", "Left")
    }
}
