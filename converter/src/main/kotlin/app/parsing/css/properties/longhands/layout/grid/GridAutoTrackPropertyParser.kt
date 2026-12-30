package app.parsing.css.properties.longhands.layout.grid

import app.irmodels.IRProperty
import app.irmodels.properties.layout.grid.GridAutoTrackProperty
import app.irmodels.properties.layout.grid.GridTrackSize
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath
import app.parsing.css.properties.primitiveParsers.splitAtCommas

object GridAutoTrackPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trackSize = parseTrackSize(value.trim()) ?: return null
        return GridAutoTrackProperty(trackSize)
    }

    private fun parseTrackSize(s: String): GridTrackSize? {
        val trimmed = s.lowercaseKeepingMath()

        return when {
            trimmed == "auto" -> GridTrackSize.Auto
            trimmed.startsWith("minmax(") && trimmed.endsWith(")") -> {
                val inner = trimmed.removePrefix("minmax(").removeSuffix(")").trim()
                val parts = inner.splitAtCommas()
                if (parts.size != 2) return null
                val min = parseTrackSize(parts[0]) ?: return null
                val max = parseTrackSize(parts[1]) ?: return null
                GridTrackSize.MinMax(min, max)
            }
            trimmed.startsWith("fit-content(") && trimmed.endsWith(")") -> {
                val inner = trimmed.removePrefix("fit-content(").removeSuffix(")").trim()
                val length = LengthParser.parse(inner, percentInMath = true) ?: return null
                GridTrackSize.FitContent(length)
            }
            else -> {
                val length = LengthParser.parse(s, percentInMath = true) ?: return null
                GridTrackSize.Length(length)
            }
        }
    }
}
