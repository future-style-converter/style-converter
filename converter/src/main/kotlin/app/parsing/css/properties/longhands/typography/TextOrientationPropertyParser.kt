package app.parsing.css.properties.longhands.typography

import app.irmodels.IRProperty
import app.irmodels.properties.typography.TextOrientationProperty
import app.parsing.css.properties.longhands.PropertyParser

object TextOrientationPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim().lowercase()
        val orientation = when (trimmed) {
            // css-cascade-4 §7.1: `initial` IS the initial value, mixed
            // (css-writing-modes-4 §5.1) — see WritingModePropertyParser.
            "mixed", "initial" -> TextOrientationProperty.TextOrientation.MIXED
            "upright" -> TextOrientationProperty.TextOrientation.UPRIGHT
            "sideways" -> TextOrientationProperty.TextOrientation.SIDEWAYS
            else -> return null
        }
        return TextOrientationProperty(orientation)
    }
}
