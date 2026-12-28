package app.parsing.css.properties.shorthands

// A6#14 — clone consolidation: this expander used to carry private
//   `splitPreservingFunctions` (1 copy), byte-identical to TokenizationUtils.tokenizeByWhitespace
//   — its 1 call site now calls the shared utility instead.
// One tokenizer rule, one body: a per-expander copy is exactly how the
// wave-47 border-shorthand defect (fix one, miss six) became possible.
import app.parsing.css.properties.longhands.background.BackgroundPositionSyntax
import app.parsing.css.properties.primitiveParsers.TokenizationUtils

/**
 * Expands the `background-position` shorthand property.
 *
 * Syntax: background-position: <x> <y>?
 *
 * Examples:
 * - "center" → background-position-x: center, background-position-y: center
 * - "left top" → background-position-x: left, background-position-y: top
 * - "50% 25%" → background-position-x: 50%, background-position-y: 25%
 * - "10px 20px" → background-position-x: 10px, background-position-y: 20px
 * - "bottom right" → background-position-x: right, background-position-y: bottom
 * - "right 10px bottom 20px" → (4-value syntax, each edge keeps its offset)
 * - "bottom 20px right 10px" → same as above, the vertical pair may come first
 * - "right 10px top" → x: right 10px, y: top (3-value syntax, one edge without an offset)
 * - "calc(100% - 20px) calc(100% - 10px)" → (preserves calc expressions)
 * - "0 0, 10px 10px" → background-position: 0 0, 10px 10px (one entry per layer)
 */
object BackgroundPositionExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val trimmed = value.trim()

        // One place per layer (css-backgrounds-3 §2.1): the two axis longhands hold one value each, so a list goes on
        // whole, as the `background` shorthand writes it. A list that says the same for every layer stays one value.
        val places = splitByComma(trimmed).map { it.trim() }
        if (places.distinct().size > 1) return mapOf("background-position" to places.joinToString(", "))

        val parts = TokenizationUtils.tokenizeByWhitespace(places.firstOrNull() ?: trimmed)

        return when (parts.size) {
            1 -> {
                // Single value: if it's a horizontal keyword, y defaults to center
                // if it's a vertical keyword, x defaults to center
                // otherwise both get the same value
                val v = parts[0]
                when (v.lowercase()) {
                    "left", "right" -> mapOf(
                        "background-position-x" to v,
                        "background-position-y" to "center"
                    )
                    "top", "bottom" -> mapOf(
                        "background-position-x" to "center",
                        "background-position-y" to v
                    )
                    // One length or percentage is the horizontal one, the other axis is centred
                    // (css-backgrounds-3 §2.6). A global keyword goes to both.
                    else -> mapOf(
                        "background-position-x" to v,
                        "background-position-y" to
                            (if (v[0].isLetter() && !v.contains('(')) v else "center")
                    )
                }
            }
            2 -> {
                // CSS 2.2 §14.2.1 (background-position): a pair of KEYWORDS may come in either order, so
                // `bottom right` is x=right y=bottom. Reading it positionally sent `bottom`
                // to the x longhand, which rejects it (WPT background-attachment-350).
                val verticalFirst = isVerticalFirst(parts[0], parts[1])
                mapOf(
                    "background-position-x" to (if (verticalFirst) parts[1] else parts[0]),
                    "background-position-y" to (if (verticalFirst) parts[0] else parts[1])
                )
            }
            3, 4 -> BackgroundPositionSyntax.axes(parts)?.let { (x, y) ->
                // Edge + offset pairs, each offset travels with its own edge.
                mapOf("background-position-x" to x, "background-position-y" to y)
            } ?: emptyMap()
            else -> emptyMap()
        }
    }

    // The edge names of each axis; `center` belongs to both and so never decides the order.
    private val horizontalEdges = setOf("left", "right")
    private val verticalEdges = setOf("top", "bottom")

    /**
     * True when two position keywords were written vertical-first. Both must be KEYWORDS:
     * with a length in the pair the order is fixed (`bottom 10px` is invalid CSS), so such a
     * value keeps its positional reading and is rejected by the longhand parser as before.
     * Shared with BackgroundPositionPropertyParser, which reads the same pairs when they
     * arrive through the `background` shorthand instead of through this expander.
     */
    internal fun isVerticalFirst(first: String, second: String): Boolean {
        val a = first.lowercase()   // CSS keywords are ASCII case-insensitive
        val b = second.lowercase()
        return (a in verticalEdges && (b in horizontalEdges || b == "center")) ||
               (a == "center" && b in horizontalEdges)
    }

    private fun splitByComma(value: String): List<String> {
        val result = mutableListOf<String>()
        var current = StringBuilder()
        var parenDepth = 0

        for (char in value) {
            when {
                char == '(' -> { parenDepth++; current.append(char) }
                char == ')' -> { parenDepth--; current.append(char) }
                char == ',' && parenDepth == 0 -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current = StringBuilder()
                    }
                }
                else -> current.append(char)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }
}
