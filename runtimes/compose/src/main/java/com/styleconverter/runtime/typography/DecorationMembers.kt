// DecorationMembers.kt — the words of a paragraph that stand on a baseline or in a font size of their own, for the lines
// that follow the letters (wave 58, lane L12). TWIN: DecorationMembers.swift.
package com.styleconverter.runtime.typography

import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.InlineSpanRing

/**
 * An underline runs level under the whole box; an overline and a line-through follow each word (css-text-decor-4 §2.1
 * leaves it to the browser, css-text-decor/text-decoration-color shows Chrome's choice: a `<sub>` inside a struck-through
 * box is struck through its own middle).
 *
 * ORACLE: Chrome 155, a word in `<sub>`, `<sup>`, at 50 % and at 150 % inside a 16, 32 and 50 px box. Both lines hang on
 * the TOP of the word's own text: the overline ends on it, the strike lies two thirds of the BOX's ascent below it. The
 * thickness is the box's everywhere.
 */
object DecorationMembers {

    /** One such word: its range in the drawn text, its font size and how far it is raised (negative: lowered). */
    data class Member(val from: Int, val to: Int, val sizePx: Float, val risePx: Int)

    /** The members among [spans], which index [original], placed in [drawn]; none when the two texts do not match. */
    fun of(original: String, drawn: String, spans: List<InlineRunFold.Span>, fontSizePx: Float): List<Member> {
        val own = spans.filter { it.style.shift != null || it.style.fontSizePx != null || it.style.fontSizeEm != null }
        if (own.isEmpty()) return emptyList()
        val map = InlineSpanRing.alignment(original, drawn) ?: return emptyList()
        return own.mapNotNull { s ->
            if (s.start < 0 || s.end >= map.size || map[s.start] >= map[s.end]) return@mapNotNull null
            Member(map[s.start], map[s.end], s.style.fontSizePx ?: ((s.style.fontSizeEm ?: 1f) * fontSizePx),
                s.style.shift?.let { InlineSpanRing.paintedShiftPx(it, fontSizePx) } ?: 0)
        }
    }

    /** from..to cut where a member begins or ends, each part with its member. */
    fun pieces(from: Int, to: Int, members: List<Member>): List<Triple<Int, Int, Member?>> {
        val cuts = (members.flatMap { listOf(it.from, it.to) }.filter { it in (from + 1) until to } + from + to).distinct().sorted()
        // The innermost member wins: it comes later in the list.
        return cuts.zipWithNext { a, b -> Triple(a, b, members.lastOrNull { it.from <= a && it.to >= b }) }
    }

    /** Top of an overline or a line-through on a word of [sizePx] standing on [baseline]; [boxPx] is the font size of the
     *  box that draws the line. */
    fun top(kind: DecorationColorOps.LineKind, baseline: Float, sizePx: Float, boxPx: Float, thickness: Float): Float {
        fun ascent(px: Float) = Math.round(px * DecorationOps.ASCENT_EM).toFloat()
        // The line's place on the box's own letters, carried over from top of text to top of text.
        return DecorationLineRules.top(kind, ascent(boxPx), thickness, null) + ascent(boxPx) + baseline - ascent(sizePx)
    }
}
