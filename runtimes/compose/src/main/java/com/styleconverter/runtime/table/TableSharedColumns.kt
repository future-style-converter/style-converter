package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * Which tables without a span need one column plan for all their rows (wave 59,
 * lane L8, U8). CSS 2.1 §17.5.2.2: a column of a table of automatic width is as wide
 * as its widest cell in any row. The nested Row/Column path measures every row
 * alone, so the second cells of two rows began at different places.
 *
 * TableSpanGrid has the plan already, for tables with a span. It is asked for here
 * only when rows can disagree: two rows or more, a table without a width, and
 * columns in which a cell leaves its width to its content. Rows of declared widths
 * and tables with a width keep the path that draws them right today, and so does a
 * collapsing table: its shared borders are drawn there (CollapsedTableGeometry), so
 * its rows still disagree unless CollapsedBorderConflict resolved it.
 */
internal object TableSharedColumns {

    /** The cheap test before the slot table is built. */
    fun mayNeed(table: IRComponent): Boolean =
        (table.children?.size ?: 0) > 0 && table.properties.none { it.type in WIDTHS } &&
            ValueExtractors.extractKeyword(table.properties.lastOrNull { it.type == "BorderCollapse" }?.data)
                ?.uppercase() != "COLLAPSE"

    /** Can the rows of [grid] disagree about a column? */
    fun needs(table: IRComponent, grid: TableSpanGrid.Grid): Boolean =
        mayNeed(table) && grid.rows > 1 && grid.cols > 1 &&
            // `table-layout: fixed` needs a width to count (§17.5.2.1), so it is automatic here too.
            grid.cells.any { cell -> !cell.fixedWidth } &&
            // A percentage has no base in a table that takes its width from its cells.
            grid.cells.none { cell -> !cell.fixedWidth && cell.component.properties.any { it.type in WIDTHS } }

    private val WIDTHS = setOf("Width", "InlineSize")
}
