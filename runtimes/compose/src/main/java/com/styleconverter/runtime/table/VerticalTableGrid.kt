package com.styleconverter.runtime.table

// Wave 58 (lane L6) — the tracks of a table in a VERTICAL writing mode.
//
// css-tables-3 §3.8: a column has ONE size, the largest of its cells, and so has
// a row; every cell then fills its slot. VerticalTableFlow lays each row out by
// itself, so the 2 px cells of css-tables/collapsed-border-vertical-rtl-overflow
// were 54 px long beside 130 px ones and stood at the end of the column.
//
// All numbers here are along the FLOW axes: "inline" is the way the cells of a
// row follow each other (down or up the page), "block" the way the rows do.
// VerticalTableLayout turns them into x and y.
//
// SwiftUI twin: StyleEngine/table/VerticalTableGrid.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.text.VerticalFlowSides

internal object VerticalTableGrid {

    /**
     * One cell, its slot, the track boxes painted behind it (CSS 2.1 §17.5.1), the
     * lowest first, and where its content stands along the block axis: 0 at the
     * start of its slot, 1 at the end.
     */
    data class Cell(val component: IRComponent, val row: Int, val col: Int, val behind: List<IRComponent>, val align: Double)

    /** The table: [rowBoxes] and [groupOf] (null: no group) per row, [rowMin] the declared px block size of a row. */
    data class Grid(
        val cells: List<Cell>, val cols: Int,
        val rowBoxes: List<IRComponent>, val groupOf: List<IRComponent?>, val rowMin: List<Double>,
        val sides: VerticalFlowSides, val collapsed: Boolean,
    ) {
        val rows get() = rowBoxes.size
        fun at(row: Int, col: Int): Cell? = cells.firstOrNull { it.row == row && it.col == col }
    }

    /** Where every track starts and how large it is, and the extent of the whole table on that axis. */
    data class Tracks(val starts: List<Double>, val sizes: List<Double>, val extent: Double) {
        /** The line before track [i]; the one after the last track for i = count. */
        fun line(i: Int): Double = if (i < starts.size) starts[i] else starts.last() + sizes.last()
    }

    /**
     * The grid of [table], whose used declarations are [properties]; null when it
     * is no vertical table or has a shape this path does not model.
     */
    fun of(table: IRComponent, properties: List<IRProperty>): Grid? {
        val sides = VerticalFlowSides.of(properties) ?: return null             // the cheap test first
        if (TableBoxTree.roleOf(table, useUaTagDefaults = true) != TableBoxTree.Role.TABLE) return null
        val rows = mutableListOf<IRComponent>()
        val groups = mutableListOf<IRComponent?>()
        for (child in table.children.orEmpty()) when (TableBoxTree.roleOf(child, useUaTagDefaults = true)) {
            TableBoxTree.Role.ROW -> { rows += child; groups += null }
            TableBoxTree.Role.ROW_GROUP -> child.children.orEmpty().forEach { rows += it; groups += child }
            // §2.1: a column box generates no box; its background is drawn behind the cells.
            else -> if (!CollapsedTableGeometry.isDeclaredColumn(child) && !TableBoxTree.generatesNoBoxes(child._tag)) return refused("a child that is no row")
        }
        val shown = rows.indices.filter { rows[it] in TableRowBoxes.boxed(rows) }
        if (shown.isEmpty()) return null
        val columns = TableBoxTree.columnChains(table.children)
        val cells = mutableListOf<Cell>()
        for ((r, at) in shown.withIndex()) {
            if (TableBoxTree.roleOf(rows[at], useUaTagDefaults = true) != TableBoxTree.Role.ROW) return refused("a stray box in a row group")
            rows[at].children.orEmpty().forEachIndexed { c, cell ->
                if (TableBoxTree.roleOf(cell, useUaTagDefaults = true) != TableBoxTree.Role.CELL || outOfFlow(cell)) return refused("a stray box in a row")
                if (spans(cell.attrs?.colspan) || spans(cell.attrs?.rowspan)) return refused("a cell that spans")
                // §17.5.1: column group, column, row group, row.
                val behind = columns.getOrNull(c).orEmpty().reversed() + listOfNotNull(groups[at], rows[at])
                // The row boxes are skipped, so the cell takes from them what it inherits.
                val above = groups[at]?.properties.orEmpty() + rows[at].properties
                val inherited = above.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }
                cells += Cell(
                    if (inherited.isEmpty()) cell else cell.copy(properties = inherited + cell.properties),
                    r, c, behind.filter { b -> b.properties.any { it.type == "BackgroundColor" } }, blockAlign(cell, above))
            }
        }
        if (cells.isEmpty()) return null
        return Grid(
            cells, cells.maxOf { it.col } + 1, shown.map { rows[it] }, shown.map { groups[it] },
            // The block size of a row is a width here.
            shown.map { at -> ValueExtractors.extractDp(value(rows[at], "Width"))?.value?.toDouble() ?: 0.0 },
            sides, keyword(properties, "BorderCollapse") == "COLLAPSE",
        )
    }

    private fun refused(why: String): Grid? {
        PropertyTracker.markUnhandled("WritingMode:vertical table without shared tracks, $why")
        return null
    }

    /**
     * §3.8 for one axis: each of [count] tracks is as large as its largest cell
     * ([natural], with [index] naming a cell's track) and its own [min]; [before]
     * and [after] are the table's frame, [between] the border spacing.
     */
    fun tracks(
        count: Int, natural: List<Double>, index: List<Int>, min: List<Double>,
        before: Double, between: Double, after: Double,
    ): Tracks {
        val sizes = MutableList(count) { min.getOrElse(it) { 0.0 } }
        natural.forEachIndexed { i, n -> sizes[index[i]] = maxOf(sizes[index[i]], n) }
        var at = before
        val starts = sizes.map { s -> at.also { at += s + between } }
        return Tracks(starts, sizes, at - between + after)
    }

    /**
     * `vertical-align` works along the block axis (§3.8.3), which is horizontal
     * here. The HTML sheet has a row group `middle` and everything below it, down
     * to `<td>` and `<th>`, inherit: [above] are the boxes the cell would ask.
     */
    private fun blockAlign(cell: IRComponent, above: List<IRProperty>): Double {
        val isHtml = cell._tag?.lowercase() in setOf("td", "th")
        val value = keyword(cell.properties, "VerticalAlign") ?: if (isHtml) keyword(above, "VerticalAlign") ?: "MIDDLE" else null
        return when (value) {
            "MIDDLE" -> 0.5
            "BOTTOM" -> 1.0
            // `top`, and the baseline kinds: one-line cells share it at the start.
            else -> 0.0
        }
    }

    private fun spans(text: String?): Boolean = text != null && text.trim() != "1"

    private fun outOfFlow(c: IRComponent): Boolean =
        keyword(c.properties, "Position") in setOf("ABSOLUTE", "FIXED") || (keyword(c.properties, "Float") ?: "NONE") != "NONE"

    private fun value(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data

    /** The last [type] keyword, in the wire's upper-case underscore spelling. */
    fun keyword(properties: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}
