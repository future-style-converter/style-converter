package com.styleconverter.runtime.page

// Wave 60, round 5: the columns of tables. Every document is one of Check4Rows;
// each test was seen failing without its rule.

import com.styleconverter.runtime.table.CollapsedBorderConflict
import com.styleconverter.runtime.table.TableFixedColumns
import com.styleconverter.runtime.table.TableSpanGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TablesOnPagesTest {

    private fun row(doc: String) = PageExcerpts.root(doc)
    private fun first(doc: String) = row(doc).children!!.first()

    /** A counter on a row is no paint: the cells still share their columns (CSS 2.1 §17.5.2). */
    @Test fun aRowWithACounterKeepsItsColumns() {
        assertEquals(2, TableSpanGrid.of(first(Check4Rows.cellsWithCounters))!!.cols)
    }

    /** CSS 2.1 §17.5.2.1: the first row gives a fixed table its columns. */
    @Test fun aFixedTableHasTheColumnsOfItsFirstRow() {
        val grid = TableSpanGrid.of(CollapsedBorderConflict.resolve(first(Check4Rows.fixedTable)))
        assertNotNull(grid)
        assertTrue(grid!!.fixedLayout)
        val widths = TableFixedColumns.widths(grid, 342.0, 0.0)
        assertEquals(342.0, widths.sum(), 0.01)
        assertEquals(69.0, widths[0], 1.1)
        assertEquals(widths[1], widths[2], 0.01)
    }
}
