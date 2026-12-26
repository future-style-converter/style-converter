package app.parsing.css.properties.shorthands

import app.parsing.css.properties.longhands.borders.CornerShapeLonghandParser
import app.parsing.css.properties.primitiveParsers.TokenizationUtils

/** css-borders-4 `corner-shape: <corner-shape-value>{1,4}`, in the corner order of `border-radius`. */
object CornerShapeExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val v = cornerShapeTokens(value, max = 4) ?: return emptyMap()
        // A missing corner repeats the diagonally opposite one; a missing top-right the top-left.
        val (tl, tr) = v[0] to (v.getOrNull(1) ?: v[0])
        return linkedMapOf(
            "corner-top-left-shape" to tl,
            "corner-top-right-shape" to tr,
            "corner-bottom-right-shape" to (v.getOrNull(2) ?: tl),
            "corner-bottom-left-shape" to (v.getOrNull(3) ?: tr),
        )
    }
}

/** `corner-top-shape`, `corner-inline-start-shape` and their siblings: the two corners of one side, start first. */
class CornerSideShapeExpander(private val first: String, private val second: String) : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val v = cornerShapeTokens(value, max = 2) ?: return emptyMap()
        return linkedMapOf("corner-$first-shape" to v[0], "corner-$second-shape" to (v.getOrNull(1) ?: v[0]))
    }
}

/**
 * The values of a corner-shape shorthand, or null when the declaration is invalid: one bad value
 * drops the WHOLE declaration (css-syntax-3), so nothing is set. A single other value (a css-wide
 * keyword, a `var()`) is handed to every longhand, whose own route judges it.
 */
private fun cornerShapeTokens(value: String, max: Int): List<String>? {
    val tokens = TokenizationUtils.tokenizeByWhitespace(value.trim())
    if (tokens.isEmpty() || tokens.size > max) return null
    if (tokens.size > 1 && tokens.any { CornerShapeLonghandParser.parseShape(it) == null }) return null
    return tokens
}
