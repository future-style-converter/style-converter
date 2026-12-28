package com.styleconverter.runtime.table

// Wave 60, round 9: `<col style="background: …">` (CSS 2.1 §17.5.1). A column is painted under its rows and cells and only
// where the cells are, so its colour is the ground of every cell of the column that has none of its own and stands in a row
// and a group without one. The slot table knows no painted columns: such a table lost the cells of the column.
//
// LIMIT: a picture as the ground of a column runs over the whole column and is left out, with a line in the log.
// Twin: StyleEngine/table/ColumnGrounds.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty

internal object ColumnGrounds {

    private const val COLOUR = "BackgroundColor"
    private fun isGround(p: IRProperty) = p.type == COLOUR || p.type == "BackgroundImage"
    private fun paints(c: IRComponent) = c.properties.any(::isGround)
    private fun isColumn(c: IRComponent) = c._tag?.lowercase() in setOf("col", "colgroup")
    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

    /** [table] with the colours of its columns on its cells, or the same instance (nearly always). */
    fun onCells(table: IRComponent): IRComponent {
        val parts = table.children.orEmpty()
        val columns = parts.filter(::isColumn).flatMap { c ->
            val group = c.properties.lastOrNull { it.type == COLOUR }
            if (c._tag?.lowercase() == "col" || c.children.isNullOrEmpty()) listOf(c to group)
            else c.children.map { it to (it.properties.lastOrNull { p -> p.type == COLOUR } ?: group) }
        }
        if (columns.none { (c, colour) -> colour != null || paints(c) }) return table
        if (parts.any { isColumn(it) && (listOf(it) + it.children.orEmpty()).any { c -> c.properties.any { p -> p.type == "BackgroundImage" } } })
            PropertyTracker.markUnhandled("BackgroundImage on a table column")
        val colours = columns.map { it.second }
        return table.copy(children = parts.map { part -> when (role(part)) {
            TableBoxTree.Role.ROW -> if (paints(part)) part else rows(listOf(part), colours).single()
            TableBoxTree.Role.ROW_GROUP -> if (paints(part)) part else part.copy(children = rows(part.children.orEmpty(), colours))
            else -> if (isColumn(part)) bare(part) else part
        } })
    }

    private fun bare(c: IRComponent): IRComponent =
        c.copy(properties = c.properties.filterNot(::isGround), children = c.children?.map(::bare))

    /** The rows of one group; a cell with `rowspan` keeps its slots taken in the rows below (HTML §4.9.12). */
    private fun rows(rows: List<IRComponent>, colours: List<IRProperty?>): List<IRComponent> {
        val taken = HashSet<Pair<Int, Int>>()
        return rows.mapIndexed { r, row ->
            if (role(row) != TableBoxTree.Role.ROW) return@mapIndexed row
            var at = 0
            val cells = row.children.orEmpty().map { cell ->
                if (role(cell) != TableBoxTree.Role.CELL) return@map cell
                while (r to at in taken) at++
                val wide = cell.attrs?.colspan?.trim()?.toIntOrNull()?.coerceIn(1, 1000) ?: 1
                val high = cell.attrs?.rowspan?.trim()?.toIntOrNull()?.coerceIn(1, 1000) ?: 1
                for (y in r + 1 until minOf(r + high, rows.size)) for (x in at until at + wide) taken += y to x
                // A cell over several columns shows them all; the first one stands for them.
                val colour = colours.getOrNull(at)
                at += wide
                if (colour == null || paints(row) || paints(cell)) cell else cell.copy(properties = cell.properties + colour)
            }
            if (cells.indices.all { cells[it] === row.children!![it] }) row else row.copy(children = cells)
        }
    }
}
