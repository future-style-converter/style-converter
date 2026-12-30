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
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.BordersFacade
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.effects.shadow.ShadowApplier
import com.styleconverter.runtime.effects.shadow.ShadowExtractor
import com.styleconverter.runtime.layout.IntrinsicChannel
import com.styleconverter.runtime.layout.RememberedSizes
import kotlin.math.roundToInt

object TableSpanLayout {

    /** Logged once when a cell's subtree has no max-content width to read. */
    internal const val WIDTH_REFUSAL =
        "CSS 2.1 §17.5.2 column widths — this cell has no intrinsic channel; it counts as an equal share"

    /** The background and the borders of [cell], for a box in the cell's final size. */
    internal fun paint(cell: IRComponent, borders: Boolean = true): Modifier {
        // Wave 60: the corners of a cell cut its ground; a collapsed table has none (css-backgrounds-3 §4.3).
        val corners = if (!borders) null else com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
            .extractRadiusConfig(cell.properties.map { it.type to it.data }).takeIf { it.hasRadius }
        val ground = (if (corners == null) Modifier else com.styleconverter.runtime.borders.radius.BorderRadiusApplier.applyRadius(Modifier, corners))
            .then(TableRowBoxes.paint(cell)).then(shadow(cell))               // the same colour rule as a row's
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
        measurePolicy = RememberedSizes(policy(grid, spacing, layers)),
    )

    /** Where each cell's content is among the nodes. */
    private fun contentPlaces(grid: TableSpanGrid.Grid, layers: List<TableCellLayers.Layer>): List<Int> {
        val at = IntArray(grid.cells.size)
        layers.forEachIndexed { k, (part, i) -> if (part == TableCellLayers.Part.CONTENT) at[i] = k }
        return at.toList()
    }

    private fun policy(grid: TableSpanGrid.Grid, spacing: TableSeparatedTracks.Spacing, layers: List<TableCellLayers.Layer>) =
        TableOwnWidths(grid, spacing, contentPlaces(grid, layers), columns(grid, spacing, layers))

    private fun columns(grid: TableSpanGrid.Grid, spacing: TableSeparatedTracks.Spacing, layers: List<TableCellLayers.Layer>) =
        MeasurePolicy { measurables, constraints ->
        val at = contentPlaces(grid, layers)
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
        val gaps = h * (grid.cols + 1)
        val wanted = TableSpanGrid.columnWidths(grid.copy(tableWidth = null), natural, h).sum()
        val place = if (constraints.hasBoundedWidth) constraints.maxWidth - gaps else Double.MAX_VALUE
        val room = if (place < wanted && place > wanted - 0.5) wanted else place             // that is rounding
        val declared = grid.limits.width(used, minOf(room, wanted) + gaps, constraints.minWidth, constraints.maxWidth)?.minus(gaps)
        // The least widths only count where the texts do not fit: long ones wrap (§17.5.2.2).
        val tight = wanted > minOf(room, declared ?: room) || grid.cells.any { it.percent != null }
        val least = if (!tight) List(natural.size) { 0.0 } else contents.mapIndexed { i, m ->
            TableLeastWidths.of(grid, grid.cells[i], natural[i],
                IntrinsicChannel.probe("TableSpanLayout", WIDTH_REFUSAL) { m.minIntrinsicWidth(Constraints.Infinity) }?.toDouble())
        }
        val widths = if (grid.fixedLayout && declared != null) TableFixedColumns.widths(grid, declared, h, density) else TableFittedColumns.widths(TableFittedColumns.columns(grid, natural, least, h), room, declared)
        val (xs, width) = TableSpanGrid.starts(widths, h)
        // Edges are rounded, not sizes: neighbours then meet without a gap.
        fun left(c: TableSpanGrid.Cell) = xs[c.col].roundToInt()
        fun right(c: TableSpanGrid.Cell) = (c.col + c.colSpan - 1).let { (xs[it] + widths[it]).roundToInt() }
        val placed = contents.mapIndexed { i, m ->
            m.measure(Constraints.fixedWidth(maxOf(0, right(grid.cells[i]) - left(grid.cells[i]))))
        }
        val heights = grid.limits.rows(TableSpanGrid.rowHeights(grid, placed.mapIndexed { i, p ->
            maxOf(p.height.toDouble(), grid.cells[i].leastHeight.dp.toPx().toDouble()) }, v),
            List(grid.rows) { r -> grid.cells.filter { it.row == r }.maxOfOrNull { it.leastHeight } ?: 0.0 }, v, constraints.minHeight)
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
                // Wave 60 (rtl-table-refused): the first column of a right-to-left table is its right one (§17.5).
                p.placeRelative(left(grid.cells[i]), top(grid.cells[i]) + drop)
            }
        }
    }
}
