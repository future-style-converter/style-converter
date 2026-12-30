package com.styleconverter.runtime.page

// Wave 60, round 3 (lane android), unit 5: the content runs down the columns.
// Every document is CheckerRows' or the test's own words; each test was seen failing without its rule.

import com.styleconverter.runtime.columns.MulticolLinesDown
import com.styleconverter.runtime.columns.MulticolLinesDown.Box
import com.styleconverter.runtime.columns.MulticolLinesDown.Measured
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageColumnsDownTest {

    /** Five lines of 16px in two columns: three and two (css-multicol-1 §7.1). */
    @Test fun aTextIsCutBetweenItsLines() {
        assertEquals(listOf(Box(isText = true)), MulticolLinesDown.boxes(PageExcerpts.root(CheckerRows.columnText)))
        val plan = MulticolLinesDown.plan(listOf(Box(isText = true)), listOf(Measured(80, 12, 76)), 2)
        assertEquals(listOf(0 until 48, 48 until 80), plan.columns)
        assertEquals(48, plan.height)
    }

    /** Boxes fill the first column and go on in the second; the margin at the cut is dropped (css-break-3 §5.2). */
    @Test fun boxesGoDown() {
        assertEquals(4, MulticolLinesDown.boxes(PageExcerpts.root(CheckerRows.columnCards))!!.size)
        val plan = MulticolLinesDown.plan(List(4) { Box(marginBottom = 6f) }, List(4) { Measured(26, null, null) }, 2)
        assertEquals(listOf(0 until 46, 52 until 98), plan.columns)
    }

    /** css-break-3 §3.3: two lines stay in the first column; where a second pair cannot be had too, Chrome sets one alone. */
    @Test fun threeLinesAreTwoAndOne() =
        assertEquals(listOf(0 until 32, 32 until 48), MulticolLinesDown.plan(listOf(Box(isText = true)), listOf(Measured(48, 12, 44)), 2).columns)

    /** Seven lines of 16.25px: their baselines are 17 apart on Android, the text is 114 high. */
    @Test fun linesOfAFractionAreCounted() {
        assertEquals(7, MulticolLinesDown.lineCount(114f, 102))
        assertEquals(6, MulticolLinesDown.lineCount(98f, 85))
        assertEquals(5, MulticolLinesDown.lineCount(80f, 64))
        assertEquals(2, MulticolLinesDown.lineCount(50f, 25))
        // Two lines in each column of 2lh, not three quarters of a line.
        assertEquals(listOf(0 until 33, 33 until 65, 65 until 98),
            MulticolLinesDown.plan(listOf(Box(isText = true)), listOf(Measured(98, 11, 96)), 3, room = MulticolLinesDown.Room(32.5f, false)).columns)
    }

    /** A height is another rule (`column-fill`), with its own path. */
    @Test fun aHeightKeepsItsPath() {
        val text = PageExcerpts.root(CheckerRows.columnText)
        assertNull(MulticolLinesDown.boxes(text.copy(properties = text.properties + com.styleconverter.runtime.core.ir.IRProperty("Height",
            kotlinx.serialization.json.Json.parseToJsonElement("""{"type":"length","px":80}""")))))
    }
}
