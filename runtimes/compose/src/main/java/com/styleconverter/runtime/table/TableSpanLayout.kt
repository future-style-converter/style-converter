package com.styleconverter.runtime.table

// Wave 57 (lane L11, U6) — the Compose adapter over TableSpanGrid: it measures
// the cells of a table with spans and places them on the shared tracks. Several
// layers per cell: a box with the cell's background and borders in the final
// size, and the cell's content (TableCellContent.contentLayer says why;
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

    /** Logged once when a cell that is one box cannot say how high its content is. */
    private const val HEIGHT_REFUSAL = "CSS 2.1 §17.5.3 row heights: this cell has no intrinsic height; it stays as high as its content"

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
    internal fun Content(
        grid: TableSpanGrid.Grid,
        spacing: TableSeparatedTracks.Spacing,
        modifier: Modifier,
        layers: List<TableCellLayers.Layer> = TableCellLayers.order(grid),
        /** Wave 63: how its sticky parts move, null for a table without one. Its layers are [layers]. */
        sticky: StickyTracks? = null,
        renderCell: @Composable (IRComponent) -> Unit,
    ) = Layout(
        modifier = modifier,
        content = {
            layers.forEachIndexed { k, (part, i) ->
                val cell = grid.cells[i].component
                if (sticky != null) sticky.Layer(k, cell) { moved -> when (part) {
                    TableCellLayers.Part.BOX -> Box(moved.then(paint(sticky.boxed(i, cell), borders = !grid.resolved)))
                    TableCellLayers.Part.CONTENT -> Box(moved, propagateMinConstraints = true) { renderCell(TableCellContent.contentLayer(cell)) }
                    TableCellLayers.Part.LINES -> Box(moved.then(lines(cell)))
                    TableCellLayers.Part.GROUND -> Box(moved.then(sticky.ground(cell)))
                    TableCellLayers.Part.AREA -> Box(moved.then(sticky.page.area(cell)))
                    TableCellLayers.Part.WHOLE -> Box(moved, propagateMinConstraints = true) { renderCell(CellAsOneBox.of(sticky.boxed(i, cell), grid.resolved)) }
                } }
                else when (part) {
                    TableCellLayers.Part.GROUND, TableCellLayers.Part.AREA, TableCellLayers.Part.WHOLE -> Unit                  // only beside sticky parts
                    TableCellLayers.Part.BOX -> Box(paint(cell, borders = !grid.resolved))
                    TableCellLayers.Part.LINES -> Box(lines(cell))
                    // The column's width reaches the content, so its own blocks can fill it.
                    TableCellLayers.Part.CONTENT ->
                        Box(propagateMinConstraints = true) { renderCell(TableCellContent.contentLayer(cell)) }
                }
            }
        },
        measurePolicy = RememberedSizes(policy(grid, spacing, layers, sticky)),
    )

    /** Where each cell's content is among the nodes. */
    private fun contentPlaces(grid: TableSpanGrid.Grid, layers: List<TableCellLayers.Layer>): List<Int> {
        val at = IntArray(grid.cells.size)
        layers.forEachIndexed { k, (part, i) -> if (part == TableCellLayers.Part.CONTENT || part == TableCellLayers.Part.WHOLE) at[i] = k }
        return at.toList()
    }

    private fun policy(grid: TableSpanGrid.Grid, spacing: TableSeparatedTracks.Spacing, layers: List<TableCellLayers.Layer>, sticky: StickyTracks?) =
        TableOwnWidths(grid, spacing, contentPlaces(grid, layers), columns(grid, spacing, layers, sticky))

    private fun columns(grid: TableSpanGrid.Grid, spacing: TableSeparatedTracks.Spacing, layers: List<TableCellLayers.Layer>, sticky: StickyTracks?) =
        MeasurePolicy { measurables, constraints ->
        val at = contentPlaces(grid, layers)
        val contents = at.map { measurables[it] }
        val h = spacing.horizontalPx.dp.toPx().toDouble()
        val v = spacing.verticalPx.dp.toPx().toDouble()
        // An unreadable cell gets an equal share of what is there, never a crash (IntrinsicChannel).
        val share = if (constraints.hasBoundedWidth) constraints.maxWidth / grid.cols else 0
        val isRtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
        // Beside a thicker outer line of another row a cell stands inside its tracks.
        val beside = CollapsedLineShare.outerGaps(grid, isRtl).map { it.first * density to it.second * density }
        val texts = contents.mapIndexed { i, m ->
            (IntrinsicChannel.probe("TableSpanLayout", WIDTH_REFUSAL) { m.maxIntrinsicWidth(Constraints.Infinity) }
                ?: (share * grid.cells[i].colSpan)).toDouble()
        }
        val natural = texts.mapIndexed { i, w -> w + beside[i].first + beside[i].second }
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
            TableLeastWidths.of(grid, grid.cells[i], texts[i],
                IntrinsicChannel.probe("TableSpanLayout", WIDTH_REFUSAL) { m.minIntrinsicWidth(Constraints.Infinity) }?.toDouble()) + beside[i].first + beside[i].second
        }
        // What is shared out is the width of the columns (CollapsedLineShare); then the tracks get their lines back.
        val lines = CollapsedLineShare.of(grid, isRtl).map { it * density }
        val held = lines.sum()
        val columns = if (grid.fixedLayout && declared != null) TableFixedColumns.widths(grid, declared - held, h, density, lines)
            else TableFittedColumns.widths(TableFittedColumns.columns(grid, natural, least, h).mapIndexed { c, want -> CollapsedLineShare.less(want, lines[c]) }, room - held, declared?.minus(held))
        val widths = columns.mapIndexed { c, w -> w + lines[c] }
        val (xs, width) = TableSpanGrid.starts(widths, h)
        // Edges are rounded, not sizes: neighbours then meet without a gap.
        fun left(i: Int) = (xs[grid.cells[i].col] + beside[i].first).roundToInt()
        fun right(i: Int) = grid.cells[i].let { it.col + it.colSpan - 1 }.let { (xs[it] + widths[it] - beside[i].second).roundToInt() }
        val across = contents.indices.map { maxOf(0, right(it) - left(it)) }
        // A cell that is one box gets the height of its row, so it is only asked how high it would be; one that cannot say keeps that of its content.
        val asked = contents.mapIndexed { i, m -> if (layers[at[i]].part != TableCellLayers.Part.WHOLE) null else
            IntrinsicChannel.probe("TableSpanLayout", HEIGHT_REFUSAL) { m.maxIntrinsicHeight(across[i]) } }
        val placed = contents.mapIndexed { i, m -> if (asked[i] != null) null else m.measure(Constraints.fixedWidth(across[i])) }
        val high = contents.indices.map { (asked[it] ?: placed[it]!!.height).toDouble() }
        val floors = TableSpanGrid.floors(grid).map { it.dp.toPx().toDouble() }
        val heights = grid.limits.rows(TableSpanGrid.rowHeights(grid, high.mapIndexed { i, own ->
            maxOf(own, grid.cells[i].leastHeight.dp.toPx().toDouble()) }, v, floors), floors, v, constraints.minHeight)
        val (ys, height) = TableSpanGrid.starts(heights, v)
        fun top(c: TableSpanGrid.Cell) = ys[c.row].roundToInt()
        fun bottom(c: TableSpanGrid.Cell) = (c.row + c.rowSpan - 1).let { (ys[it] + heights[it]).roundToInt() }
        val drops = TableCellLayers.offsets(grid, high, heights, v, 1.dp.toPx().toDouble())
        val tableWidth = constraints.constrainWidth(width.roundToInt())
        // Wave 63: where rows and columns stand, for the sticky boxes; null in a table without one.
        val stands = sticky?.stands(tableWidth, 1.dp.toPx(), layoutDirection) { rows, cols -> androidx.compose.ui.geometry.Rect(
            xs[cols.first].roundToInt().toFloat(), ys[rows.first].roundToInt().toFloat(),
            (xs[cols.last] + widths[cols.last]).roundToInt().toFloat(), (ys[rows.last] + heights[rows.last]).roundToInt().toFloat()) }
        // Every box takes the whole area; a content keeps its own height.
        val views = layers.mapIndexed { k, (part, i) ->
            val c = grid.cells[i]
            if (part == TableCellLayers.Part.CONTENT || part == TableCellLayers.Part.WHOLE && placed[i] != null) placed[i]!!
            else if (part == TableCellLayers.Part.WHOLE) measurables[k].measure(Constraints.fixed(across[i], maxOf(0, bottom(c) - top(c))))
            else if (stands != null) stands.areas[k].let { measurables[k].measure(Constraints.fixed(it.width, it.height)) }
            else measurables[k].measure(Constraints.fixed(across[i], maxOf(0, bottom(c) - top(c))))
        }
        layout(tableWidth, constraints.constrainHeight(height.roundToInt())) {
            views.forEachIndexed { k, p ->                                      // back to front
                val (part, i) = layers[k]
                val isText = part == TableCellLayers.Part.CONTENT || part == TableCellLayers.Part.WHOLE
                val drop = if (isText && placed[i] != null) drops[i].roundToInt() else 0
                if (stands != null) {
                    val at = if (isText) androidx.compose.ui.unit.IntOffset(left(i), top(grid.cells[i]) + drop) else stands.areas[k].topLeft
                    stands.begins(k, at, p.width)
                    return@forEachIndexed p.placeRelative(at)
                }
                // Wave 60 (rtl-table-refused): the first column of a right-to-left table is its right one (§17.5).
                p.placeRelative(left(i), top(grid.cells[i]) + drop)
            }
        }
    }
}
