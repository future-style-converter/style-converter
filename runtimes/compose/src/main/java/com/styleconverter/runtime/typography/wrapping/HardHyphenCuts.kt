package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.typography.inline.InlineRunFold

/**
 * HardHyphenCuts.kt
 * typography/wrapping — wave 56 (lane L17, unit U2-hyphen-break).
 *
 * "Did the fold break a line AFTER a literal hyphen?" — the third trigger of
 * [PreBreakPipeline]. css-text-3 §5.1 defers to UAX #14, whose class HY/BA
 * gives a break opportunity after U+002D and U+2010; Chromium takes it
 * ("… The block-" / "start border …", WPT css-break/borders-006). Android's
 * own line breaker does not: it moves `block-start` down whole, the paragraph
 * grows by one line and everything below it shifts (borders-006/-007 android
 * 0.8668), and a word too wide for its box is cut between letters instead
 * (css-text/hyphens/hyphens-none-012 android paints `regu-l` / `ation`).
 *
 * The fold in [GreedyLineBreaker] already models the opportunity, so the only
 * missing part is the decision to use its lines. That decision is narrow on
 * purpose: a run is taken from the platform only when the fold really cut at a
 * hyphen, and only when the fold can be trusted for the run's other breaks.
 */
object HardHyphenCuts {

    /**
     * How far (px) a run may exceed its box and still count as "one line that
     * lost a fraction to rounding". A shrink-to-fit box is as wide as its text,
     * rounded; Android then wraps the last word by a hair where the reference
     * does not wrap at all (css-anchor-position/anchor-center-safe). Cutting
     * such a run at its hyphen would trade one wrong picture for another.
     */
    private const val ROUNDING_PX = 2f

    /**
     * True when [lines] — the fold's output for [text] at [maxWidth] — contain
     * at least one break inside a word, and the run is one the fold models
     * completely. The caller asks the soft-hyphen question first
     * ([SoftHyphenCuts]), so for a run without U+00AD an in-word break can only
     * be a hard-hyphen one.
     */
    @JvmStatic
    fun took(text: String, lines: List<String>, maxWidth: Float, measure: (String) -> Float): Boolean {
        // No hyphen, nothing to take: the cheap exit of almost every run.
        if (text.none { it == '-' || it == '\u2010' }) return false
        // The platform knows opportunities the fold does not (after a dash, at
        // a zero-width space, between ideographs); such a run stays its own.
        if (text.any { unmodelled(it) }) return false
        // Each in-word break adds one word to the count; a break at a space adds none.
        if (words(lines) <= words(listOf(text))) return false
        // The rounding case above. A run with hard breaks is several lines anyway.
        return text.indexOf('\n') >= 0 || measure(text) > maxWidth + ROUNDING_PX
    }

    /**
     * True when the call site may let a hard-hyphen break replace the platform's
     * lines. The fold measures the run as ONE style with no inline boxes, so an
     * atom (its width is unknown to the measurer) or a member whose font differs
     * would put the breaks in the wrong places; and `text-align: justify` needs
     * the platform's own soft lines, because a hard newline ends justification.
     */
    @JvmStatic
    fun eligible(hasAtoms: Boolean, spans: List<InlineRunFold.Span>?, justified: Boolean): Boolean =
        !hasAtoms && !justified && spans.orEmpty().none {
            // Any attribute that changes a glyph's advance; ink and lines do not.
            it.style.fontSizePx != null || it.style.fontSizeEm != null ||
                it.style.fontWeight != null || it.style.italic
        }

    /** Space-separated words over all [lines] (the fold splits on U+0020 and newlines only). */
    private fun words(lines: List<String>): Int =
        lines.sumOf { l -> l.split(' ', '\n').count { it.isNotEmpty() } }

    /** Characters with a break opportunity the fold leaves out (its banner names them). */
    internal fun unmodelled(c: Char): Boolean =
        // En/em dash, zero-width space, tab, and the Unicode spaces other than U+0020.
        c == '\u2013' || c == '\u2014' || c == '\u200B' || c == '\t' ||
            c == '\u1680' || c in '\u2000'..'\u200A' || c == '\u205F' ||
            // Ideographs, kana, Hangul, full-width forms: a break between any two.
            c in '\u2E80'..'\u9FFF' || c in '\uAC00'..'\uD7AF' ||
            c in '\uF900'..'\uFAFF' || c in '\uFF00'..'\uFFEF' ||
            // Thai, Lao, Myanmar, Khmer: the platform breaks by dictionary.
            c in '\u0E00'..'\u0EFF' || c in '\u1000'..'\u109F' || c in '\u1780'..'\u17FF'
}
