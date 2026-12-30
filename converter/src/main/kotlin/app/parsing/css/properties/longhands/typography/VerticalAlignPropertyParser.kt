package app.parsing.css.properties.longhands.typography

import app.irmodels.*
import app.irmodels.properties.typography.VerticalAlignProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath

object VerticalAlignPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim().lowercaseKeepingMath()

        val alignment = when (trimmed) {
            // `vertical-align` does not inherit: `initial` and `unset` are `baseline`.
            "baseline", "initial", "unset" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.BASELINE)
            "sub" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.SUB)
            "super" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.SUPER)
            "text-top" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.TEXT_TOP)
            "text-bottom" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.TEXT_BOTTOM)
            "middle" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.MIDDLE)
            "top" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.TOP)
            "bottom" -> VerticalAlignProperty.VerticalAlignment.Keyword(VerticalAlignProperty.VerticalAlignment.AlignKeyword.BOTTOM)
            else -> {
                val length = LengthParser.parse(trimmed, percentInMath = true) ?: return null
                if (length.unit == IRLength.LengthUnit.PERCENT) {
                    VerticalAlignProperty.VerticalAlignment.PercentageValue(IRPercentage(length.value))
                } else {
                    VerticalAlignProperty.VerticalAlignment.LengthValue(length)
                }
            }
        }

        return VerticalAlignProperty(alignment)
    }
}
