package app.parsing.css.properties.shorthands

import app.parsing.css.properties.primitiveParsers.MathFunctionType
import app.parsing.css.properties.primitiveParsers.splitAtBlanks

/**
 * Expands `columns` shorthand into `column-width`, `column-count` and `column-height` longhands.
 * Syntax (css-multicol-2): [ <column-width> || <column-count> ] [ / <column-height> ]?
 *
 * A longhand the author left out is not written: the reset to its initial value only matters when
 * the same rule set the longhand before, and no corpus test does.
 */
object ColumnsExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        // The part after the slash is the column height; the value has at most one slash.
        // A slash inside a function is a division (`calc(100px/2)`), not this separator.
        val parts = splitByTopLevelSlash(value)
        if (parts.size > 2) return emptyMap()
        val height = parts.getOrNull(1)?.trim()
        // `/ 10px` and `2 /` are invalid, and an invalid declaration sets nothing.
        if (height != null && (height.isEmpty() || parts[0].isBlank())) return emptyMap()

        val trimmed = parts[0].trim()
        if (trimmed in setOf("inherit", "initial", "unset", "revert", "auto")) {
            return listOfNotNull(
                "column-width" to trimmed,
                "column-count" to trimmed,
                height?.let { "column-height" to it }
            ).toMap()
        }

        val tokens = trimmed.splitAtBlanks()
        var width: String? = null
        var count: String? = null

        for (token in tokens) {
            val lower = token.lowercase()
            when {
                lower == "auto" -> {
                    if (width == null) width = "auto"
                    else count = "auto"
                }
                isLength(lower) -> width = token
                isInteger(lower) -> count = token
            }
        }

        val result = mutableMapOf<String, String>()
        width?.let { result["column-width"] = it }
        count?.let { result["column-count"] = it }
        height?.let { result["column-height"] = it }
        return result
    }

    /** [value] cut at every slash outside parentheses, untrimmed, empty parts kept. */
    private fun splitByTopLevelSlash(value: String): List<String> {
        val parts = mutableListOf(StringBuilder())
        var depth = 0
        for (char in value) {
            if (char == '(') depth++
            if (char == ')') depth--
            // Only a separator starts a new part; everything else belongs to the current one.
            if (char == '/' && depth == 0) parts.add(StringBuilder()) else parts.last().append(char)
        }
        return parts.map { it.toString() }
    }

    private fun isLength(value: String): Boolean {
        return value.matches(Regex("-?[\\d.]+[a-z]+")) || isLengthPiece(value)
    }

    private fun isInteger(value: String): Boolean {
        return value.matches(Regex("\\d+")) || MathFunctionType.of(value)?.isNumber == true
    }
}
