package com.styleconverter.runtime.typography.wrapping

// Wave 57 — one line of text whose box lost the fraction of its width.
//
// Android lays out in whole pixels, so `width: 73.2656px` becomes a 73 px box
// (sizing/ExactWidthOverflow.kt). When the width was taken from the text itself
// (a computed-style bake writes exactly that), the text is a fraction of a pixel
// wider than its rounded box and Minikin moves the last word to a second line:
// css-pseudo/first-letter-text-and-display-change drew "Filler" over "Text".
// CSS has no such rounding (css-values-4 §6: a length is a real number of units), so
// the line fits and css-text-3 §5 allows no break there.
//
// The answer is only "do not wrap this run": the box keeps its rounded width and
// the glyphs reach over its edge by less than one pixel, as they do in Chrome's
// own device-pixel snapping. LIMITS, on purpose: the run reads its OWN declared
// px width, so text in an auto-width box inside a rounded one still wraps, and a
// paragraph of several lines is not re-broken. Nor is the rule exact: the capture
// device reports line advances in whole pixels too (74.0 for the 73.2656 px of
// "Filler Text", 260.0 for a 259.406 px line, read in logcat on 2026-12-25), so the
// limit is the declared width rounded UP, and a text really wider than its declared
// width by less than that pixel stays on one line where a browser breaks it.
//
// No SwiftUI twin: SwiftUI lays out in fractions of a point.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

internal object RoundedWidthLine {

    /**
     * Does [text] fit the declared width, but not the rounded one?
     *
     * @param wrapWidthPx the width the paragraph is laid out in; ≤ 0 before the
     *   first layout pass, and always outside composed WPT capture.
     * @param advancePx the one-line width of a text; asked last, because it shapes.
     */
    fun fits(
        properties: List<IRProperty>,
        text: String,
        wrapWidthPx: Int,
        density: Float,
        advancePx: (String) -> Float,
    ): Boolean {
        // An author's line break makes more than one line; no width can undo it.
        if (wrapWidthPx <= 0 || text.isEmpty() || '\n' in text) return false
        // The last declaration wins, as in the cascade. `auto`, % and font units
        // are null here and keep today's wrapping.
        val declared = (ValueExtractors.extractDp(properties.lastOrNull { it.type == "Width" }?.data)
            ?: return false).value * density
        // The paragraph must stand in exactly that box, rounded DOWN. This also
        // leaves out a border-box width, which is wider than its text's box.
        if (wrapWidthPx != declared.roundToInt() || wrapWidthPx >= declared) return false
        val advance = advancePx(text)
        // At or under the box nothing was lost; past the whole pixel that holds the
        // declared width the text wraps in a browser too.
        return advance > wrapWidthPx && advance <= ceil(declared)
    }

    /**
     * The same loss inside a paragraph (wave 58, lane L11): its lines, when one of them
     * fits only the declared width; null when Minikin's own lines are right. Only for plain
     * text in a monospace face, where a line is [cellPx] times its characters: nothing else
     * proves a line without the device's whole-pixel advances. A `width: 45ch` box is the
     * case: 45 × 9.6328 = 433.4766 px in a 433.469 px box, which fits because a browser
     * keeps widths in 1/64 px (css-pseudo/first-line-line-height-001).
     */
    fun monospaceLines(
        properties: List<IRProperty>,
        text: String,
        wrapWidthPx: Int,
        density: Float,
        cellPx: () -> Float?,
        advancePx: (String) -> Float,
    ): List<String>? {
        // Hyphens break by rules of their own.
        if (wrapWidthPx <= 0 || text.isEmpty() || text.any { it !in ' '..'~' || it == '-' }) return null
        val declared = (ValueExtractors.extractDp(properties.lastOrNull { it.type == "Width" }?.data)
            ?: return null).value * density
        if (wrapWidthPx != declared.roundToInt() || wrapWidthPx >= declared) return null
        val cell = cellPx() ?: return null
        // Every character of a monospace face is as wide as its "0"; spacing would show here too.
        if (listOf("i", "W").any { abs(advancePx(it.repeat(10)) - 10 * cell) > 1f }) return null
        val lines = GreedyLineBreaker.lines(text, declared, { floor(it.length * cell * 64f) / 64f })
        if (lines.any { it.length * cell > declared + 1f / 64f }) return null     // a word with nowhere to break
        return lines.takeIf { all -> all.any { it.length * cell > wrapWidthPx } }
    }
}
