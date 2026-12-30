package app.parsing.css.properties.longhands.sizing

import app.irmodels.*
import app.irmodels.properties.spacing.HeightProperty
import app.irmodels.properties.spacing.WidthProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.CalcSizeParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.MathFunctionType
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath
import app.parsing.css.properties.primitiveParsers.splitAtBlanks

object HeightPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim()
        val lower = trimmed.lowercaseKeepingMath()
        val heightValue = when {
            lower == "auto" -> WidthProperty.WidthValue.Auto()
            lower == "min-content" -> WidthProperty.WidthValue.MinContent()
            lower == "max-content" -> WidthProperty.WidthValue.MaxContent()
            // css-sizing-3 §5.1 bare `fit-content` keyword — see the decision
            // record on WidthPropertyParser's identical branch. `height:
            // fit-content` is the second-commonest intrinsic declaration in
            // the WPT corpus (87 occurrences) and reached the runtimes only as
            // a dropped Generic before this branch existed.
            lower == "fit-content" -> WidthProperty.WidthValue.FitContent(null)
            lower.startsWith("fit-content(") && lower.endsWith(")") -> {
                val sizeStr = lower.substring(12, lower.length - 1)
                val size = LengthParser.parse(sizeStr, percentInMath = true)
                WidthProperty.WidthValue.FitContent(size)
            }
            lower.startsWith("anchor-size(") && lower.endsWith(")") -> {
                parseAnchorSize(trimmed)
            }
            // css-values-5 §11 calc-size() (wave 42 lane W3) — see the
            // decision record on WidthPropertyParser's identical branch.
            // Typed BEFORE isExpression so the affine `size` family reaches
            // the runtimes as a resolvable value; unreducible calls return
            // null → Generic (web verbatim replay preserved).
            lower.startsWith("calc-size(") -> when (val r = CalcSizeParser.parse(trimmed)) {
                is CalcSizeParser.Result.Resolved ->
                    WidthProperty.WidthValue.LengthValue(IRLength.fromPx(r.px))
                is CalcSizeParser.Result.Dynamic ->
                    WidthProperty.WidthValue.CalcSize(r.basis, r.factor, r.offsetPx, r.original)
                null -> return null
            }
            // Handle calc(), clamp(), min(), max(), var(), env() and math function expressions
            // calc(2) is no width: the declaration is invalid, as in the browser.
            LengthParser.isExpression(lower) && !MathFunctionType.fitsLength(trimmed) -> return null
            LengthParser.isExpression(lower) -> WidthProperty.WidthValue.Expression(trimmed)
            else -> {
                val length = LengthParser.parse(lower, percentInMath = true) ?: return null
                if (length.unit == IRLength.LengthUnit.PERCENT) {
                    WidthProperty.WidthValue.PercentageValue(IRPercentage(length.value))
                } else {
                    WidthProperty.WidthValue.LengthValue(length)
                }
            }
        }
        return HeightProperty(heightValue)
    }

    private fun parseAnchorSize(value: String): WidthProperty.WidthValue.AnchorSize {
        val content = value.substringAfter("anchor-size(").substringBefore(")").trim()
        val tokens = content.splitAtBlanks()
        return if (tokens.size >= 2 && tokens[0].startsWith("--")) {
            WidthProperty.WidthValue.AnchorSize(anchorName = tokens[0], dimension = tokens[1])
        } else {
            WidthProperty.WidthValue.AnchorSize(anchorName = null, dimension = tokens.getOrElse(0) { "height" })
        }
    }
}
