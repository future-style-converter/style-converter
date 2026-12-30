package app.parsing.css.properties.longhands.columns

import app.irmodels.IRLength
import app.irmodels.IRProperty
import app.irmodels.properties.columns.ColumnHeightProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.lowercaseKeepingMath

/**
 * `column-height` — css-multicol-2: `auto | <length [0,∞]>`.
 *
 * Percentages and negative lengths are invalid (Chrome 155 rejects both), and an invalid
 * declaration must not reach the wire as if it had been valid.
 */
object ColumnHeightPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        // CSS keywords and units are ASCII case-insensitive.
        val trimmed = value.trim().lowercaseKeepingMath()
        if (trimmed == "auto") return ColumnHeightProperty(ColumnHeightProperty.ColumnHeight.Auto())
        // null for anything that is not a plain length: the caller keeps the author's text.
        val length = LengthParser.parse(trimmed) ?: return null
        // `%` and `fr` are read by the shared length parser but are no <length>.
        if (length.unit == IRLength.LengthUnit.PERCENT || length.unit == IRLength.LengthUnit.FR) return null
        // [0,∞]: zero is allowed, below it is not. A leading minus covers the relative units,
        // whose px value is unknown here.
        if (length.expression == null && trimmed.startsWith("-") && (length.pixels ?: -1.0) != 0.0) return null
        return ColumnHeightProperty(ColumnHeightProperty.ColumnHeight.LengthValue(length))
    }
}
