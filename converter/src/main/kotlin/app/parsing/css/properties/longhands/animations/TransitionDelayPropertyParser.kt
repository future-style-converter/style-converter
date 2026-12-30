package app.parsing.css.properties.longhands.animations

import app.irmodels.IRProperty
import app.irmodels.properties.animations.TransitionDelayProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.ExpressionDetector
import app.parsing.css.properties.primitiveParsers.TimeParser

object TransitionDelayPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim()
        // One `calc()` among the times: the whole list stays as written, or the others would move up into its place.
        if (ExpressionDetector.containsExpression(trimmed)) return null
        val delays = trimmed.split(Regex("\\s*,\\s*")).mapNotNull { part ->
            TimeParser.parse(part)
        }
        if (delays.isEmpty()) return null
        return TransitionDelayProperty(delays)
    }
}
