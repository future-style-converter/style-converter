package com.styleconverter.runtime.table

// Wave 58 (lane L7, U2) — the borders of rows, row groups, columns and column
// groups in the collapsing model (CSS 2.1 §17.6.2: "borders can be specified on
// cells, rows, row groups, columns, and column groups"). Each such box is a band
// of rows or columns and asks for the lines around it.
//
// Before, those borders were lost and every table was red where the winner is
// green (CSS2/borders/border-conflict-style-107).
// Twin of the iOS CollapsedTableBands.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive

class CollapsedTableBands {

    /** One box and the rows (or columns) it covers. */
    class Band(val box: IRComponent, val range: IntRange)

    val rows = mutableListOf<Band>()
    val groups = mutableListOf<Band>()
    private val columns = mutableListOf<Band>()
    private val columnGroups = mutableListOf<Band>()

    /** Takes a `<col>` or `<colgroup>`; false when [child] is no column box or carries more than [accepts] allows. */
    fun addColumns(child: IRComponent, accepts: (IRComponent) -> Boolean): Boolean {
        if (!TableBoxTree.generatesNoBoxes(child._tag) && !CollapsedTableGeometry.isDeclaredColumn(child)) return false
        if (!accepts(child)) return false
        // One past the columns described so far.
        val at = maxOf(columns.lastOrNull()?.range?.last ?: -1, columnGroups.lastOrNull()?.range?.last ?: -1) + 1
        if (child._tag?.lowercase() == "col") {
            columns += Band(child, at..at)
            return true
        }
        val cols = child.children.orEmpty()
        if (!cols.all(accepts)) return false
        cols.forEachIndexed { i, col -> columns += Band(col, at + i..at + i) }
        columnGroups += Band(child, at until at + maxOf(1, cols.size))          // an empty group: one column
        return true
    }

    /**
     * What the row side of the table asks of the horizontal line above row [line]
     * in column [col], strongest first (§17.6.2.1 rule 4; the upper box before the
     * lower one). [last] is the table's last line.
     */
    fun onHorizontal(line: Int, col: Int, last: Int): List<Pair<IRComponent, String>> =
        along(byRow, line, "Bottom", "Top") + along(byGroup, line, "Bottom", "Top") +
            ends(byColumn, col, line, last, "Top", "Bottom") + ends(byColumnGroup, col, line, last, "Top", "Bottom")

    /** The same for the vertical line left of column [line] in row [row]. */
    fun onVertical(line: Int, row: Int, last: Int): List<Pair<IRComponent, String>> =
        ends(byRow, row, line, last, "Left", "Right") + ends(byGroup, row, line, last, "Left", "Right") +
            along(byColumn, line, "Right", "Left") + along(byColumnGroup, line, "Right", "Left")

    /** The bands by the lines they touch and the tracks they cover: every side of every cell asks. */
    private class Index(bands: List<Band>) {
        val ending = bands.groupBy({ it.range.last + 1 }, { it.box })
        val starting = bands.groupBy({ it.range.first }, { it.box })
        val covering = bands.flatMap { b -> b.range.map { it to b.box } }.groupBy({ it.first }, { it.second })
    }

    // Read first when a line is resolved: TableSpanGrid.slots has added every band by then.
    private val byRow by lazy { Index(rows) }
    private val byGroup by lazy { Index(groups) }
    private val byColumn by lazy { Index(columns) }
    private val byColumnGroup by lazy { Index(columnGroups) }

    /** Bands that end or start at [line]. */
    private fun along(bands: Index, line: Int, end: String, start: String) =
        bands.ending[line].orEmpty().map { it to end } + bands.starting[line].orEmpty().map { it to start }

    /** Bands across the line: they ask only for the table's first and last one. */
    private fun ends(bands: Index, at: Int, line: Int, last: Int, first: String, end: String) =
        if (line != 0 && line != last) emptyList()
        else bands.covering[at].orEmpty().map { it to if (line == 0) first else end }

    companion object {
        /**
         * [table] with a row around every cell that stands in the table or in a row
         * group itself (CSS 2.1 §17.2.1 rule 2). The document has such cells because
         * the extractor leaves a `<tr>` out that only the HTML parser wrote.
         */
        fun withRows(table: IRComponent): IRComponent {
            val kids = table.children ?: return table
            fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)
            if (kids.none { role(it) == TableBoxTree.Role.CELL || role(it) == TableBoxTree.Role.ROW_GROUP }) return table
            val out = mutableListOf<IRComponent>()
            var run = mutableListOf<IRComponent>()                              // the open run of cells
            fun close() {
                if (run.isEmpty()) return
                val name = "#row${out.size}"
                out += IRComponent(id = table.id + name, name = table.name + name, children = run,
                    properties = listOf(IRProperty("Display", JsonPrimitive("TABLE_ROW"))))
                run = mutableListOf()
            }
            for (kid in kids) when (role(kid)) {
                TableBoxTree.Role.CELL -> run += kid
                TableBoxTree.Role.ROW_GROUP -> { close(); out += withRows(kid) }
                else -> { close(); out += kid }
            }
            close()
            return table.copy(children = out)
        }
    }
}
