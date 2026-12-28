package app.parsing.css.properties.longhands.lists

import app.parsing.css.properties.primitiveParsers.CssStringParser
import app.irmodels.IRProperty
import app.irmodels.properties.content.QuotesProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.ExpressionDetector
import app.parsing.css.properties.primitiveParsers.GlobalKeywords

object QuotesPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty {
        val trimmed = value.trim()
        val lower = trimmed.lowercase()

        // Handle global keywords
        if (GlobalKeywords.isGlobalKeyword(lower)) {
            return QuotesProperty(QuotesProperty.Quotes.Keyword(lower))
        }

        // Handle var(), env(), calc() expressions
        if (ExpressionDetector.containsExpression(lower)) {
            return QuotesProperty(QuotesProperty.Quotes.Raw(trimmed))
        }

        return when (lower) {
            "none" -> QuotesProperty(QuotesProperty.Quotes.None())
            "auto" -> QuotesProperty(QuotesProperty.Quotes.Auto())
            else -> {
                // Parse quoted strings handling escaped characters
                val strings = parseQuotedStrings(trimmed)
                if (strings.size >= 2 && strings.size % 2 == 0) {
                    val pairs = strings.chunked(2).map { pair ->
                        QuotesProperty.QuotePair(pair[0], pair[1])
                    }
                    QuotesProperty(QuotesProperty.Quotes.QuotePairs(pairs))
                } else {
                    QuotesProperty(QuotesProperty.Quotes.Raw(trimmed))
                }
            }
        }
    }

    /** The `<string>`s of the value, decoded (css-syntax-3 §4.3.5); empty when anything else stands between them. */
    private fun parseQuotedStrings(input: String): List<String> {
        val tokens = STRING_TOKEN.findAll(input).toList()
        if (STRING_TOKEN.replace(input, "").isNotBlank()) return emptyList()
        val strings = tokens.mapNotNull { CssStringParser.parse(it.value) }
        return if (strings.size == tokens.size) strings else emptyList()
    }

    /** One string token with its quotes; an escaped quote does not end it. */
    private val STRING_TOKEN = Regex(""""(?:[^"\\]|\\[\s\S])*"|'(?:[^'\\]|\\[\s\S])*'""")
}
