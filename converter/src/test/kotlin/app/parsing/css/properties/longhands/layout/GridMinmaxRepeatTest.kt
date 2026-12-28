package app.parsing.css.properties.longhands.layout

import app.irmodels.properties.layout.grid.GridTemplate
import app.irmodels.properties.layout.grid.GridTemplateColumnsProperty
import app.irmodels.properties.layout.grid.GridTemplateRowsProperty
import app.parsing.css.properties.longhands.layout.grid.GridTemplateColumnsPropertyParser
import app.parsing.css.properties.longhands.layout.grid.GridTemplateRowsPropertyParser
import kotlin.test.Test
import kotlin.test.assertTrue

/** Wave 60: `minmax(` ends in `max(`, and was handed on unparsed for it; the phones then drew one column. */
class GridMinmaxRepeatTest {
    private fun columns(v: String) = (GridTemplateColumnsPropertyParser.parse(v) as GridTemplateColumnsProperty).value
    private fun rows(v: String) = (GridTemplateRowsPropertyParser.parse(v) as GridTemplateRowsProperty).value

    @Test
    fun minmaxInsideRepeatIsATrackList() {
        // The card grids of two of wave 60's ordinary pages.
        for (v in listOf("repeat(2, minmax(0, 1fr))", "minmax(10px, 1fr) 2fr")) {
            assertTrue(columns(v) is GridTemplate.TrackList, v)
            assertTrue(rows(v) is GridTemplate.TrackList, v)
        }
    }

    @Test
    fun mathFunctionsStayExpressions() {
        for (v in listOf("max(10px, 2em) 1fr", "minmax(min(10px, 1em), 1fr)", "clamp(1px, 2vw, 3px)", "repeat(auto-fit, minmax(0, 1fr))")) {
            assertTrue(columns(v) is GridTemplate.Expression, v)
        }
    }
}
