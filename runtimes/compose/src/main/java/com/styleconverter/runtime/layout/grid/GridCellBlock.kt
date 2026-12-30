package com.styleconverter.runtime.layout.grid

// Wave 61 — css-grid-1 §9: the containing block of a grid item is its grid area. `width: calc(100% - 1em)`,
// `padding: 5%` and `max-width: calc(50% + 5px)` of an item counted from the whole grid.
//
// Only where the columns are known before anything is measured: px, percentages and fr. A column that hangs on
// its content leaves the items the block they had. A plain percentage of a width takes the cell from its constraints.
// The rows the same way; an item in a row as high as its content learns that only the layout knows (LineShare).
// Twins: GridStretchWidth.areas and GridRowAreas on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.layout.grid.GridTrack.Bound

internal object GridCellBlock {

    /** The width of every written column of [grid] inside [room] px; null when one hangs on its content. */
    fun columns(grid: IRComponent, room: Float, gap: Float): List<Float>? {
        val written = GridTrackForms.read(grid.properties.lastOrNull { it.type == "GridTemplateColumns" }?.data) ?: return null
        fun known(b: Bound) = b is Bound.Px || b is Bound.Share
        if (written.repeat != null || written.list.isEmpty() || !written.list.all { known(it.min) && known(it.max) }) return null
        val none = List(written.list.size) { 0f }
        return GridTrackSolver.sizes(written.list, none, none, room, gap, px = 1f, stretch = true)
    }

    /** The height of each of [count] rows; null for one that hangs on its content. [height]: the inner height of the grid. */
    fun rows(grid: IRComponent, count: Int, height: Float?, gap: Float): List<Float?> {
        fun read(type: String) = grid.properties.lastOrNull { it.type == type }?.data?.let(GridTrackForms::read)?.takeIf { it.repeat == null }?.list.orEmpty()
        val written = read("GridTemplateRows")
        val automatic = read("GridAutoRows").ifEmpty { listOf(GridTrack.AUTO) }
        val tracks = List(maxOf(count, written.size)) { written.getOrNull(it) ?: automatic[(it - written.size) % automatic.size] }
        val stretches = ValueExtractors.extractKeyword(grid.properties.lastOrNull { it.type == "AlignContent" }?.data)?.uppercase() in setOf(null, "NORMAL", "STRETCH")
        fun known(b: Bound) = b is Bound.Px || b is Bound.Share && height != null
        fun isKnown(t: GridTrack) = known(t.min) && known(t.max)
        val none = List(tracks.size) { 0f }
        // Every row of a grid with a height, or its only one, which takes all of it (§11.8).
        if (height != null && (tracks.all(::isKnown) || tracks.size == 1 && stretches && tracks[0] == GridTrack.AUTO))
            return GridTrackSolver.sizes(tracks, none, none, height, gap, px = 1f, stretch = true)
        return tracks.map { if (isKnown(it) && it.fr == 0f && it.min == it.max) GridTrackSolver.sizes(listOf(it), listOf(0f), listOf(0f), height, 0f, 1f, false)[0] else null }
    }

    /** The block of every one of [items], by its place in the document. */
    fun blocks(grid: IRComponent, around: ContainingBlock, items: List<GridRenderer.PlacedItem>, columnGap: Float, rowGap: Float, onPage: Boolean): Map<Int, ContainingBlock> {
        val columns = (around.widthPx ?: around.lineWidthPx)?.let { columns(grid, it, columnGap) }
        if (!onPage) return items.associate { it.childIndex to of(around, columns, it, columnGap) }
        val rows = rows(grid, items.maxOfOrNull { it.row + it.rowSpan } ?: 0, around.heightPx, rowGap)
        return items.associate { it.childIndex to of(around, columns, it, columnGap).copy(
            heightPx = tall(rows, it, rowGap), autoHeight = false, heightInLayout = true) }
    }

    private fun tall(rows: List<Float?>, cell: GridRenderer.PlacedItem, gap: Float): Float? {
        val covered = rows.subList(cell.row, minOf(cell.row + cell.rowSpan, rows.size))
        return if (covered.any { it == null }) null else covered.sumOf { it!!.toDouble() }.toFloat() + gap * (covered.size - 1)
    }

    /** [grid], the block the items had, with the width of the area of [cell]. */
    fun of(grid: ContainingBlock, columns: List<Float>?, cell: GridRenderer.PlacedItem, gap: Float): ContainingBlock {
        val covered = cell.col until cell.col + cell.colSpan
        if (columns == null || covered.isEmpty() || covered.last >= columns.size) return grid
        val width = covered.sumOf { columns[it].toDouble() }.toFloat() + gap * (covered.count() - 1)
        return if (grid.widthPx != null) grid.copy(widthPx = width) else grid.copy(lineWidthPx = width)
    }
}
