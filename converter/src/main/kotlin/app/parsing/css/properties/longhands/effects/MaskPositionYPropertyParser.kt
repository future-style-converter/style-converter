package app.parsing.css.properties.longhands.effects

import app.irmodels.IRPercentage
import app.irmodels.IRProperty
import app.irmodels.properties.effects.MaskPositionValue
import app.irmodels.properties.effects.MaskPositionYProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath

object MaskPositionYPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim().lowercaseKeepingMath()
        val posValue = when (trimmed) {
            "center" -> MaskPositionValue.Center
            "top" -> MaskPositionValue.Top
            "bottom" -> MaskPositionValue.Bottom
            else -> {
                if (trimmed.endsWith("%")) {
                    val percent = trimmed.removeSuffix("%").toDoubleOrNull() ?: return null
                    MaskPositionValue.Percentage(IRPercentage(percent))
                } else {
                    val length = LengthParser.parse(trimmed, percentInMath = true) ?: return null
                    MaskPositionValue.Length(length)
                }
            }
        }
        return MaskPositionYProperty(posValue)
    }
}
