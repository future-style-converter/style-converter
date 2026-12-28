package app.parsing.css.properties.longhands.typography

import app.irmodels.IRColor
import app.irmodels.IRProperty
import app.irmodels.properties.typography.TextEmphasisProperty
import app.irmodels.properties.typography.TextEmphasisStyle
import app.irmodels.properties.typography.TextEmphasisStyleProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.ColorParser

/**
 * `text-emphasis`: a style and a colour in either order (css-text-decor-3 §3.3). One token is the colour; everything
 * else together is the style, read by the longhand's own parser — a string (`"\2605" red`) or a filling with a shape
 * (`open dot`) used to be lost here, and the marks with it.
 */
object TextEmphasisPropertyParser : PropertyParser {
    /** A string, a function with its arguments, or a word. */
    private val TOKEN = Regex(""""(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'|[^\s("']+(?:\((?:[^()]|\([^()]*\))*\))?""")

    override fun parse(value: String): IRProperty? {
        val tokens = TOKEN.findAll(value.trim()).map { it.value }.toList()
        if (tokens.isEmpty()) return null
        var color: IRColor? = null
        val style = mutableListOf<String>()
        for (token in tokens) {
            val asColor = if (color == null && token[0] != '"' && token[0] != '\'') ColorParser.parse(token) else null
            if (asColor != null && TextEmphasisStylePropertyParser.parse(token) == null) color = asColor else style += token
        }
        // What is left out is its initial value; the colour is always written, because a property of one field reaches
        // the wire without the field's name and no runtime would find the style.
        color = color ?: ColorParser.parse("currentcolor")
        if (style.isEmpty()) return TextEmphasisProperty(TextEmphasisStyle.None, color)
        val said = TextEmphasisStylePropertyParser.parse(style.joinToString(" ")) as? TextEmphasisStyleProperty
        return TextEmphasisProperty(said?.style ?: TextEmphasisStyle.None, color)
    }
}
