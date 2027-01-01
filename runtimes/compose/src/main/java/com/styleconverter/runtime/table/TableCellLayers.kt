package com.styleconverter.runtime.table

// Wave 58 (lane L7, U2) — in which order a TableSpanLayout table is painted, and
// where a cell's content stands in a row that is higher.
//
// Collapsed borders are painted in the background phase, AFTER the backgrounds of
// the block boxes in the cells and before all inline content (CSS 2.1 Appendix E;
// css-tables/collapsed-border-paint-phase-001: a green inline-block covers the red
// border, -002: the green border covers a red block). A composable cannot be cut in
// two phases here, so a cell that holds block backgrounds only goes under the lines
// and every other cell above them.
//
// Twin of the iOS TableCellLayers.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object TableCellLayers {

    /** What one view of the table is. BOX: background and inset shadow, in a separated table the borders too.
     *  Only in a table with sticky parts (StickyCells): GROUND, a row's colour behind a cell that leaves it, AREA,
     *  which draws nothing and says how high a cell is, and WHOLE, box and content in one (CellAsOneBox). */
    enum class Part { BOX, LINES, CONTENT, GROUND, AREA, WHOLE }

    /** One view of the table; [cell] is an index into the grid's cells. */
    data class Layer(val part: Part, val cell: Int)

    /** Back to front. */
    fun order(grid: TableSpanGrid.Grid): List<Layer> {
        val all = grid.cells.indices.toList()
        fun layers(part: Part, cells: List<Int>) = cells.map { Layer(part, it) }
        if (!grid.resolved) return layers(Part.BOX, all) + layers(Part.CONTENT, all)
        val (under, above) = all.partition { isBackgroundOnly(grid.cells[it].component) }
        return layers(Part.BOX, all) + layers(Part.CONTENT, under) + layers(Part.LINES, all) + layers(Part.CONTENT, above)
    }

    /** Elements that are plain blocks in HTML's own style sheet (null: a `<div>`, the wire leaves it out). */
    private val BLOCK_TAGS = setOf(null, "div", "p", "section", "article", "header", "footer", "main")

    /** Declarations that lift a box out of the background phase (positioned, stacking context, float). */
    private val LIFTING = setOf("Position", "Float", "Opacity", "Transform", "Filter", "BackdropFilter",
        "MixBlendMode", "Isolation", "WillChange", "ZIndex")

    /** Is everything below [box] a block with no text, image or stacking context? */
    fun isBackgroundOnly(box: IRComponent): Boolean =
        box._text.isNullOrBlank() && box.pseudos == null && box.children.orEmpty().all { child ->
            (keyword(child, "Display") ?: "BLOCK") == "BLOCK" && child._tag?.lowercase() in BLOCK_TAGS &&
                child.properties.none { it.type in LIFTING } && isBackgroundOnly(child)
        }

    /**
     * How far each content moves down in its row (CSS 2.1 §17.5.3). [natural] are
     * the cells' own heights, [heights] the rows'. Every collapsed line belongs whole
     * to the cell above it, CSS counts half of it: the other half is no free room.
     * [px] turns a CSS px into the unit of the heights.
     */
    fun offsets(grid: TableSpanGrid.Grid, natural: List<Double>, heights: List<Double>, spacing: Double, px: Double): List<Double> {
        val own = grid.cells.mapIndexed { i, cell ->
            natural[i] - if (grid.resolved) bottomLine(cell.component) * px / 2 else 0.0
        }
        // The highest one-row cell of every row, once for all cells.
        val highest = DoubleArray(grid.rows) { Double.NEGATIVE_INFINITY }
        val highestOwn = DoubleArray(grid.rows) { Double.NEGATIVE_INFINITY }
        grid.cells.forEachIndexed { i, cell ->
            if (cell.rowSpan != 1) return@forEachIndexed
            highest[cell.row] = maxOf(highest[cell.row], natural[i])
            highestOwn[cell.row] = maxOf(highestOwn[cell.row], own[i])
        }
        return grid.cells.mapIndexed { i, cell ->
            val share = share(cell.component)
            if (share == 0.0) return@mapIndexed 0.0
            val free = if (cell.rowSpan == 1) {
                // A row that a row span made higher than all its cells: the rest is free as well.
                val extra = heights[cell.row] - highest[cell.row]
                highestOwn[cell.row] - own[i] + extra
            } else {
                (cell.row until cell.row + cell.rowSpan).sumOf { heights[it] } + spacing * (cell.rowSpan - 1) - natural[i]
            }
            maxOf(0.0, free) * share
        }
    }

    /** The px of the line below the cell. */
    private fun bottomLine(c: IRComponent): Double =
        ValueExtractors.extractDp(c.properties.lastOrNull { it.type == "BorderBottomWidth" }?.data)?.value?.toDouble() ?: 0.0

    /**
     * The part of the free room above the content: `td` and `th` are centred by HTML's
     * style sheet (§15.3.8), a CSS table cell stands on the baseline, which is the top
     * here (cells of one row share their first line in this corpus).
     */
    internal fun share(c: IRComponent): Double {
        val data = c.properties.lastOrNull { it.type == "VerticalAlign" }?.data
        val word = ((data as? JsonObject)?.get("value") as? JsonPrimitive)?.content ?: ValueExtractors.extractKeyword(data)
        return when (word?.uppercase()) {
            "MIDDLE" -> 0.5
            "BOTTOM" -> 1.0
            null -> if (c._tag?.lowercase() in setOf("td", "th")) 0.5 else 0.0
            else -> 0.0
        }
    }

    /** An enum value in the wire's upper-case, underscore spelling. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}
