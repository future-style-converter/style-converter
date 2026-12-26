// DecorationLineRules.kt — how thick a decoration line is, which row it starts on, and the double and the wavy line
// (wave 58, lane L12).
//
// TWIN of runtimes/swiftui/…/typography/decoration/DecorationLineRules.swift: same rules, same test table.
//
// ORACLE. Chrome 155 drew all three lines under a bundled-Inter text at 30 font sizes from 10 to 100 px, and the four
// styles at 16, 24, 32 and 50 px; every row below was read off those pictures. The earlier rules (thickness from the
// font's own table, gap = thickness) were read off ONE size, 22 px. They agree there and at 16 px; at 32 px Android
// drew 2 rows for Chrome's 3, at 50 px 3 for 5.
package com.styleconverter.runtime.typography

import com.styleconverter.runtime.typography.DecorationColorOps.LineKind
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

object DecorationLineRules {

    /** css-text-decor-4 §2.4 `auto`: a tenth of the font size, never under 1 px. NOT a whole number: the solid line drops
     *  the fraction when it is painted, the dashes, the dots and the wave keep it. */
    fun autoThickness(fontSizePx: Float): Float = max(1f, fontSizePx / 10f)

    /** A declared length is rounded first (1.5px draws 2 rows). */
    fun declaredThickness(px: Float): Float = max(1f, Math.round(px).toFloat())

    /** §2.5 `auto`: the space between the baseline and the underline. */
    fun underlineGap(thickness: Float): Float = max(1f, ceil(thickness / 2f))

    /** §2.6 `text-underline-position: auto` in vertical text: the underline lies under the EM BOX, whatever its thickness.
     *  Vertical text is centred on its line, so that edge is half an em from the middle of ascent and descent; Chrome adds
     *  1 px (16, 22, 32, 50 and 64 px; `sideways-*` keeps [underlineGap]). */
    fun verticalUnderlineGap(fontSizePx: Float): Float {
        val ascent = Math.round(fontSizePx * DecorationOps.ASCENT_EM)
        val descent = Math.round(fontSizePx * DecorationOps.DESCENT_EM)
        return floor((fontSizePx - (ascent - descent)) / 2f) + 1f
    }

    /**
     * Top of the line of [kind], downwards from the baseline. [ascentPx] is the face's ascent in whole pixels. The strike
     * is centred a third of the ascent above the baseline and keeps its fraction: the painters round it, each its way.
     */
    fun top(kind: LineKind, ascentPx: Float, thickness: Float, underlineOffsetPx: Float?): Float = when (kind) {
        // §2.5: a declared length replaces the gap (text-decoration-inset-007).
        LineKind.UNDERLINE -> underlineOffsetPx?.let { Math.round(it).toFloat() } ?: underlineGap(thickness)
        // The lower edge of the painted rows sits on the top of the text.
        LineKind.OVERLINE -> -ascentPx - floor(thickness)
        LineKind.LINE_THROUGH -> -ascentPx / 3f - thickness / 2f
    }

    /** Whole rows: the top rounds half down the page, the thickness drops its fraction. */
    fun solid(left: Float, top: Float, width: Float, thickness: Float): DecorationOps.Op =
        DecorationOps.Op.Band(left, wholeRow(top), width, max(1f, floor(thickness)))

    /** `double`: the line itself and a second one, one thickness and 1 px further from the text (below the letters for
     *  an underline and a strike, above them for an overline). */
    fun double(left: Float, top: Float, width: Float, thickness: Float, kind: LineKind): List<DecorationOps.Op> {
        val away = if (kind == LineKind.OVERLINE) -1f else 1f
        return listOf(
            solid(left, top, width, thickness),
            solid(left, top + away * (thickness + 1f), width, thickness),
        )
    }

    /** `wavy`: the wave is centred where the second line of `double` starts, a strike's wave on the line itself. The
     *  period and the reach of its control points are Blink's (text_decoration_info.cc). */
    fun wavy(left: Float, top: Float, width: Float, thickness: Float, kind: LineKind): DecorationOps.Op {
        val away = when (kind) {
            LineKind.UNDERLINE -> 1f
            LineKind.OVERLINE -> -1f
            LineKind.LINE_THROUGH -> 0f
        }
        return DecorationOps.Op.Wave(
            left = left, right = left + width,
            centerY = wholeRow(top + away * (thickness + 1f)) + 0.5f,
            period = 1f + 2f * Math.round(2f * thickness + 0.5f),
            reach = 0.5f + Math.round(3f * thickness + 0.5f),
            thickness = thickness,
        )
    }

    /** The browser's spelling and grammar marker: 2 px squares 2 px apart, the same at every font size (Chrome 155 at 16,
     *  24 and 32 px). The last square is cut where the word ends. */
    fun errorMarker(left: Float, top: Float, width: Float): List<DecorationOps.Op> {
        val from = floor(left)
        val to = floor(left + width)
        return generateSequence(from) { it + 4f }.takeWhile { it < to }
            .map { DecorationOps.Op.Band(it, wholeRow(top), minOf(2f, to - it), 2f) }.toList()
    }

    private fun wholeRow(y: Float): Float = floor(y + 0.5f)
}
