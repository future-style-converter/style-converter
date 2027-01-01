package com.styleconverter.runtime.page

// Wave 60, round 3 (lane android), unit 2: heights of rows, widths of columns, flex in a column, negative side margins.
// Every document is CheckerRows' or the test's own words; each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.flexbox.FlexFlowContainer
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.table.TableCellContent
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
        assertEquals(30.0, PageExcerpts.px(TableCellContent.contentLayer(cell, tracksKnowHeights = false), "Height")!!, 0.0)
        assertNull(PageExcerpts.px(TableCellContent.contentLayer(cell), "Height"))
    }

    /** CSS 2.1 §17.5.2.2: `<col>` gives its cells their width. */
    @Test fun colWidthsReachTheCells() {
        val first = tagged(CheckerRows.colWidths, "tr").first().children!!
        assertTrue(first.any { PageExcerpts.px(it, "Width") != null })
    }

    /** The width of a column is an outer one, so the cell becomes a border box, and its height has to grow by its edges. */
    @Test fun aFixedWidthLeavesTheHeightOfTheCell() {
        fun px(type: String, n: Int) = """{"type":"$type","data":{"px":$n}}"""
        fun solid(side: String) = """{"type":"Border${side}Style","data":"SOLID"},${px("Border${side}Width", 6)}"""
        fun box(id: String, tag: String, up: String?, p: String) = """{"id":"$id","name":"$id","meta":{"sourceTag":"$tag"},"properties":[$p]${up?.let { ",\"slot\":{\"parent\":\"$it\"}" }.orEmpty()}}"""
        val cell = "${px("Height", 30)},${px("PaddingTop", 2)},${solid("Top")},${solid("Bottom")}"
        fun heights(model: String): List<Double?> {
            val doc = """{"irVersion":2,"minReaderVersion":2,"components":[""" + listOf(
                box("t", "table", null, """{"type":"TableLayout","data":"FIXED"},{"type":"BorderCollapse","data":"$model"},${px("Width", 240)}"""),
                box("r", "tr", "t", ""), box("a", "td", "r", cell), box("s", "tr", "t", ""), box("b", "td", "s", cell)).joinToString() + "]}"
            return tagged(doc, "td").map { PageExcerpts.px(it, "Height") }
        }
        assertEquals(listOf(44.0, 44.0), heights("SEPARATE"))
        assertEquals("the line between two rows is the upper one's", listOf(44.0, 38.0), heights("COLLAPSE"))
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
