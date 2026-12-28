package app.parsing.css.properties.longhands.layout.grid

import app.parsing.css.properties.primitiveParsers.CssStringParser
import app.irmodels.IRProperty
import app.irmodels.properties.layout.grid.GridTemplateAreasProperty
import app.parsing.css.properties.longhands.PropertyParser

object GridTemplateAreasPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        val trimmed = value.trim().lowercase()
        if (trimmed == "none") {
            return GridTemplateAreasProperty(GridTemplateAreasProperty.GridTemplateAreas.None())
        }
        // Either quote opens a CSS string (css-syntax-3 §4.3.5); a style attribute can only hold single ones.
        val stringRegex = """"[^"]+"|'[^']+'""".toRegex()
        val rows = stringRegex.findAll(value).mapNotNull { CssStringParser.parse(it.value) }
            .map { it.trim().split(Regex("\\s+")) }.toList()
        if (rows.isEmpty()) {
            return null
        }
        return GridTemplateAreasProperty(GridTemplateAreasProperty.GridTemplateAreas.Areas(rows))
    }
}
