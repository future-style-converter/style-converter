package com.styleconverter.runtime.table

// Wave 58 (lane L7, U3) — the outer size of a floated table whose cells are all
// empty, written on the table so that RootFloatForest can pack it.
//
// A float row is packed only when every member's size is known without its
// container. A table's size comes from its columns (CSS 2.1 §17.5.2), so the
// sixteen floated tables of CSS2/borders/border-conflict-style-107 stood one below
// the other instead of four in a row. For empty cells the columns are plain sums of
// borders, padding and declared sizes.
//
// Only a table CollapsedBorderConflict resolves: its lines are then whole px on one
// side of each cell. Twin of the iOS FloatedTableSize.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object FloatedTableSize {

    /** Own sizes of a table that are not part of the sum. */
    private val TABLE_SIZES = setOf("Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight")

    /** Declarations of a cell that change its size in a way [emptySize] does not read. */
    private val LIMITS = setOf("MinWidth", "MinHeight", "MaxWidth", "MaxHeight", "BoxSizing", "InlineSize", "BlockSize")

    /** [table] with resolved borders and its size in px, or null when a cell has content or a size this sum does not know. */
    fun measured(table: IRComponent): IRComponent? {
        if (table.properties.any { it.type in TABLE_SIZES || it.type.startsWith("Padding") || it.type.startsWith("Margin") }) return null
        val resolved = CollapsedBorderConflict.resolve(table)
        if (!CollapsedBorderConflict.isResolved(resolved)) return null
        val grid = TableSpanGrid.of(resolved) ?: return null
        val sizes = grid.cells.map { emptySize(it.component) ?: return null }
        val width = TableSpanGrid.columnWidths(grid, sizes.zip(CollapsedLineShare.outerGaps(grid)) { size, gap -> size.first + gap.first + gap.second }, 0.0).sum()
        val height = TableSpanGrid.rowHeights(grid, sizes.map { it.second }, 0.0).sum()
        fun size(type: String, px: Double) = IRProperty(type, buildJsonObject { put("type", "length"); put("px", px) })
        return resolved.copy(properties = resolved.properties + size("Width", width) + size("Height", height))
    }

    /** Did [measured] write this table? */
    fun isMeasured(c: IRComponent): Boolean =
        CollapsedBorderConflict.isResolved(c) && c.properties.any { it.type == "Width" }

    /** The border box of a cell without content, or null when it has any. */
    private fun emptySize(cell: IRComponent): Pair<Double, Double>? {
        if (!cell.children.isNullOrEmpty() || !cell._text.isNullOrEmpty() || cell.pseudos != null) return null
        if (cell.properties.any { it.type in LIMITS }) return null
        // Absent: 0. A percentage, em or auto: unknown.
        fun sum(vararg types: String): Double? = types.sumOf { type ->
            val data = cell.properties.lastOrNull { it.type == type }?.data ?: return@sumOf 0.0
            ValueExtractors.extractDp(data)?.value?.toDouble() ?: return null
        }
        val width = sum("Width", "PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth") ?: return null
        val height = sum("Height", "PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth") ?: return null
        return width to height
    }
}
