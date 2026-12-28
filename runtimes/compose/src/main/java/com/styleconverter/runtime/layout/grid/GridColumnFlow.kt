package com.styleconverter.runtime.layout.grid

// Wave 60, round 8 — `grid-auto-flow: column` (css-grid-1 §8.5): the items fill each column down to the last written
// row, then begin the next. The placement is that of `row` with the two axes exchanged.
// Twin: GridColumnFlow.swift on SwiftUI.

import com.styleconverter.runtime.core.placement.GridClaims
import com.styleconverter.runtime.layout.grid.GridRenderer.GridAutoFlow
import com.styleconverter.runtime.layout.grid.GridRenderer.GridPlacementSpec
import com.styleconverter.runtime.layout.grid.GridRenderer.PlacedItem

internal object GridColumnFlow {

    fun flows(flow: GridAutoFlow): Boolean = flow == GridAutoFlow.COLUMN || flow == GridAutoFlow.COLUMN_DENSE

    private fun turned(s: GridPlacementSpec) = GridPlacementSpec(s.rowStart, s.rowEnd, s.colStart, s.colEnd, s.rowSpanReq, s.colSpanReq)

    /** Where the items stand on a grid of [writtenRows] rows; one that asks for more rows adds them. */
    fun place(specs: List<GridPlacementSpec>, writtenRows: Int, dense: Boolean): List<PlacedItem> {
        val across = specs.map(::turned)
        return GridRenderer.placeItems(across, GridRenderer.columnsFor(across, maxOf(1, writtenRows)), dense)
            .map { PlacedItem(it.childIndex, row = it.col, col = it.row, colSpan = it.rowSpan, rowSpan = it.colSpan) }
    }

    /** The columns the items need beside the [written] ones. */
    fun columns(claims: List<GridClaims>, written: Int, writtenRows: Int, areas: Map<String, GridRenderer.AreaRect>, dense: Boolean): Int =
        maxOf(1, written, place(claims.map { GridRenderer.resolvePlacementSpec(it, maxOf(1, written), writtenRows, areas) }, writtenRows, dense)
            .maxOfOrNull { it.col + it.colSpan } ?: 1)
}
