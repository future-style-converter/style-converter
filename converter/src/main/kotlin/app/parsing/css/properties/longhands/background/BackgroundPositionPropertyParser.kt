package app.parsing.css.properties.longhands.background

import app.irmodels.IRPercentage
import app.irmodels.IRProperty
import app.irmodels.properties.background.BackgroundPositionProperty
import app.irmodels.properties.background.BackgroundPositionProperty.PositionValue
import app.irmodels.properties.background.BackgroundPositionProperty.EdgeValue
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath
import app.parsing.css.properties.primitiveParsers.TokenizationUtils
import app.parsing.css.properties.shorthands.BackgroundPositionExpander
import app.parsing.css.properties.primitiveParsers.GlobalKeywords

/**
 * Parser for the `background-position` property.
 *
 * Syntax: <position> [, <position>]*
 * Where <position> is: [left|center|right|<length-percentage>] [top|center|bottom|<length-percentage>]?
 *
 * Examples:
 * - "center" → center center
 * - "top left" → left top
 * - "50% 100%" → 50% 100%
 * - "10px 20px" → 10px 20px
 * - "right 10px bottom 20px" → right 10px bottom 20px (4-value syntax)
 */
object BackgroundPositionPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim().lowercaseKeepingMath()

        // Handle global keywords
        if (GlobalKeywords.isGlobalKeyword(trimmed)) {
            return BackgroundPositionProperty(listOf(PositionValue.Keyword(trimmed)))
        }

        // Split by commas for multiple positions
        val positions = splitByComma(trimmed).mapNotNull { parsePosition(it.trim()) }

        if (positions.isEmpty()) return null

        return BackgroundPositionProperty(positions)
    }

    private fun parsePosition(value: String): PositionValue? {
        val parts = TokenizationUtils.tokenizeByWhitespace(value)

        return when (parts.size) {
            1 -> parseSingleValue(parts[0])
            2 -> parseTwoValues(parts[0], parts[1])
            3, 4 -> parseEdgeOffsets(parts)
            else -> PositionValue.Raw(value)
        }
    }

    private fun parseSingleValue(value: String): PositionValue {
        return when (value) {
            "center" -> PositionValue.Center
            "top" -> PositionValue.TwoValue(EdgeValue.Center, EdgeValue.Top)
            "bottom" -> PositionValue.TwoValue(EdgeValue.Center, EdgeValue.Bottom)
            "left" -> PositionValue.TwoValue(EdgeValue.Left, EdgeValue.Center)
            "right" -> PositionValue.TwoValue(EdgeValue.Right, EdgeValue.Center)
            else -> {
                val parsed = parseEdgeValue(value, "right")
                if (parsed != null) {
                    PositionValue.TwoValue(parsed, EdgeValue.Center)
                } else {
                    PositionValue.Raw(value)
                }
            }
        }
    }

    private fun parseTwoValues(first: String, second: String): PositionValue {
        // CSS 2.2 §14.2.1 (background-position): keyword pairs may be written vertical-first, and the wire
        // names its axes, so `top left` must leave here as x=left y=top. The natives read
        // the two axes separately and do not know `top` as a horizontal edge.
        val swap = BackgroundPositionExpander.isVerticalFirst(first, second)
        val x = if (swap) second else first
        val y = if (swap) first else second
        val xVal = parseEdgeValue(x, "right") ?: return PositionValue.Raw("$first $second")
        val yVal = parseEdgeValue(y, "bottom") ?: return PositionValue.Raw("$first $second")
        return PositionValue.TwoValue(xVal, yVal)
    }

    /** `right 10px bottom 20px`, `right 10px top`: an edge and its offset per axis. */
    private fun parseEdgeOffsets(parts: List<String>): PositionValue {
        val raw = PositionValue.Raw(parts.joinToString(" "))
        val (x, y) = BackgroundPositionSyntax.axes(parts) ?: return raw
        return PositionValue.TwoValue(parseEdgeValue(x, "right") ?: return raw, parseEdgeValue(y, "bottom") ?: return raw)
    }

    /** One axis. [farEdge] is the name of its end, for `calc(100% - 10px)`; other expressions are null (raw). */
    private fun parseEdgeValue(text: String, farEdge: String): EdgeValue? {
        val value = BackgroundPositionSyntax.normalized(BackgroundPositionSyntax.withoutCalc(text, farEdge))
        if (value.startsWith("$farEdge ")) {
            return LengthParser.parse(value.substringAfter(' '), percentInMath = true)?.let { EdgeValue.EdgeOffset(farEdge.uppercase(), it) }
        }
        return when (value) {
            "center" -> EdgeValue.Center
            "top" -> EdgeValue.Top
            "bottom" -> EdgeValue.Bottom
            "left" -> EdgeValue.Left
            "right" -> EdgeValue.Right
            else -> {
                if (value.endsWith("%")) {
                    val percent = value.dropLast(1).toDoubleOrNull() ?: return null
                    EdgeValue.Percentage(IRPercentage(percent))
                } else {
                    val length = LengthParser.parse(value, percentInMath = true) ?: return null
                    EdgeValue.Length(length)
                }
            }
        }
    }

    private fun splitByComma(value: String): List<String> {
        val result = mutableListOf<String>()
        var current = StringBuilder()
        var depth = 0

        for (char in value) {
            when (char) {
                '(' -> { depth++; current.append(char) }
                ')' -> { depth--; current.append(char) }
                ',' -> {
                    if (depth == 0) {
                        if (current.isNotEmpty()) {
                            result.add(current.toString())
                            current = StringBuilder()
                        }
                    } else {
                        current.append(char)
                    }
                }
                else -> current.append(char)
            }
        }

        if (current.isNotEmpty()) {
            result.add(current.toString())
        }

        return result
    }
}
