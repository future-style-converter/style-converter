package app.parsing.css.properties.longhands.sizing

import app.irmodels.*
import app.irmodels.properties.spacing.MinHeightProperty
import app.irmodels.properties.spacing.MinWidthProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.CalcSizeParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath

object MinHeightPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim().lowercaseKeepingMath()
        val minValue = when {
            // css-values-5 §11 calc-size() (wave 42 lane W3) — see the
            // decision record on WidthPropertyParser's identical branch; the
            // column-axis twin of MinWidthPropertyParser's branch
            // (calc-size-flex-004..006 exercise it on min-height).
            trimmed.startsWith("calc-size(") -> when (val r = CalcSizeParser.parse(trimmed)) {
                is CalcSizeParser.Result.Resolved ->
                    MinWidthProperty.MinMaxValue.LengthValue(IRLength.fromPx(r.px))
                is CalcSizeParser.Result.Dynamic ->
                    MinWidthProperty.MinMaxValue.CalcSize(r.basis, r.factor, r.offsetPx, r.original)
                null -> return null
            }
            trimmed == "auto" -> MinWidthProperty.MinMaxValue.Auto()
            trimmed == "min-content" -> MinWidthProperty.MinMaxValue.MinContent()
            trimmed == "max-content" -> MinWidthProperty.MinMaxValue.MaxContent()
            // css-sizing-3 §5.1 bare `fit-content` keyword (22 corpus
            // occurrences on min-height) — see WidthPropertyParser's branch.
            trimmed == "fit-content" -> MinWidthProperty.MinMaxValue.FitContent(null)
            trimmed.startsWith("fit-content(") && trimmed.endsWith(")") -> {
                val sizeStr = trimmed.substring(12, trimmed.length - 1)
                val size = LengthParser.parse(sizeStr, percentInMath = true)
                MinWidthProperty.MinMaxValue.FitContent(size)
            }
            else -> {
                val length = LengthParser.parse(trimmed, percentInMath = true) ?: return null
                if (length.unit == IRLength.LengthUnit.PERCENT) {
                    MinWidthProperty.MinMaxValue.PercentageValue(IRPercentage(length.value))
                } else {
                    MinWidthProperty.MinMaxValue.LengthValue(length)
                }
            }
        }
        return MinHeightProperty(minValue)
    }
}
