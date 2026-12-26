package com.styleconverter.runtime.table

// Wave 57 (lane L11, U6) — the Compose adapter over TableSpanGrid: it measures
// the cells of a table with spans and places them on the shared tracks. Several
// layers per cell: a box with the cell's background and borders in the final
// size, and the cell's content (TableSpanGrid.contentLayer says why;
// TableCellLayers has the order).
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
import com.styleconverter.runtime.effects.shadow.ShadowApplier
import com.styleconverter.runtime.effects.shadow.ShadowExtractor
import com.styleconverter.runtime.layout.IntrinsicChannel
import kotlin.math.roundToInt

object TableSpanLayout {

    /** Logged once when a cell's subtree has no max-content width to read. */
    internal const val WIDTH_REFUSAL =
        "CSS 2.1 §17.5.2 column widths — this cell has no intrinsic channel; it counts as an equal share"

    /** The background and the borders of [cell], for a box in the cell's final size. */
    internal fun paint(cell: IRComponent, borders: Boolean = true): Modifier {
        val ground = TableRowBoxes.paint(cell).then(shadow(cell))               // the same colour rule as a row's
        return if (borders) ground.then(lines(cell)) else ground
    }

    /** The borders of [cell]. */
    private fun lines(cell: IRComponent): Modifier = BordersFacade.apply(
        Modifier, BordersFacade.extractConfig(cell.properties.map { it.type to it.data }, wptCaptureMode = true))

    /** The box shadow of [cell]; an inset one starts at the padding edge. */
    private fun shadow(cell: IRComponent): Modifier {
        val pairs = cell.properties.map { it.type to it.data }
        val config = ShadowExtractor.extractShadowConfig(pairs)
        if (!config.hasShadow) return Modifier
        return ShadowApplier.applyShadow(Modifier, config.withBorderBands(
            BordersFacade.extractConfig(pairs, wptCaptureMode = true).sides))
    }

    /** The table grid: [renderCell] draws one cell's content. */
    @Composable
    fun Content(
        grid: TableSpanGrid.Grid,
        spacing: TableSeparatedTracks.Spacing,
        modifier: Modifier,
        layers: List<TableCellLayers.Layer> = TableCellLayers.order(grid),
        renderCell: @Composable (IRComponent) -> Unit,
    ) = Layout(
        modifier = modifier,
        content = {
            layers.forEach { (part, i) ->
                val cell = grid.cells[i].component
                when (part) {
                    TableCellLayers.Part.BOX -> Box(paint(cell, borders = !grid.resolved))
                    TableCellLayers.Part.LINES -> Box(lines(cell))
                    // The column's width reaches the content, so its own blocks can fill it.
                    TableCellLayers.Part.CONTENT ->
                        Box(propagateMinConstraints = true) { renderCell(TableSpanGrid.contentLayer(cell)) }
                }
            }
        },
    ) { measurables, constraints ->
        val at = IntArray(grid.cells.size)                                      // where each cell's content is
        layers.forEachIndexed { k, (part, i) -> if (part == TableCellLayers.Part.CONTENT) at[i] = k }
        val contents = at.map { measurables[it] }
        val h = spacing.horizontalPx.dp.toPx().toDouble()
        val v = spacing.verticalPx.dp.toPx().toDouble()
        // An unreadable cell gets an equal share of what is there, never a crash (IntrinsicChannel).
        val share = if (constraints.hasBoundedWidth) constraints.maxWidth / grid.cols else 0
        val natural = contents.mapIndexed { i, m ->
            (IntrinsicChannel.probe("TableSpanLayout", WIDTH_REFUSAL) { m.maxIntrinsicWidth(Constraints.Infinity) }
                ?: (share * grid.cells[i].colSpan)).toDouble()
        }
        // `width: 100%`: the table's own modifier has turned it into constraints.
        val used = if (grid.fills && constraints.hasBoundedWidth) constraints.maxWidth.toDouble() else grid.tableWidth?.dp?.toPx()?.toDouble()
        val inPx = grid.copy(tableWidth = used)
        val wanted = TableSpanGrid.columnWidths(inPx, natural, h)
        // Too wide for its place: long texts wrap (§17.5.2.2). Half a pixel is rounding.
        val widths = if (!constraints.hasBoundedWidth || TableSpanGrid.starts(wanted, h).second <= constraints.maxWidth + 0.5) wanted
        else TableSpanGrid.fitted(grid, wanted, contents.mapIndexed { i, m ->
            // Text that cannot wrap is drawn at its full width: in a narrower column it would lie over the next cell.
            if (TableSpanGrid.unbreakable(grid, grid.cells[i])) return@mapIndexed natural[i]
            val least = IntrinsicChannel.probe("TableSpanLayout", WIDTH_REFUSAL) { m.minIntrinsicWidth(Constraints.Infinity) }
                ?: return@mapIndexed natural[i]
            // An equal share is the floor: the least width of a wrapping text is about one letter here.
            maxOf(least.toDouble(), minOf(natural[i], share.toDouble() * grid.cells[i].colSpan))
        }, constraints.maxWidth.toDouble(), h)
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
        val drops = TableCellLayers.offsets(grid, placed.map { it.height.toDouble() }, heights, v, 1.dp.toPx().toDouble())
        // Every box takes the whole area; a content keeps its own height.
        val views = layers.mapIndexed { k, (part, i) ->
            val c = grid.cells[i]
            if (part == TableCellLayers.Part.CONTENT) placed[i]
            else measurables[k].measure(Constraints.fixed(maxOf(0, right(c) - left(c)), maxOf(0, bottom(c) - top(c))))
        }
        layout(constraints.constrainWidth(width.roundToInt()), constraints.constrainHeight(height.roundToInt())) {
            views.forEachIndexed { k, p ->                                      // back to front
                val (part, i) = layers[k]
                val drop = if (part == TableCellLayers.Part.CONTENT) drops[i].roundToInt() else 0
                p.place(left(grid.cells[i]), top(grid.cells[i]) + drop)
            }
        }
    }
}
