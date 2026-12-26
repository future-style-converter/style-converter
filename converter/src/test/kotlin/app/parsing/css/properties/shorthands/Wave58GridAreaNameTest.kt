package app.parsing.css.properties.shorthands

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Wave 58 L19: omitted grid lines copy a custom name. */
class Wave58GridAreaNameTest {
    @Test
    fun oneGridAreaNameSetsAllFourLines() {
        // WPT css-anchor-position anchor-center-002
        val out = GridAreaExpander.expand("target")
        for (p in listOf("grid-row-start", "grid-row-end", "grid-column-start", "grid-column-end")) {
            assertEquals("target", out[p], p)
        }
        assertEquals("a", GridRowExpander.expand("a")["grid-row-end"])
        assertEquals("a", GridColumnExpander.expand("a")["grid-column-end"])
    }

    @Test
    fun numbersAndSpansLeaveTheOmittedLineAuto() {
        assertNull(GridRowExpander.expand("2")["grid-row-end"])
        assertNull(GridColumnExpander.expand("span 2")["grid-column-end"])
        assertEquals(setOf("grid-row-start", "grid-column-start"), GridAreaExpander.expand("1 / 2").keys)
    }
}
