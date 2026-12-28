package com.styleconverter.runtime.typography.inline

// Wave 60, round 5 — `…` on a line that is made of pieces (LinePieces): `text-overflow: ellipsis`
// on a `nowrap` line with a badge or a picture, and the last line of `-webkit-line-clamp`.
// css-overflow-3 §5.1: from the end of the line whole letters and whole boxes are taken away until
// the rest and the mark fit; the first letter or box always stays. The mark has the block's own style.
// A line of text alone is a paragraph, which cuts itself. Twin: LineEllipsis.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.typography.wrapping.DrawnLineClamp

internal object LineEllipsis {

    const val MARK = "\u2026"

    /** @property lines the number of lines of a clamp, or null for `text-overflow` on one line that does not wrap. */
    data class Rule(val lines: Int?)

    fun rule(properties: List<IRProperty>): Rule? {
        DrawnLineClamp.cap(properties)?.let { return Rule(it) }
        val overflow = properties.lastOrNull { it.type == "TextOverflow" }?.data ?: return null
        if ("ELLIPSIS" !in overflow.toString().uppercase()) return null
        fun word(type: String) = LineBoxChildMetrics.keyword(properties, type)
        if (word("WhiteSpace") !in setOf("nowrap", "pre") || word("OverflowX").let { it == null || it == "visible" }) return null
        return Rule(null)
    }

    /** The boxes before [end] stay, the last of them up to [width]. */
    data class Cut(val end: Int, val width: Float)

    /**
     * Where the line of [boxes] from [from] until [to] ends so that [mark] fits [available] behind it.
     * [start] is the indent, [letters] tells where each letter of a box ends, or null for a box that has none.
     */
    fun cut(boxes: List<BoxLine.Box>, from: Int, to: Int, start: Float, available: Float, mark: Float, letters: (Int) -> FloatArray?): Cut {
        var x = start
        for (i in from until to) {
            // The space at the very end of a clamped line is not seen.
            val width = boxes[i].width - if (i == to - 1) boxes[i].hang else 0f
            if (x + width + mark <= available + FITS) { x += width; if (i == to - 1) return Cut(to, width) else continue }
            val part = letters(i)?.lastOrNull { it > 0f && x + it + mark <= available + FITS }
            if (part != null) return Cut(i + 1, part)
            if (i == from) return Cut(i + 1, letters(i)?.firstOrNull { it > 0f } ?: width)
            return Cut(i, boxes[i - 1].width)
        }
        return Cut(to, boxes[to - 1].width)
    }

    /** [lines] with the cut one placed again. [x] and [y] belong to the mark. */
    class Placed(val lines: BoxLine.Placed, val cut: Cut, val x: Float, val y: Float)

    /** [placed] with the mark, or null when every letter is seen. */
    fun applied(rule: Rule, placed: BoxLine.Placed, boxes: List<BoxLine.Box>, mark: BoxLine.Box, available: Float, indent: Float,
                letters: (Int) -> FloatArray?, place: (List<BoxLine.Box>, Float) -> BoxLine.Placed): Placed? {
        if (!available.isFinite() || boxes.any { it.level != 0 }) return null
        val count = rule.lines ?: 1
        if (rule.lines == null && (placed.lines.size != 1 || placed.width <= available + 0.5f)) return null
        if (rule.lines != null && placed.lines.size <= count) return null
        val from = if (count == 1) 0 else placed.lines[count - 2].end
        val to = placed.lines[count - 1].end.let { if (it - 1 > from && boxes[it - 1].breaks) it - 1 else it }
        val start = if (from == 0) indent else 0f
        val cut = cut(boxes, from, to, start, available, mark.width, letters)
        val line = boxes.subList(from, cut.end).mapIndexed { n, b -> if (from + n == cut.end - 1) b.copy(width = cut.width, hang = 0f, stretches = false) else b } +
            mark.copy(glued = true)
        val again = place(line, start)
        val top = placed.lines.take(count - 1).sumOf { it.height.toDouble() }.toFloat()
        val rest = placed.x.size - cut.end
        return Placed(BoxLine.Placed(placed.x.take(from) + again.x.dropLast(1) + List(rest) { 0f },
            placed.y.take(from) + again.y.dropLast(1).map { it + top } + List(rest) { 0f }, maxOf(placed.width.coerceAtMost(available), again.width),
            top + again.height, placed.lines.take(count - 1) + BoxLine.Line(cut.end, again.height)), cut, again.x.last(), again.y.last() + top)
    }

    private const val FITS = 0.01f
}
