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
// paragraph of several lines is not re-broken. Nor is the rule exact: this
// shaper's advances differ a little from the browser's, so SHAPING_SLACK_PX is
// allowed on top, and a text really wider than its declared width by less than
// that stays on one line where a browser breaks it.
//
// No SwiftUI twin: SwiftUI lays out in fractions of a point.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlin.math.roundToInt

internal object RoundedWidthLine {

    /** How far a second text shaper's sum of advances may differ from the browser's,
     *  in device px. A tolerance, not part of CSS (see LIMITS above). */
    private const val SHAPING_SLACK_PX = 0.5f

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
        // At or under the box nothing was lost; well over the declared width the
        // text wraps in a browser too.
        return advance > wrapWidthPx && advance <= declared + SHAPING_SLACK_PX
    }
}
