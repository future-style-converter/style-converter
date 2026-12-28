package app.parsing.css.properties.longhands.layout.advanced

import app.irmodels.IRProperty
import app.irmodels.properties.layout.advanced.PositionAreaProperty
import app.irmodels.properties.layout.advanced.PositionAreaValue
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.ExpressionDetector
import app.parsing.css.properties.primitiveParsers.GlobalKeywords

object PositionAreaPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty {
        val trimmed = value.trim()
        val lower = trimmed.lowercase()

        // Handle global keywords
        if (GlobalKeywords.isGlobalKeyword(lower)) {
            val kw = PositionAreaValue.Keyword(lower)
            return PositionAreaProperty(kw, kw)
        }

        // Handle var(), env(), calc() expressions
        if (ExpressionDetector.containsExpression(lower)) {
            val raw = PositionAreaValue.Raw(trimmed)
            return PositionAreaProperty(raw, raw)
        }

        val parts = lower.split(Regex("\\s+"))
        if (parts.isEmpty()) {
            val raw = PositionAreaValue.Raw(trimmed)
            return PositionAreaProperty(raw, raw)
        }

        if (parts.size > 1) {
            // `right bottom` is `bottom right`: a word that names a column may stand first (css-anchor-position-1 §3.1.1).
            val swapped = COLUMN.matches(parts[0]) || ROW.matches(parts[1])
            return PositionAreaProperty(parseAreaValue(parts[if (swapped) 1 else 0]), parseAreaValue(parts[if (swapped) 0 else 1]))
        }
        // One word: a side of one axis takes the whole of the other (`bottom` is `bottom span-all`); a word that
        // belongs to no axis (`center`, `start`, `span-all`, `none`) stands for both.
        val one = parseAreaValue(parts[0])
        return PositionAreaProperty(
            if (COLUMN.matches(parts[0])) PositionAreaValue.SpanAll else one,
            if (ROW.matches(parts[0])) PositionAreaValue.SpanAll else one
        )
    }

    private val ROW = Regex("(?:span-)?(?:top|bottom|(?:self-)?(?:y|block)-(?:self-)?(?:start|end))")
    private val COLUMN = Regex("(?:span-)?(?:left|right|(?:self-)?(?:x|inline)-(?:self-)?(?:start|end))")

    private fun parseAreaValue(s: String): PositionAreaValue {
        return when (s) {
            "none" -> PositionAreaValue.None
            "top" -> PositionAreaValue.Top
            "bottom" -> PositionAreaValue.Bottom
            "left" -> PositionAreaValue.Left
            "right" -> PositionAreaValue.Right
            "center" -> PositionAreaValue.Center
            "block-start" -> PositionAreaValue.BlockStart
            "block-end" -> PositionAreaValue.BlockEnd
            "inline-start" -> PositionAreaValue.InlineStart
            "inline-end" -> PositionAreaValue.InlineEnd
            "span-all" -> PositionAreaValue.SpanAll
            "span-left" -> PositionAreaValue.SpanLeft
            "span-right" -> PositionAreaValue.SpanRight
            "span-top" -> PositionAreaValue.SpanTop
            "span-bottom" -> PositionAreaValue.SpanBottom
            "span-block-start" -> PositionAreaValue.SpanBlockStart
            "span-block-end" -> PositionAreaValue.SpanBlockEnd
            "span-inline-start" -> PositionAreaValue.SpanInlineStart
            "span-inline-end" -> PositionAreaValue.SpanInlineEnd
            "self-block-start" -> PositionAreaValue.SelfBlockStart
            "self-block-end" -> PositionAreaValue.SelfBlockEnd
            "self-inline-start" -> PositionAreaValue.SelfInlineStart
            "self-inline-end" -> PositionAreaValue.SelfInlineEnd
            else -> PositionAreaValue.Raw(s)
        }
    }
}
