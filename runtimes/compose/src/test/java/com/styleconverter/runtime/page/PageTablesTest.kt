package com.styleconverter.runtime.page

// Wave 60 (lane android), U5: tables.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.table.TableContentsFixup
import com.styleconverter.runtime.table.TableSpanGrid
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTablesTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** `* { box-sizing: border-box }` on rows and cells refused the shared columns; the page is right-to-left. */
    @Test fun boxSizingOnRowsKeepsTheGrid() {
        val grid = TableSpanGrid.of(PageExcerpts.root(PageExcerpts.hours))
        assertNotNull(grid)
        assertEquals(2, grid!!.cols)
        assertTrue(grid.cells.size >= 10)
    }

    /** `display: table` around blocks (club-homepage-2008): one cell holds them all (CSS 2.1 §17.2.1). */
    @Test fun blocksInATableBoxGetACell() {
        fun table(vararg more: IRProperty) = IRComponent(id = "t", name = "t", _tag = "div",
            properties = listOf(p("Display", "\"TABLE\"")) + more,
            children = listOf(IRComponent(id = "a", name = "a", _tag = "div", _text = "a"), IRComponent(id = "b", name = "b", _tag = "div", _text = "b")))
        val cell = TableContentsFixup.resolve(table()).children!!.single().children!!.single()
        assertEquals(listOf("a", "b"), cell.children!!.map { it._text })
        // position-absolute-center-006: two insets would stretch the anonymous grid.
        assertEquals(2, TableContentsFixup.resolve(table(p("Position", "\"ABSOLUTE\""))).children!!.size)
    }
}
