package app.parsing.css.properties.longhands.borders

import app.irmodels.IRProperty
import app.irmodels.properties.borders.CornerShapeValue
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.NumericCalcEvaluator

/**
 * The eight css-borders-4 `corner-*-shape` longhands share one grammar, so one parser:
 * `round | scoop | bevel | notch | square | squircle | superellipse(<number [-∞,∞]> | infinity | -infinity)`.
 * [build] wraps the value into the longhand's own property.
 */
class CornerShapeLonghandParser(private val build: (CornerShapeValue) -> IRProperty) : PropertyParser {
    override fun parse(value: String): IRProperty? = parseShape(value)?.let(build)

    companion object {
        private const val FUNCTION = "superellipse("

        /** One `<corner-shape-value>`; null when it is not one (`angle`, an early draft's name, included). */
        fun parseShape(value: String): CornerShapeValue? {
            val v = value.trim().lowercase()
            CornerShapeValue.KEYWORDS[v.uppercase()]?.let { return CornerShapeValue(it) }
            if (!v.startsWith(FUNCTION) || !v.endsWith(")")) return null
            val parameter = when (val argument = v.substring(FUNCTION.length, v.length - 1).trim()) {
                "infinity" -> Double.POSITIVE_INFINITY
                "-infinity" -> Double.NEGATIVE_INFINITY
                // A bare number, or calc() over numbers.
                else -> argument.takeIf { it.matches(NUMBER) }?.toDoubleOrNull() ?: NumericCalcEvaluator.evaluate(argument)
            } ?: return null
            // `+ 0.0` turns -0 into 0, so both are `bevel`.
            return if (parameter.isNaN()) null else CornerShapeValue(parameter + 0.0)
        }

        /** CSS <number> (css-syntax-3); Kotlin's own reader would also take `1d`, `NaN` and `0x1p3`. */
        private val NUMBER = Regex("""[+-]?(\d+|\d*\.\d+)(e[+-]?\d+)?""")
    }
}
