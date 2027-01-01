package com.styleconverter.runtime.table

// Wave 59 (lane L9) — which ordinary tables need columns: a grid of texts whose widths no
// declaration gives.
//
// Without it every row is laid out alone, cell after cell. The rows then disagree about their
// columns, and a long text takes the whole line from the cells behind it: the two rows of
// "Name | a sentence" stood 800 px apart on a phone. Such a table goes on the tracks of
// TableSpanGrid; one whose cells all declare their size, or hold no text, keeps its path.
//
// Twin of the iOS TableSharedColumns.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

object TableSharedColumns {

    /**
     * Do the columns of [grid] come from the texts in its cells? Not under `table-layout: fixed`, and not with
     * a height the tracks cannot share among the rows (TableOwnLimits.rows takes one in px).
     * A fixed table with a share of its container's width is placed here too: only the layout knows
     * that width, and gives the first row's columns to all rows (TableFixedColumns).
     */
    fun fromText(table: IRComponent, grid: TableSpanGrid.Grid): Boolean =
        table.properties.none { isUnknownHeight(it) || it.type == "TableLayout" && isFixed(it) && !TableFixedColumns.holds(table) } &&
            // Words in a cell with a height of its own stand by its `vertical-align`, which only the tracks do (§17.5.3).
            grid.cells.any { (!it.fixedWidth || it.leastHeight > 0) && (holdsText(it.component) || ShrinkingPictures.widest(it.component) != null) } &&
            // A percentage height counts from the row's, which the tracks do not hand down.
            grid.cells.none { hasPercentHeight(it.component) }

    /** A sticky box in a cell goes as far as the row is high, and only the tracks make a cell as high as its row (wave 63). */
    fun sticks(grid: TableSpanGrid.Grid): Boolean = grid.cells.none { hasPercentHeight(it.component) } && grid.cells.any { sticks(it.component) }

    private fun sticks(c: IRComponent): Boolean =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Position" }?.data)?.uppercase() == "STICKY" || c.children.orEmpty().any(::sticks)

    private fun holdsText(c: IRComponent): Boolean =
        !c._text.isNullOrBlank() || c.children.orEmpty().any(::holdsText)

    private fun hasPercentHeight(c: IRComponent): Boolean =
        c.properties.any { it.type in HEIGHTS && TableSpanGrid.percentage(it) != null } || c.children.orEmpty().any(::hasPercentHeight)

    private fun isUnknownHeight(p: IRProperty): Boolean = p.type in HEIGHTS && !(p.type in SHARED && ValueExtractors.extractDp(p.data) != null)

    private fun isFixed(p: IRProperty): Boolean = ValueExtractors.extractKeyword(p.data)?.uppercase() == "FIXED"

    private val HEIGHTS = setOf("Height", "BlockSize", "MinHeight", "MaxHeight")
    private val SHARED = setOf("Height", "MinHeight")
}
