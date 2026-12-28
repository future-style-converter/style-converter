package com.styleconverter.runtime.page

// Wave 60, round 3 (lane android), unit 2: heights of rows, widths of columns, flex in a column, negative side margins.
// Every document is CheckerRows' or the test's own words; each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.flexbox.FlexFlowContainer
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.table.TableSpanGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageRowsAndColumnsTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun tagged(doc: String, tag: String) = all(PageExcerpts.root(doc)).filter { it._tag == tag }

    /** CSS 2.1 §17.5.3: the 60px of a table with two rows become least heights of the cells. */
    @Test fun rowHeightsReachTheCells() {
        val cells = tagged(CheckerRows.rowHeights, "td")
        assertEquals(listOf(30.0, 30.0), cells.map { TableSpanGrid.leastHeight(it) })
    }

    /** css-tables/collapsed-border-vertical-rtl-overflow: in a table whose lines run down, `height` is not that of the rows. */
    @Test fun aTableOnItsSideKeepsItsHeight() {
        val turned = CheckerRows.rowHeights.replaceFirst("\"properties\":[", "\"properties\":[{\"type\":\"WritingMode\",\"data\":\"VERTICAL_RL\"},")
        assertEquals(60.0, PageExcerpts.px(tagged(turned, "table").single(), "Height")!!, 0.0)
    }

    /** The table whose lines run down has no such rows, so the height stays with the content of its cells. */
    @Test fun theContentOfATurnedCellKeepsItsHeight() {
        val cell = tagged(CheckerRows.rowHeights, "td").first()
        assertEquals(30.0, PageExcerpts.px(TableSpanGrid.contentLayer(cell, tracksKnowHeights = false), "Height")!!, 0.0)
        assertNull(PageExcerpts.px(TableSpanGrid.contentLayer(cell), "Height"))
    }

    /** CSS 2.1 §17.5.2.2: `<col>` gives its cells their width. */
    @Test fun colWidthsReachTheCells() {
        val first = tagged(CheckerRows.colWidths, "tr").first().children!!
        assertTrue(first.any { PageExcerpts.px(it, "Width") != null })
    }

    /** css-flexbox-1 §9.7: `flex: 1` in a column takes the rest of a height in px. */
    @Test fun columnWithAHeightIsSolved() {
        val column = PageExcerpts.root(CheckerRows.middleGrows)
        val box = FlexFlowContainer.box(column, 0f, 0f)
        assertNotNull(box)
        assertEquals(false, box!!.row)
        assertEquals(1, column.children!!.count { FlexFlowItem.of(it, false, FlexFlowItem.Align.STRETCH).grow > 0f })
    }

    /** `calc(50% - 5px)`: two of them and their gap are one line. */
    @Test fun shareLessAFewPixels() {
        val item = PageExcerpts.root(CheckerRows.halves).children!!.first()
        assertEquals(165f, FlexFlowItem.of(item, true, FlexFlowItem.Align.STRETCH).basis!!.used(340f)!!, 5f)
    }
}
