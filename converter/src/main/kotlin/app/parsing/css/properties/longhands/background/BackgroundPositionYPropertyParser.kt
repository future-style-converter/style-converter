package app.parsing.css.properties.longhands.background

import app.irmodels.IRPercentage
import app.irmodels.IRProperty
import app.irmodels.properties.background.BackgroundPositionYProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath
import app.parsing.css.properties.primitiveParsers.splitAtBlanks
import app.parsing.css.properties.primitiveParsers.ExpressionDetector

object BackgroundPositionYPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        // `left 10px` is a plain length; only an offset from the far edge stays an edge offset.
        val trimmed = BackgroundPositionSyntax.normalized(BackgroundPositionSyntax.withoutCalc(value.trim(), "bottom"))
        val lowered = trimmed.lowercaseKeepingMath()

        // Handle calc(), var() as raw
        if (ExpressionDetector.containsExpression(lowered)) {
            return BackgroundPositionYProperty(BackgroundPositionYProperty.PositionY.Raw(trimmed))
        }

        // Handle edge-offset syntax (e.g., "bottom 10px", "top 20%")
        if (trimmed.contains(" ")) {
            val parts = lowered.splitAtBlanks()
            if (parts.size == 2) {
                val edge = when (parts[0]) {
                    "top" -> BackgroundPositionYProperty.VerticalKeyword.TOP
                    "bottom" -> BackgroundPositionYProperty.VerticalKeyword.BOTTOM
                    "center" -> BackgroundPositionYProperty.VerticalKeyword.CENTER
                    else -> null
                }
                if (edge != null) {
                    val offsetStr = parts[1]
                    if (offsetStr.endsWith("%")) {
                        val pct = offsetStr.dropLast(1).toDoubleOrNull()
                        if (pct != null) {
                            return BackgroundPositionYProperty(
                                BackgroundPositionYProperty.PositionY.EdgeOffsetPercent(edge, IRPercentage(pct))
                            )
                        }
                    } else {
                        val length = LengthParser.parse(offsetStr, percentInMath = true)
                        if (length != null) {
                            return BackgroundPositionYProperty(
                                BackgroundPositionYProperty.PositionY.EdgeOffset(edge, length)
                            )
                        }
                    }
                }
            }
            return BackgroundPositionYProperty(BackgroundPositionYProperty.PositionY.Raw(trimmed))
        }

        val position = when (lowered) {
            "top" -> BackgroundPositionYProperty.PositionY.Keyword(
                BackgroundPositionYProperty.VerticalKeyword.TOP
            )
            "center" -> BackgroundPositionYProperty.PositionY.Keyword(
                BackgroundPositionYProperty.VerticalKeyword.CENTER
            )
            "bottom" -> BackgroundPositionYProperty.PositionY.Keyword(
                BackgroundPositionYProperty.VerticalKeyword.BOTTOM
            )
            else -> {
                if (lowered.endsWith("%")) {
                    val percentValue = lowered.dropLast(1).toDoubleOrNull() ?: return null
                    BackgroundPositionYProperty.PositionY.PercentageValue(IRPercentage(percentValue))
                } else {
                    val length = LengthParser.parse(lowered, percentInMath = true) ?: return null
                    BackgroundPositionYProperty.PositionY.LengthValue(length)
                }
            }
        }
        return BackgroundPositionYProperty(position)
    }
}
