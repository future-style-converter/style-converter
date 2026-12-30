package app.parsing.css.properties.longhands.columns

import app.irmodels.IRLength
import app.irmodels.IRProperty
import app.parsing.css.properties.longhands.PropertyParser
import app.parsing.css.properties.primitiveParsers.LengthParser

/**
 * The eight css-gaps-1 per-end rule inset longhands (`column-` / `row-rule-inset-{junction,cap}-{start,end}`).
 * A `<length-percentage>` like the shorthand; `overlap-join` returns null and stays visibly unmapped.
 */
class RuleInsetEndPropertyParser(private val make: (IRLength) -> IRProperty) : PropertyParser {
    override fun parse(value: String): IRProperty? = LengthParser.parse(value.trim(), percentInMath = true)?.let(make)
}
