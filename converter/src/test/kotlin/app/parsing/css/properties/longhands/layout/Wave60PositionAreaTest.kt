package app.parsing.css.properties.longhands.layout

import app.irmodels.properties.layout.advanced.PositionAreaProperty
import app.irmodels.properties.layout.advanced.PositionAreaValue
import app.parsing.css.properties.longhands.layout.advanced.PositionAreaPropertyParser
import kotlin.test.Test
import kotlin.test.assertEquals

/** css-anchor-position-1 §3.1.1: one word names one side of one axis, two words may stand either way round. */
class Wave60PositionAreaTest {
    private fun area(value: String) = (PositionAreaPropertyParser.parse(value) as PositionAreaProperty).let { it.row to it.column }

    @Test fun `a side takes the whole of the other axis`() {
        assertEquals(PositionAreaValue.SpanAll, area("bottom").second)
        assertEquals(PositionAreaValue.SpanAll, area("left").first)
        assertEquals(area("center").first, area("center").second)
    }

    @Test fun `the column may be named first`() = assertEquals(area("bottom right"), area("right bottom"))
}
