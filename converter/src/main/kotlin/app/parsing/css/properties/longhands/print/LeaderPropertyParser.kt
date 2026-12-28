package app.parsing.css.properties.longhands.print

import app.parsing.css.properties.primitiveParsers.CssStringParser
import app.irmodels.IRProperty
import app.irmodels.properties.print.LeaderProperty
import app.irmodels.properties.print.LeaderValue
import app.parsing.css.properties.longhands.PropertyParser

object LeaderPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim()

        return when (trimmed.lowercase()) {
            "dotted" -> LeaderProperty(LeaderValue.Dotted)
            "solid" -> LeaderProperty(LeaderValue.Solid)
            "space" -> LeaderProperty(LeaderValue.Space)
            else -> {
                // Handle quoted string
                LeaderProperty(LeaderValue.String(CssStringParser.valueOf(trimmed)))
            }
        }
    }
}
