package app.parsing.css.properties.shorthands

// A6#14 — clone consolidation: this expander used to carry private
//   `splitPreservingFunctions` (1 copy), byte-identical to TokenizationUtils.tokenizeByWhitespace
//   — its 1 call site now calls the shared utility instead.
// One tokenizer rule, one body: a per-expander copy is exactly how the
// wave-47 border-shorthand defect (fix one, miss six) became possible.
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
 * - "calc(100% - 20px) calc(100% - 10px)" → (preserves calc expressions)
 */
object BackgroundPositionExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val trimmed = value.trim()

        // Handle comma-separated multiple backgrounds by taking the first one
        val firstPosition = if (trimmed.contains(",")) {
            splitByComma(trimmed).firstOrNull()?.trim() ?: trimmed
        } else {
            trimmed
        }

        val parts = TokenizationUtils.tokenizeByWhitespace(firstPosition)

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
                    else -> mapOf(
                        "background-position-x" to v,
                        "background-position-y" to v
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
            4 -> {
                // 4-value syntax: e.g., "right 10px bottom 20px"
                // Edge + offset pairs. Same either-order rule as the 2-value form, decided on
                // the two edge keywords; each offset travels with its own edge.
                val first = "${parts[0]} ${parts[1]}"
                val second = "${parts[2]} ${parts[3]}"
                val verticalFirst = isVerticalFirst(parts[0], parts[2])
                mapOf(
                    "background-position-x" to (if (verticalFirst) second else first),
                    "background-position-y" to (if (verticalFirst) first else second)
                )
            }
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
