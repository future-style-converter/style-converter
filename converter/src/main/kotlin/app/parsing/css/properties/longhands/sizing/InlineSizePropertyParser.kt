package app.parsing.css.properties.longhands.sizing

import app.irmodels.*
import app.irmodels.properties.sizing.InlineSizeProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.MathFunctionType
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath
import app.parsing.css.properties.primitiveParsers.ExpressionDetector
import app.parsing.css.properties.primitiveParsers.GlobalKeywords

object InlineSizePropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim()
        val lower = trimmed.lowercaseKeepingMath()

        // Handle global keywords
        if (GlobalKeywords.isGlobalKeyword(lower)) {
            return InlineSizeProperty(SizeValue.Keyword(lower))
        }

        // Handle var(), env(), calc() expressions
        if (ExpressionDetector.containsExpression(lower)) {
            if (!MathFunctionType.fitsLength(trimmed)) return null
            return InlineSizeProperty(SizeValue.Expression(trimmed))
        }

        val sizeValue = when {
            lower == "auto" -> SizeValue.Auto
            lower == "min-content" -> SizeValue.MinContent
            lower == "max-content" -> SizeValue.MaxContent
            lower == "fit-content" -> SizeValue.FitContent(null)
            lower.startsWith("fit-content(") && lower.endsWith(")") -> {
                val sizeStr = lower.substring(12, lower.length - 1)
                val size = LengthParser.parse(sizeStr, percentInMath = true)
                SizeValue.FitContent(size)
            }
            else -> {
                val length = LengthParser.parse(lower, percentInMath = true)
                if (length == null) {
                    return InlineSizeProperty(SizeValue.Expression(trimmed))
                }
                if (length.unit == IRLength.LengthUnit.PERCENT) {
                    SizeValue.PercentageValue(IRPercentage(length.value))
                } else {
                    SizeValue.LengthValue(length)
                }
            }
        }
        return InlineSizeProperty(sizeValue)
    }
}
