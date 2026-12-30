package com.styleconverter.runtime.table

// Wave 57 (lane L11, U6) — which grid slots a table's cells cover, and how wide
// and high the tracks are, when a cell spans (`colspan` / `rowspan`, HTML
// §4.9.11). The nested Row/Column path has no tracks: the first cell of
// css-tables/border-conflict-resolution filled the row, and the green cell of
// css-tables/colspan-004 was 5 px too wide.
//
// Pure: numbers in, numbers out. TableSpanLayout measures and places.
// A table gets a plan when it has a real span, when CollapsedBorderConflict resolved its
// borders (wave 58), or when its texts make its columns (TableSharedColumns, wave 59).
// Twin of the iOS TableSpanGrid.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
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
        val percent: Double? = null,            // `width: 30%` as 30
        val leastHeight: Double = 0.0,          // its declared height with its edges, px: a least height of the row (§17.5.3)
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
        /** The table says or inherits `white-space: nowrap` or `pre`; its rows and cells inherit it. */
        val noWrap: Boolean = false,
        /** The table says or inherits `word-break: break-all` or `overflow-wrap: anywhere` (TableLeastWidths.anywhere). */
        val anywhere: Boolean = false,
        /** `table-layout: fixed` with a width that only the layout knows (TableFixedColumns). */
        val fixedLayout: Boolean = false,
        /** Which limits of its own the table has. */
        val limits: TableOwnLimits = TableOwnLimits(),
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
    /** Wave 60: a row or a group has no margin and no padding (CSS 2.1 §8.3, §8.4) and,
     *  without a size, nothing for `box-sizing` to act on. `* { box-sizing; margin: 0;
     *  padding: 0 }` puts all three on every row of a page. */
    private fun isPlainTrack(c: IRComponent) =
        c.properties.all { p -> p.type == "Display" || com.styleconverter.runtime.typography.inline.InertInitialValue.isBoxSizing(p) ||
            p.type.startsWith("Margin") || p.type.startsWith("Padding") || paintsNothing(p) } && c.selectors.isEmpty() && c.media.isEmpty()

    /** Counters are in the text of the generated boxes already; the others say how a page breaks or a pointer looks. */
    private val NO_PAINT = setOf("CounterReset", "CounterIncrement", "CounterSet", "Cursor", "BreakInside", "BreakBefore", "BreakAfter",
        "PageBreakInside", "PageBreakBefore", "PageBreakAfter", "UserSelect", "PointerEvents", "TouchAction")

    /** Does this declaration of a row, a group or a column leave the picture as it is? A change over time paints nothing by itself. */
    internal fun paintsNothing(p: IRProperty): Boolean = p.type in NO_PAINT || p.type.startsWith("Transition")

    /**
     * An out-of-flow or floated "cell" is no cell (CSS 2.1 §9.7); an image or a
     * clipped fill is no plain colour (contentLayer).
     */
    private fun isPlainCell(c: IRComponent) = role(c) == TableBoxTree.Role.CELL &&
        c.properties.none { it.type == "BackgroundImage" || it.type == "BackgroundClip" } &&
        keyword(c, "Position") !in setOf("ABSOLUTE", "FIXED") &&
        (keyword(c, "Float") ?: "NONE") == "NONE"

    /** The slot table of [table], or null: no span and no resolved borders, or a shape this path does not model.
     *  [inherited]: what the table hands down to its children, its own declarations and those above it. */
    fun of(table: IRComponent, inherited: List<IRProperty> = emptyList()): Grid? {
        val resolved = CollapsedBorderConflict.isResolved(table)
        // Wave 60: TableSpanLayout places from the right side then (§17.5).
        val grid = slots(TableRowStyles.onCells(table), ::isPlainTrack, rightToLeft = true) ?: return null
        // Equal collapsed borders overlap between the rows; resolve() took the tables of text.
        if (!resolved && !hasSpan(grid) && keyword(table, "Direction") != "RTL" &&
            !(TableSharedColumns.fromText(table, grid) && CollapsedTableGeometry.overlapPx(table) == 0.0)) return null
        return grid.copy(resolved = resolved, tableWidth = TableOwnLimits.innerWidth(table, resolved), limits = TableOwnLimits.of(table),
            fixedLayout = TableFixedColumns.holds(table), fills = percentage(widthOf(table)) != null,
            noWrap = TableLeastWidths.noWrap(table.properties, TableLeastWidths.noWrap(inherited, false)),
            anywhere = TableLeastWidths.anywhere(table.properties, TableLeastWidths.anywhere(inherited, false)))
    }

    /** The wire writes `width: 100%` as an object and `inline-size: 100%` as a bare number. */
    fun percentage(p: IRProperty?): Double? = when (val d = p?.data) {
        is JsonObject -> d.takeIf { (it["type"] as? JsonPrimitive)?.content == "percentage" }
            ?.let { ((it["value"] ?: it["percentage"]) as? JsonPrimitive)?.content?.toDoubleOrNull() }
        is JsonPrimitive -> if (d.isString || p.type !in BARE_PERCENT) null else d.content.toDoubleOrNull()
        else -> null
    }

    /** The logical sizes, whose percentage is a bare number on the wire. */
    private val BARE_PERCENT = setOf("InlineSize", "BlockSize")

    /**
     * Wave 60: `height` on a cell is a least height of its row, and the content stands in it by
     * `vertical-align` (§17.5.3). null: no such height, or a child counts a percentage from it, and
     * the content keeps the height itself.
     */
    internal fun leastHeight(c: IRComponent): Double? {
        val px = ValueExtractors.extractDp(c.properties.lastOrNull { it.type == "Height" }?.data)?.value?.toDouble() ?: return null
        if (c.children.orEmpty().any { k -> k.properties.any { it.type in HEIGHTS && percentage(it) != null } }) return null
        if (keyword(c, "BoxSizing") == "BORDER_BOX") return px
        fun edge(type: String) = ValueExtractors.extractDp(c.properties.lastOrNull { it.type == type }?.data)?.value?.toDouble() ?: 0.0
        return px + listOf("Top", "Bottom").sumOf { s ->
            edge("Padding$s") + if ((keyword(c, "Border${s}Style") ?: "NONE") == "NONE") 0.0 else edge("Border${s}Width") }
    }

    private val HEIGHTS = setOf("Height", "MinHeight", "MaxHeight")

    private fun widthOf(c: IRComponent) = c.properties.lastOrNull { it.type == "Width" || it.type == "InlineSize" }

    /** Does a cell of [grid] cover more than one slot? */
    fun hasSpan(grid: Grid): Boolean = grid.cells.any { it.rowSpan > 1 || it.colSpan > 1 }

    /**
     * The slot table of any horizontal table whose rows, groups and columns
     * [accepts] takes; null for every other shape.
     */
    fun slots(table: IRComponent, accepts: (IRComponent) -> Boolean, rightToLeft: Boolean = false): Grid? {
        val children = table.children ?: return null
        if (role(table) != TableBoxTree.Role.TABLE) return null
        // Mirrored or sideways tracks are not modelled here.
        if (keyword(table, "Direction") == "RTL" && !rightToLeft ||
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
                cells += Cell(cell, r, c, rs, cs, widthPx(cell) != null, percentage(widthOf(cell)), leastHeight(cell) ?: 0.0)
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
     * the columns without a width. Shares go by content, as in browsers
     * (css-tables-3 §3.9.3). TableSpanLayout asks without a table width (TableFittedColumns).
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

    /** Share [lack] by content between the columns of [cols] that have no width, else all of them. */
    private fun widen(w: DoubleArray, fixed: BooleanArray, cols: IntRange, lack: Double) {
        if (lack <= 0) return
        val open = cols.filterNot { fixed[it] }.ifEmpty { cols.toList() }
        val sum = open.sumOf { w[it] }
        for (c in open) w[c] += if (sum > 0) lack * w[c] / sum else lack / open.size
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
     * and the content keeps only their room. [tracksKnowHeights]: the rows count the declared height
     * themselves; the table whose lines run down measures its cells with it (VerticalTableLayout).
     */
    fun contentLayer(source: IRComponent, tracksKnowHeights: Boolean = true): IRComponent = contentOf(
        if (!tracksKnowHeights || leastHeight(source) == null) source else source.copy(properties = source.properties.filterNot { it.type == "Height" }))

    private fun contentOf(cell: IRComponent): IRComponent = cell.copy(
        // Wave 58: an inset shadow lies on the background too (css-backgrounds-3 §6.1).
        properties = cell.properties.filterNot {
            // A percentage of the table is the column's width already (wave 59).
            ((it.type == "Width" || it.type == "InlineSize") && percentage(it) != null) ||
            it.type == "BackgroundColor" || it.type == "BoxShadow" || BORDER_COLOR.matches(it.type) } +
            listOf("Top", "Right", "Bottom", "Left")
                .filter { side -> cell.properties.any { it.type == "Border${side}Style" } }
                .map { IRProperty("Border${it}Color", TRANSPARENT) } + ownWidth(cell)
    )

    /**
     * Wave 59 (L9): a cell's own text is laid out in the width of its column. Only a box with a width
     * gives its text the whole line (placeholderFillsParentWidth), so a centred `<th>` stood at the left.
     * That width is the border box, so a cell with a height of its own, which it would change too, is left out.
     */
    private fun ownWidth(cell: IRComponent): List<IRProperty> {
        val sized = cell.properties.any { it.type in SIZES && ("Height" in it.type || it.type == "BlockSize" || percentage(it) == null) }
        return if (sized || cell._text.isNullOrBlank()) emptyList()
        else listOf(IRProperty("Width", FULL), IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")))
    }

    private val SIZES = setOf("Width", "InlineSize", "Height", "BlockSize", "MinHeight", "MaxHeight")

    internal val FULL = kotlinx.serialization.json.buildJsonObject {
        put("type", JsonPrimitive("percentage"))
        put("value", JsonPrimitive(100))
    }

    /** One side's border colour. */
    private val BORDER_COLOR = Regex("^Border(Top|Right|Bottom|Left)Color$")
}
