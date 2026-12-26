package com.styleconverter.runtime.table

// Wave 57 (lane L11, U6) — which grid slots a table's cells cover, and how wide
// and high the tracks are, when a cell spans (`colspan` / `rowspan`, HTML
// §4.9.11). The nested Row/Column path has no tracks: the first cell of
// css-tables/border-conflict-resolution filled the row, and the green cell of
// css-tables/colspan-004 was 5 px too wide.
//
// Pure: numbers in, numbers out. TableSpanLayout measures and places.
// Only a table with a real span gets a plan, and since wave 58 a collapsing table
// whose borders CollapsedBorderConflict resolved; every other table keeps its path.
// Twin of the iOS TableSpanGrid.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.DecorationOps
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

object TableSpanGrid {

    /** One cell and the slots it covers. */
    data class Cell(
        val component: IRComponent,
        val row: Int, val col: Int,             // its first slot
        val rowSpan: Int, val colSpan: Int,     // clamped to the table
        val fixedWidth: Boolean,                // declares a px width: its column does not take spare room
    )

    /** The slot table of HTML §4.9.12. [tableWidth] is the declared px width, if any. */
    data class Grid(
        val cells: List<Cell>, val rows: Int, val cols: Int, val tableWidth: Double?,
        /** Rows, row groups and columns with borders of their own (§17.6.2.1). */
        val bands: CollapsedTableBands = CollapsedTableBands(),
        /** CollapsedBorderConflict resolved this table: its borders are whole lines painted in the background phase. */
        val resolved: Boolean = false,
        /** The width is a percentage: only the layout knows it, from its constraints. */
        val fills: Boolean = false,
        /** The table itself says `white-space: nowrap` or `pre`; its rows and cells inherit it. */
        val noWrap: Boolean = false,
    )

    /** HTML §4.9.11: a colspan above 1000 counts as 1000. */
    private const val MAX_SPAN = 1000

    /** The box's css-tables-3 §2.1 role, the HTML tag included. */
    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

    /** The last [type] declaration as an upper-case keyword. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)
            ?.uppercase()?.replace('-', '_')

    /** The declared px width of [c], or null (absent, %, auto). */
    private fun widthPx(c: IRComponent): Double? =
        ValueExtractors.extractDp(c.properties.lastOrNull { it.type == "Width" }?.data)?.value?.toDouble()

    /** A span attribute by HTML's rules: anything unreadable is 1. */
    private fun span(text: String?, zero: Int): Int = when (val n = text?.trim()?.toIntOrNull()) {
        null -> 1
        0 -> zero                               // rowspan="0": to the end of the group; colspan="0": 1
        else -> if (n < 0) 1 else minOf(n, MAX_SPAN)
    }

    /** A box the slot table can take as it stands: in flow, with no paint or size of its own. */
    private fun isPlainTrack(c: IRComponent) =
        c.properties.all { it.type == "Display" } && c.selectors.isEmpty() && c.media.isEmpty()

    /**
     * An out-of-flow or floated "cell" is no cell (CSS 2.1 §9.7); an image or a
     * clipped fill is no plain colour (contentLayer).
     */
    private fun isPlainCell(c: IRComponent) = role(c) == TableBoxTree.Role.CELL &&
        c.properties.none { it.type == "BackgroundImage" || it.type == "BackgroundClip" } &&
        keyword(c, "Position") !in setOf("ABSOLUTE", "FIXED") &&
        (keyword(c, "Float") ?: "NONE") == "NONE"

    /** The slot table of [table], or null: no span and no resolved borders, or a shape this path does not model. */
    fun of(table: IRComponent): Grid? {
        // The cheap tests first: nearly every box asked has neither.
        val children = table.children ?: return null
        val resolved = CollapsedBorderConflict.isResolved(table)
        if (!resolved && !spansBelow(children)) return null
        val grid = slots(table, ::isPlainTrack) ?: return null
        // `colspan="1"` everywhere is an ordinary table: leave it to its path.
        if (!resolved && !hasSpan(grid)) return null
        return grid.copy(resolved = resolved, fills = isPercentage(table.properties.lastOrNull { it.type == "Width" || it.type == "InlineSize" }),
            noWrap = noWrap(table, false))
    }

    /** The wire writes `width: 100%` as an object and `inline-size: 100%` as a bare number. */
    private fun isPercentage(p: IRProperty?): Boolean = when (val d = p?.data) {
        is JsonObject -> (d["type"] as? JsonPrimitive)?.content == "percentage"
        is JsonPrimitive -> p.type == "InlineSize" && !d.isString && d.content.toDoubleOrNull() != null
        else -> false
    }

