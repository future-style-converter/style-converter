package com.styleconverter.runtime.table

// Wave 60, round 5 — `table-layout: fixed; width: 100%` (CSS 2.1 §17.5.2.1). The first row gives
// the columns their widths, whatever stands in the later ones; columns without a width share
// the rest in equal parts. PageTableSizes writes the widths of a table with a width in px on its
// cells; a share of the container is known here, in the layout. Before, each row was a line of its
// own and the edges of its cells did not meet those of the row above.
// Twin: table/PageTableSizes.swift on SwiftUI, which knows the width of the container.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object TableFixedColumns {

    /** Is [table] such a table? With a height its rows are shared too, which the slot table does not do. */
    fun holds(table: IRComponent): Boolean {
        fun last(type: String) = table.properties.lastOrNull { it.type == type }
        return ValueExtractors.extractKeyword(last("TableLayout")?.data)?.uppercase() == "FIXED" &&
            TableSpanGrid.percentage(last("Width") ?: last("InlineSize")) != null
    }

    /** The outer widths of the columns in [room], the width of the table without its gaps ([spacing] between two columns).
     *  [lines]: what the cells hold of the lines beside their columns (CollapsedLineShare). */
    fun widths(grid: TableSpanGrid.Grid, room: Double, spacing: Double, density: Float = 1f, lines: List<Double> = emptyList()): List<Double> {
        val own = arrayOfNulls<Double>(grid.cols)
        for (cell in grid.cells) if (cell.row == 0) {
            val whole = cell.percent?.let { room * it / 100 } ?: outer(cell.component)?.let { it * density - lines.drop(cell.col).take(cell.colSpan).sum() } ?: continue
            val each = (whole - spacing * (cell.colSpan - 1)).coerceAtLeast(0.0) / cell.colSpan
            for (c in cell.col until cell.col + cell.colSpan) own[c] = each
        }
        val taken = own.sumOf { it ?: 0.0 }
        val free = own.count { it == null }
        val rest = (room - taken).coerceAtLeast(0.0)
        // With a width on every column what is left goes to all of them by their size.
        return own.map { w -> if (w == null) rest / free else if (free > 0 || taken == 0.0) w else w + rest * w / taken }
    }

    /** The declared width of [cell] with its edges, px. */
    private fun outer(cell: IRComponent): Double? {
        fun px(type: String) = ValueExtractors.extractDp(cell.properties.lastOrNull { it.type == type }?.data)?.value?.toDouble()
        val width = px("Width") ?: return null
        if (cell.properties.any { it.type == "BoxSizing" && it.data == JsonPrimitive("BORDER_BOX") }) return width
        return width + listOf("Left", "Right").sumOf { s ->
            (px("Padding$s") ?: 0.0) + if (cell.properties.any { it.type == "Border${s}Style" && it.data != JsonPrimitive("NONE") }) px("Border${s}Width") ?: 0.0 else 0.0 }
    }
}
