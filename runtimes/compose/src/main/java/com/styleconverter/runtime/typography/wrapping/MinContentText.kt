package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength

/**
 * MinContentText.kt
 * typography/wrapping — wave 57 (lane L4, unit U1-min-content).
 *
 * The line breaks of a text box whose width is `min-content`. css-sizing-3
 * §5.1: the min-content inline size is the narrowest width at which nothing
 * overflows once EVERY soft wrap opportunity is taken, i.e. the widest piece
 * of text between two opportunities. Neither platform's text answers that for
 * a word that can only break at a hyphen: Compose was asked for one em (a cap
 * copied from an old web harness that broke inside words) and SwiftUI for one
 * pixel, so WPT css-text/hyphens/hyphens-auto-min-content (`2020-12-12`) was a
 * column of single digits on Android and an empty sliver on iOS, where the
 * reference has a box holding `2020-` and `12-12`.
 *
 * The pieces come from the same fold that breaks every other run
 * ([WordBreakOpportunities] / [GreedyLineBreaker]), so the width and the lines
 * cannot disagree. Pure Kotlin. Twin: MinContentText.swift.
 */
object MinContentText {

    /** Is the box's used width the `min-content` keyword? The last declaration wins, as in the cascade. */
    @JvmStatic
    fun sizesTheBox(properties: List<IRProperty>): Boolean {
        val width = properties.lastOrNull { it.type == "Width" || it.type == "InlineSize" } ?: return false
        return (extractLength(width.data) as? LengthValue.Intrinsic)?.kind == LengthValue.IntrinsicKind.MIN_CONTENT
    }

    /**
     * The run's lines at its own min-content width, or null when this module
     * does not model the run and the caller keeps its previous path.
     *
     * @param text the display string, after text-transform and soft-hyphen policy.
     * @param hyphenChar what a taken soft hyphen paints; its width is part of
     *   the piece it ends (css-text-3 §5.3).
     * @param measure single-line advance in the render style.
     */
    @JvmStatic
    fun lines(text: String, hyphenChar: String, measure: (String) -> Float): List<String>? {
        // A break after a dash, at a zero-width space, between ideographs or in
        // a dictionary script is one the fold cannot place, so the widest piece
        // would come out too wide. Named, then left to the older path.
        if (text.any(HardHyphenCuts::unmodelled)) {
            // runCatching: android.util.Log is a stub in the JVM suite.
            runCatching {
                PropertyTracker.logUnhandled(
                    "Width", "min-content — the text breaks at opportunities the fold does not model"
                )
            }
            return null
        }
        // Nothing to size: an empty or all-space run has no piece.
        val widest = text.split(' ', '\n').filter { it.isNotEmpty() }
            .flatMap { pieces(it, hyphenChar) }
            .maxOfOrNull(measure) ?: return null
        // At exactly that width every piece fits, so no line can overflow.
        return GreedyLineBreaker.lines(text, widest, measure, hyphenChar)
    }

    /** One word cut at every one of its opportunities, painted hyphens included. */
    private fun pieces(raw: String, hyphenChar: String): List<String> {
        val word = WordBreakOpportunities.analyze(raw)
        var from = 0
        // Each op ends a piece; what follows the last op is the final piece.
        val heads = word.ops.map { op ->
            word.text.substring(from, op.offset).also { from = op.offset } +
                if (op.paintsHyphen) hyphenChar else ""
        }
        return heads + word.text.substring(from)
    }
}
