package app.parsing.css.properties.shorthands

import app.irmodels.properties.layout.grid.GridTemplateAreasProperty
import app.parsing.css.properties.longhands.layout.grid.GridTemplateAreasPropertyParser
import kotlin.test.Test
import kotlin.test.assertEquals

/** `grid-template` with area rows (css-grid-2 §7.4); values from ordinary page layouts. */
class Wave60GridTemplateTest {
    private fun expand(value: String) = ShorthandRegistry.expand("grid-template", value)

    @Test fun `area strings and their row sizes are taken apart`() {
        assertEquals(mapOf(
            "grid-template-rows" to "24px 60px",
            "grid-template-areas" to "\"h h\" \"n m\"",
            "grid-template-columns" to "45px 1fr",
        ), expand("'h h' 24px 'n m' 60px / 45px 1fr"))
    }

    @Test fun `a row without a size is auto and names stay with the rows`() {
        assertEquals(mapOf(
            "grid-template-rows" to "auto [mid] minmax(20px, 1fr) [end]",
            "grid-template-areas" to "\"a b\" \"c d\"",
        ), expand("""  "a b" [mid] "c d" minmax(20px, 1fr) [end] """.trim()))
    }

    @Test fun `rows and columns and none keep their meaning, in grid too`() {
        assertEquals(mapOf("grid-template-rows" to "10px 20px", "grid-template-columns" to "1fr 2fr"), expand("10px 20px / 1fr 2fr"))
        assertEquals(setOf("none"), expand("none").values.toSet())
        assertEquals(mapOf("grid-template-rows" to "auto", "grid-template-areas" to "\"a b\"", "grid-template-columns" to "1fr 1fr"),
            ShorthandRegistry.expand("grid", "'a b' / 1fr 1fr"))
    }

    @Test fun `single quotes open a string as double ones do`() {
        val areas = (GridTemplateAreasPropertyParser.parse("'h h' 'n m'") as GridTemplateAreasProperty).value
        assertEquals(GridTemplateAreasProperty.GridTemplateAreas.Areas(listOf(listOf("h", "h"), listOf("n", "m"))), areas)
    }
}
