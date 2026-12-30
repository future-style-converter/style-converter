package app.parsing.css.properties.longhands.columns

import app.irmodels.IRLength
import app.irmodels.IRPercentage
import app.irmodels.IRProperty
import app.irmodels.properties.columns.ColumnGapProperty
import app.irmodels.properties.spacing.GapProperty.LengthPercentageOrNormal
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.MathFunctionType
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath

object ColumnGapPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim()
        val lowered = trimmed.lowercaseKeepingMath()

        val gap = when {
            lowered == "normal" -> LengthPercentageOrNormal.Normal()
            // `calc(2)` is no length: the browser drops the declaration.
            lowered.contains("(") -> if (MathFunctionType.fitsLength(lowered)) LengthPercentageOrNormal.Raw(trimmed) else return null
            else -> {
                val length = LengthParser.parsePlain(lowered) ?: return null
                if (length.unit == IRLength.LengthUnit.PERCENT) {
                    LengthPercentageOrNormal.Percentage(IRPercentage(length.value))
                } else {
                    LengthPercentageOrNormal.Length(length)
                }
            }
        }

        return ColumnGapProperty(gap)
    }
}
