// DecorationInkSkip.kt — `text-decoration-skip-ink` for lowered words (wave 57).
//
// TWIN of runtimes/swiftui/…/typography/decoration/DecorationInkSkip.swift.
package com.styleconverter.runtime.typography

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.InlineSpanRing
import com.styleconverter.runtime.typography.inline.ShiftedSpanLineGrowth

/**
 * css-text-decor-4 §2.8: with the initial `auto`, an underline stops where it
 * would cross the ink of the letters. A paragraph's underline keeps its place
 * under the unshifted baseline (§2.1), so it runs through the middle of a
 * `<sub>`, and there Chromium leaves the whole word free: the spaces between
 * its letters are smaller than the clearance (css-text-decor/text-decoration-
 * inset-005 and -006).
 *
 * Only those words are modelled. The short gaps around a "g" or "p" standing on
 * the baseline need glyph outlines, which neither native text API hands out;
 * they stay undrawn, as before.
 */
object DecorationInkSkip {

    /** Height of the lower-case letters, in em ("o" of the bundled Inter). */
    private const val X_HEIGHT_EM = 0.5527f

    /** One lowered word: its range in the drawn text and the rows of its small
     *  letters, counted downwards from the paragraph's baseline. */
    data class Word(val from: Int, val to: Int, val inkTopPx: Float, val inkBottomPx: Float)

    /**
     * The lowered words of a label that draws [lines]; [spans] index [runText],
     * the result indexes [drawn]. Any face counts, as on iOS: every face lowers
     * the word, and the height of its small letters differs little. A text the
     * spans cannot be matched to is drawn without them, so nothing is lowered.
     */
    fun forLabel(
        properties: List<IRProperty>, lines: List<DecorationColorOps.DecorationLine>,
        runText: String?, drawn: String, spans: List<InlineRunFold.Span>?, fontSizePx: Float,
    ): List<Word> =
        // Only an underline skips ink here; the other kinds keep their painter.
        if (lines.none { it.kind == DecorationColorOps.LineKind.UNDERLINE }) emptyList()
        else words(properties, ShiftedSpanLineGrowth.ranges(runText.orEmpty(), drawn, spans.orEmpty()), fontSizePx)

    /** The lowered words of a paragraph; none with `skip-ink: none`. */
    fun words(
        properties: List<IRProperty>, members: List<ShiftedSpanLineGrowth.Range>, fontSizePx: Float,
    ): List<Word> {
        // The author asked for an uninterrupted line.
        val declared = properties.lastOrNull { it.type == "TextDecorationSkipInk" }
        if (declared != null && ValueExtractors.extractKeyword(declared.data).equals("none", ignoreCase = true)) {
            return emptyList()
        }
        return members.mapNotNull { m ->
            // Raised words stand clear of the line. The rows are whole ones, as
            // Android paints them; iOS keeps the fraction (`baselineOffset`).
            val shift = m.style.shift?.takeUnless { it.up } ?: return@mapNotNull null
            val size = m.style.fontSizePx ?: ((m.style.fontSizeEm ?: 1f) * fontSizePx)
            val bottom = -InlineSpanRing.paintedShiftPx(shift, fontSizePx).toFloat()
            Word(m.start, m.end, bottom - X_HEIGHT_EM * size, bottom)
        }
    }

    /** The words a line of [thickness] crosses whose top is [topPx] under the baseline. */
    fun crossed(words: List<Word>, topPx: Float, thickness: Float): List<Word> =
        words.filter { topPx < it.inkBottomPx && topPx + thickness > it.inkTopPx }

    /** What is left of [left]..[right] once the [gaps] are taken out. */
    fun parts(left: Float, right: Float, gaps: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val out = mutableListOf<Pair<Float, Float>>()
        // Where the next piece starts.
        var at = left
        for ((gapLeft, gapRight) in gaps.sortedBy { it.first }) {
            if (gapLeft > at) out += at to minOf(gapLeft, right)
            at = maxOf(at, gapRight)
            if (at >= right) return out
        }
        out += at to right
        return out
    }
}
