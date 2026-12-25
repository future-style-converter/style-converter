package app.parsing.css.properties.longhands.typography

import app.irmodels.IRProperty
import app.irmodels.properties.typography.WritingModeProperty
import app.parsing.css.properties.longhands.PropertyParser

object WritingModePropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim().lowercase()
        val mode = when (trimmed) {
            // css-cascade-4 §7.1: `initial` IS the initial value, horizontal-tb
            // (css-writing-modes-4 §3.2). Left unparsed, the declaration was
            // ignored and an ancestor's vertical mode was inherited instead.
            // `inherit` and `unset` stay unparsed: they mean the parent's value,
            // which an undeclared inherited property has anyway.
            "horizontal-tb", "initial" -> WritingModeProperty.WritingMode.HORIZONTAL_TB
            "vertical-rl" -> WritingModeProperty.WritingMode.VERTICAL_RL
            "vertical-lr" -> WritingModeProperty.WritingMode.VERTICAL_LR
            "sideways-rl" -> WritingModeProperty.WritingMode.SIDEWAYS_RL
            "sideways-lr" -> WritingModeProperty.WritingMode.SIDEWAYS_LR
            else -> return null
        }
        return WritingModeProperty(mode)
    }
}
