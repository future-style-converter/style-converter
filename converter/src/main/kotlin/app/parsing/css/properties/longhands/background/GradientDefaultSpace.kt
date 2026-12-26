package app.parsing.css.properties.longhands.background

import app.parsing.css.properties.primitiveParsers.TokenizationUtils

/**
 * The colour space a gradient blends in when its author named none.
 *
 * css-color-4 §13 ("Color Interpolation"): sRGB while every colour is written in the legacy
 * syntax, Oklab as soon as one is not. The runtimes read an absent `interp` key as sRGB, so
 * the modern case has to be spelled out on the wire; before wave 57 it was left off and
 * `linear-gradient(to right, rgb(255, 0, 0), color(srgb 0 1 0))` came out dark olive in the
 * middle instead of bright (WPT css-images css-color-4-colors-default-to-oklab-gradient and
 * rows 3 and 4 of gradient-analogous-missing-components-004).
 *
 * Decided on the raw stop text: once parsed, `rgb(none 255 0)` is the same value as the legacy
 * `rgb(0, 255, 0)`.
 */
internal object GradientDefaultSpace {

    /** The clause written to the wire for a modern gradient without an authored one. */
    private const val OKLAB = "in oklab"

    /** Functions that always give a modern colour: the css-color-4 ones, and color-mix(),
     *  whose result is a `color()` or lab-family value whatever its inputs were. */
    private val MODERN_FUNCTIONS = listOf(
        "color(", "color-mix(", "lab(", "lch(", "oklab(", "oklch(",
    )

    /** The functions that are legacy unless a component is `none` or the colour is relative. */
    private val LEGACY_FUNCTIONS = listOf("rgb(", "rgba(", "hsl(", "hsla(", "hwb(")

    /** [authored] when the gradient has a clause, else `in oklab` or null (= sRGB) from the
     *  comma-separated stop [segments]. */
    fun of(authored: String?, segments: List<String>): String? =
        authored ?: OKLAB.takeIf { segments.any(::isModernStop) }

    /** Does this `<color> <position>*` segment start with a non-legacy colour? */
    private fun isModernStop(segment: String): Boolean {
        // The colour is one token: the tokenizer keeps a function and its arguments together.
        val color = TokenizationUtils.tokenizeByWhitespace(segment).firstOrNull()?.lowercase() ?: return false
        if (MODERN_FUNCTIONS.any { color.startsWith(it) }) return true
        // Names, hex, currentcolor and var() stay sRGB: legacy, or not knowable here.
        if (LEGACY_FUNCTIONS.none { color.startsWith(it) }) return false
        // `none` and `rgb(from …)` exist only in the modern syntax (css-color-4 §4.4,
        // css-color-5 §4.1), so either one makes the whole colour modern.
        val words = color.substringAfter('(').removeSuffix(")").split(' ', ',', '/', '\t', '\n')
        return "none" in words || words.firstOrNull { it.isNotEmpty() } == "from"
    }
}