    /** `white-space` and `text-wrap` inherit (css-text-3 §3): the nearest box that declares one decides. */
    private fun noWrap(c: IRComponent, inherited: Boolean): Boolean =
        c.properties.lastOrNull { it.type == "WhiteSpace" || it.type == "TextWrap" }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() in setOf("NOWRAP", "PRE") } ?: inherited

    /** Does [cell] of [grid] hold text that is drawn on one line whatever its column's width is? */
    fun unbreakable(grid: Grid, cell: Cell): Boolean {
        val row = grid.bands.rows.firstOrNull { cell.row in it.range }?.box
        return unbreakable(cell.component, row?.let { noWrap(it, grid.noWrap) } ?: grid.noWrap, inLine = false)
    }

    /** [inLine]: [c] is a piece of its parent's lines, so a line may break around its one word. */
    private fun unbreakable(c: IRComponent, inherited: Boolean, inLine: Boolean): Boolean {
        val noWrap = noWrap(c, inherited)
        val text = c._text
        if (!text.isNullOrBlank() && (noWrap || !inLine && !DecorationOps.hasSoftWrapOpportunity(text))) return true
        return c.children.orEmpty().any { unbreakable(it, noWrap, inLine = c.runs != null) }
    }

    /** Does a cell of [grid] cover more than one slot? */
    fun hasSpan(grid: Grid): Boolean = grid.cells.any { it.rowSpan > 1 || it.colSpan > 1 }

    /**
     * The slot table of any horizontal table whose rows, groups and columns
     * [accepts] takes; null for every other shape.
     */
    fun slots(table: IRComponent, accepts: (IRComponent) -> Boolean): Grid? {
        val children = table.children ?: return null
        if (role(table) != TableBoxTree.Role.TABLE) return null
        // Mirrored or sideways tracks are not modelled here.
        if (keyword(table, "Direction") == "RTL" ||
            (keyword(table, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return null
        val rows = mutableListOf<IRComponent>()
        val groupEnd = mutableListOf<Int>()                             // per row: one past its group's last row
        val bands = CollapsedTableBands()
        val close = { while (groupEnd.size < rows.size) groupEnd += rows.size }
        for (child in children) when (role(child)) {
            TableBoxTree.Role.ROW -> rows += child                      // neighbouring bare rows: one group
            TableBoxTree.Role.ROW_GROUP -> {
                if (!accepts(child)) return null                        // its paint would be lost
                close()
                val first = rows.size
                rows += child.children.orEmpty()
                bands.groups += CollapsedTableBands.Band(child, first until rows.size)
                close()                                                 // a rowspan stops here
            }
            // A column box counts for its borders only (§17.3); a stray box is not modelled.
            TableBoxTree.Role.NONE -> if (!bands.addColumns(child, accepts)) return null
            else -> return null                                         // a caption stands outside the grid (TableCaptionWrapper)
        }
        close()
        if (rows.isEmpty() || rows.any { role(it) != TableBoxTree.Role.ROW || !accepts(it) }) return null
        rows.forEachIndexed { i, row -> bands.rows += CollapsedTableBands.Band(row, i..i) }
        return place(rows, groupEnd, widthPx(table), bands)
    }

    /** Does any cell below declare a span? Groups are one level deeper. */
    private fun spansBelow(boxes: List<IRComponent>): Boolean = boxes.any { box ->
        box.children.orEmpty().any { c ->
            c.attrs?.colspan != null || c.attrs?.rowspan != null ||
                (role(box) == TableBoxTree.Role.ROW_GROUP && spansBelow(listOf(c)))
        }
    }

    /** HTML §4.9.12: each cell takes the first free slot of its row. */
    private fun place(rows: List<IRComponent>, groupEnd: List<Int>, tableWidth: Double?, bands: CollapsedTableBands): Grid? {
        val taken = HashSet<Pair<Int, Int>>()
        val cells = mutableListOf<Cell>()
        for ((r, row) in rows.withIndex()) {
            var c = 0
            for (cell in row.children.orEmpty()) {
                if (!isPlainCell(cell)) return null
                while (r to c in taken) c++                             // a rowspan from above holds it
                val cs = span(cell.attrs?.colspan, zero = 1)
                val rs = minOf(span(cell.attrs?.rowspan, zero = MAX_SPAN), groupEnd[r] - r)
                for (y in r until r + rs) for (x in c until c + cs) taken += y to x
                cells += Cell(cell, r, c, rs, cs, widthPx(cell) != null)
                c += cs
            }
        }
        if (cells.isEmpty()) return null
        return Grid(cells, rows.size, cells.maxOf { it.col + it.colSpan }, tableWidth, bands)
    }

    /**
     * CSS 2.1 §17.5.2.2 with room to spare: each column takes the max-content
     * width of its one-column cells ([natural], per cell), a spanning cell widens
     * the columns it covers, and what a declared table width leaves over goes to
     * the columns without a width. Shares are equal; browsers weigh them by
     * content, which no test of this corpus shows.
     */
    fun columnWidths(grid: Grid, natural: List<Double>, spacing: Double): List<Double> {
        val w = DoubleArray(grid.cols)
        val fixed = BooleanArray(grid.cols)
        val byColumns = grid.cells.withIndex().sortedBy { it.value.colSpan }  // §17.5.2.2: narrow spans first
        for ((i, cell) in byColumns) {
            val cols = cell.col until cell.col + cell.colSpan
            if (cell.colSpan == 1) {
                w[cell.col] = maxOf(w[cell.col], natural[i])
                fixed[cell.col] = fixed[cell.col] || cell.fixedWidth
            } else {
                widen(w, fixed, cols, natural[i] - cols.sumOf { w[it] } - spacing * (cell.colSpan - 1))
            }
        }
        grid.tableWidth?.let { widen(w, fixed, 0 until grid.cols, it - w.sum() - spacing * (grid.cols + 1)) }
        return w.toList()
    }

    /**
     * CSS 2.1 §17.5.2.2: a table is no wider than [available], but every column keeps its
     * min-content width ([least], per cell). [widths] are the max-content ones. How the room
     * is shared is left open there: here a column that wants no more than an equal share
     * gets what it wants, the wide ones divide the rest. ([least] cannot decide it: a text
     * under this renderer's break-word shim answers one em, not its longest word.)
     */
    fun fitted(grid: Grid, widths: List<Double>, least: List<Double>, available: Double, spacing: Double): List<Double> {
        var room = available - spacing * (grid.cols + 1)
        if (widths.sum() <= room) return widths
        val min = columnWidths(grid.copy(tableWidth = null), least, spacing)
        val out = DoubleArray(grid.cols)
        widths.indices.sortedBy { widths[it] }.forEachIndexed { n, c ->
            out[c] = minOf(widths[c], maxOf(min[c], room / (grid.cols - n)))
            room -= out[c]
        }
        return out.toList()
    }

    /** Share [lack] between the columns of [cols] that have no width, else all of them. */
    private fun widen(w: DoubleArray, fixed: BooleanArray, cols: IntRange, lack: Double) {
        if (lack <= 0) return
        val open = cols.filterNot { fixed[it] }.ifEmpty { cols.toList() }
        for (c in open) w[c] += lack / open.size
    }

    /** §17.5.3: the highest one-row cell; a row span's excess goes to its last row. */
    fun rowHeights(grid: Grid, natural: List<Double>, spacing: Double): List<Double> {
        val h = DoubleArray(grid.rows)
        for ((i, cell) in grid.cells.withIndex().sortedBy { it.value.rowSpan }) {
            val above = (cell.row until cell.row + cell.rowSpan - 1).sumOf { h[it] + spacing }
            val last = cell.row + cell.rowSpan - 1
            h[last] = maxOf(h[last], natural[i] - above)
        }
        return h.toList()
    }

    /** The start of every track, one border spacing before the first (§17.6.1), and the total extent. */
    fun starts(tracks: List<Double>, spacing: Double): Pair<List<Double>, Double> {
        var at = spacing
        val out = tracks.map { t -> at.also { at += t + spacing } }
        return out to at
    }

    /** `transparent`, in the converter's own shape. */
    private val TRANSPARENT = buildJsonObject {
        putJsonObject("srgb") { put("r", 0); put("g", 0); put("b", 0); put("a", 0) }
        put("original", "transparent")
    }

    /**
     * The cell as its content layer: a cell is as high as its row (§17.5.3), but
     * its content is measured before the row height is known. So the background
     * and the borders are painted by a box behind it that gets the final size,
     * and the content keeps only their room.
     */
    fun contentLayer(cell: IRComponent): IRComponent = cell.copy(
        // Wave 58: an inset shadow lies on the background too (css-backgrounds-3 §6.1).
        properties = cell.properties.filterNot {
            it.type == "BackgroundColor" || it.type == "BoxShadow" || BORDER_COLOR.matches(it.type) } +
            listOf("Top", "Right", "Bottom", "Left")
                .filter { side -> cell.properties.any { it.type == "Border${side}Style" } }
                .map { IRProperty("Border${it}Color", TRANSPARENT) }
    )

    /** One side's border colour. */
    private val BORDER_COLOR = Regex("^Border(Top|Right|Bottom|Left)Color$")
}
