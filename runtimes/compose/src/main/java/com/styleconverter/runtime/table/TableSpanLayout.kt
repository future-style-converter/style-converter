package com.styleconverter.runtime.table

// Wave 57 (lane L11, U6) — the Compose adapter over TableSpanGrid: it measures
// the cells of a table with spans and places them on the shared tracks. Two
// layers per cell: a box with the cell's background and borders in the final
// size, and the cell's content above it (TableSpanGrid.contentLayer says why).
// Twin of the iOS TableSpanLayout.swift.

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.BordersFacade
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.IntrinsicChannel
import kotlin.math.roundToInt

object TableSpanLayout {

    /** Logged once when a cell's subtree has no max-content width to read. */
    internal const val WIDTH_REFUSAL =
        "CSS 2.1 §17.5.2 column widths — this cell has no intrinsic channel; it counts as an equal share"

    /** The background and the borders of [cell], for a box in the cell's final size. */
    internal fun paint(cell: IRComponent): Modifier = BordersFacade.apply(
        TableRowBoxes.paint(cell),                                              // the same colour rule as a row's
        BordersFacade.extractConfig(cell.properties.map { it.type to it.data }, wptCaptureMode = true),
    )

    /** The table grid: [renderCell] draws one cell's content. */
    @Composable
    fun Content(
        grid: TableSpanGrid.Grid,
        spacing: TableSeparatedTracks.Spacing,
        modifier: Modifier,
        renderCell: @Composable (IRComponent) -> Unit,
    ) = Layout(
        modifier = modifier,
        content = {
            grid.cells.forEach { Box(paint(it.component)) }                     // first, so the content is above
            grid.cells.forEach {
                // The column's width reaches the content, so its own blocks can fill it.
                Box(propagateMinConstraints = true) { renderCell(TableSpanGrid.contentLayer(it.component)) }
            }
        },
    ) { measurables, constraints ->
        val n = grid.cells.size
        val frames = measurables.take(n)
        val contents = measurables.drop(n)
        val h = spacing.horizontalPx.dp.toPx().toDouble()
        val v = spacing.verticalPx.dp.toPx().toDouble()
        // An unreadable cell gets an equal share of what is there, never a crash (IntrinsicChannel).
        val share = if (constraints.hasBoundedWidth) constraints.maxWidth / grid.cols else 0
        val natural = contents.mapIndexed { i, m ->
            (IntrinsicChannel.probe("TableSpanLayout", WIDTH_REFUSAL) { m.maxIntrinsicWidth(Constraints.Infinity) }
                ?: (share * grid.cells[i].colSpan)).toDouble()
        }
        val inPx = grid.copy(tableWidth = grid.tableWidth?.dp?.toPx()?.toDouble())
        val widths = TableSpanGrid.columnWidths(inPx, natural, h)
        val (xs, width) = TableSpanGrid.starts(widths, h)
        // Edges are rounded, not sizes: neighbours then meet without a gap.
        fun left(c: TableSpanGrid.Cell) = xs[c.col].roundToInt()
        fun right(c: TableSpanGrid.Cell) = (c.col + c.colSpan - 1).let { (xs[it] + widths[it]).roundToInt() }
        val placed = contents.mapIndexed { i, m ->
            m.measure(Constraints.fixedWidth(maxOf(0, right(grid.cells[i]) - left(grid.cells[i]))))
        }
        val heights = TableSpanGrid.rowHeights(grid, placed.map { it.height.toDouble() }, v)
        val (ys, height) = TableSpanGrid.starts(heights, v)
        fun top(c: TableSpanGrid.Cell) = ys[c.row].roundToInt()
        fun bottom(c: TableSpanGrid.Cell) = (c.row + c.rowSpan - 1).let { (ys[it] + heights[it]).roundToInt() }
        val boxes = frames.mapIndexed { i, m ->
            val c = grid.cells[i]
            m.measure(Constraints.fixed(maxOf(0, right(c) - left(c)), maxOf(0, bottom(c) - top(c))))
        }
        layout(constraints.constrainWidth(width.roundToInt()), constraints.constrainHeight(height.roundToInt())) {
            boxes.forEachIndexed { i, p -> p.place(left(grid.cells[i]), top(grid.cells[i])) }
            placed.forEachIndexed { i, p -> p.place(left(grid.cells[i]), top(grid.cells[i])) }
        }
    }
}
