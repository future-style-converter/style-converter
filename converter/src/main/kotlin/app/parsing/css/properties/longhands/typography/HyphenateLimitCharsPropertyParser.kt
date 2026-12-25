package app.parsing.css.properties.longhands.typography

import app.parsing.css.properties.longhands.PropertyParser
import app.irmodels.IRProperty
import app.irmodels.properties.typography.HyphenateLimitCharsProperty
import app.irmodels.properties.typography.HyphenateLimitCharsValue
import app.parsing.css.properties.primitiveParsers.ExpressionDetector
import app.parsing.css.properties.primitiveParsers.GlobalKeywords

/**
 * Parser for `hyphenate-limit-chars` property.
 *
 * Syntax: [ auto | <integer> ]{1,3} (word-min chars-before chars-after)
 */
object HyphenateLimitCharsPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty {
        val trimmed = value.trim()
        val lower = trimmed.lowercase()

        // Handle global keywords
        if (GlobalKeywords.isGlobalKeyword(lower)) {
            return HyphenateLimitCharsProperty(HyphenateLimitCharsValue.Keyword(lower))
        }

        // Handle var(), env(), calc() expressions
        if (ExpressionDetector.containsExpression(lower)) {
            return HyphenateLimitCharsProperty(HyphenateLimitCharsValue.Raw(trimmed))
        }

        // Handle auto
        if (lower == "auto") {
            return HyphenateLimitCharsProperty(HyphenateLimitCharsValue.Auto)
        }

        // One to three positions, each an <integer> or `auto` on its own (css-text-4 §5.4).
        val parts = lower.split(Regex("""\s+"""))
        // Anything else (`6 foo`, four tokens) is not a value this grammar has: keep the
        // author's text instead of guessing which part was meant.
        if (parts.size > 3 || parts.any { it != "auto" && it.toIntOrNull() == null }) {
            return HyphenateLimitCharsProperty(HyphenateLimitCharsValue.Raw(trimmed))
        }

        // `auto` and an absent position both become null; the readers print `auto` for null,
        // which is what css-text-4 gives an omitted first/second value. An omitted third
        // value means "same as the second" and the web extractor trims it back to an omission.
        // Known gap: a written third `auto` after an integer second (`6 2 auto`) cannot be told
        // from an omitted one on this wire, so it reads as `6 2`. No corpus value has that shape.
        val wordMin = parts[0].toIntOrNull()
        val charsBefore = parts.getOrNull(1)?.toIntOrNull()
        val charsAfter = parts.getOrNull(2)?.toIntOrNull()

        return HyphenateLimitCharsProperty(
            HyphenateLimitCharsValue.Values(wordMin, charsBefore, charsAfter)
        )
    }
}
