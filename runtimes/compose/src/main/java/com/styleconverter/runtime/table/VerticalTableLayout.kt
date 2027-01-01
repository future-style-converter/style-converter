package com.styleconverter.runtime.table

// Wave 58 (lane L6) — the Compose adapter over VerticalTableGrid and
// VerticalTableLines: it measures the cells of a vertical table once, gives every
// row and column one size, and places three layers — the backgrounds and own
// borders in the size of the slot, the collapsed lines, the contents
// (TableSpanLayout says why a cell's paint and its content are apart).
//
// SwiftUI twin: StyleEngine/table/VerticalTableLayout.swift.

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.roundToInt

internal object VerticalTableLayout {

    /** What one cell paints: its boxes in the size of the slot, and its content. */
    class Layers(val boxes: List<IRComponent>, val content: IRComponent)

    /** Paint a bare box in the slot's size cannot repeat: such a cell keeps it on its content. */
    private val WHOLE = setOf("BackgroundClip", "BackgroundImage", "BoxShadow", "Opacity", "Filter", "Transform")

    fun layers(cell: VerticalTableGrid.Cell, lines: VerticalTableLines?, grid: VerticalTableGrid.Grid): Layers {
        val own = lines?.inset(cell, grid.sides) ?: cell.component
        if (own.properties.any { it.type in WHOLE || it.type.endsWith("Radius") }) return Layers(cell.behind.map(::background), own)
        // Collapsed borders are the lines' work; the inset ones only keep room.
        val box = if (lines == null) own
            else own.copy(properties = VerticalTableLines.withoutBorder(own.properties))
        return Layers(cell.behind.map(::background) + box, TableCellContent.contentLayer(own, tracksKnowHeights = false))
    }

    /** A row or column box paints a background only; its border is a matter of the lines, or of nobody (§17.6.1). */
    private fun background(track: IRComponent) =
        track.copy(properties = track.properties.filter { it.type == "BackgroundColor" || it.type == "Color" })

    /** One line as a box with a single border: [side] is Left for a standing line, Top for a lying one. */
    private fun lineBox(table: IRComponent, s: VerticalTableLines.Segment): IRComponent {
        val side = if (s.betweenRows) "Left" else "Top"
        return table.copy(children = null, properties = listOfNotNull(
            table.properties.lastOrNull { it.type == "Color" },                 // a border without a colour takes it
            IRProperty("Border${side}Width", buildJsonObject { put("px", s.edge.px) }),
            IRProperty("Border${side}Style", JsonPrimitive(s.edge.style)),
            s.edge.color?.let { IRProperty("Border${side}Color", it) }))
    }

    @Composable
    fun Content(
        table: IRComponent, grid: VerticalTableGrid.Grid, inlineSpacing: Dp, blockSpacing: Dp,
        modifier: Modifier, renderCell: @Composable (VerticalTableGrid.Cell, IRComponent) -> Unit,
    ) {
        val lines = if (grid.collapsed) VerticalTableLines.of(grid, table) else null
        val layers = grid.cells.map { layers(it, lines, grid) }
        // The painted stretches do not depend on sizes, only their places do.
        val none = VerticalTableGrid.Tracks(List(grid.rows) { 0.0 }, List(grid.rows) { 0.0 }, 0.0)
        val noneAcross = VerticalTableGrid.Tracks(List(grid.cols) { 0.0 }, List(grid.cols) { 0.0 }, 0.0)
        val painted = lines?.segments(none, noneAcross).orEmpty()
        Layout(modifier = modifier, content = {
            layers.forEach { l -> l.boxes.forEach { Box(TableSpanLayout.paint(it)) } }
            painted.forEach { Box(TableSpanLayout.paint(lineBox(table, it))) }
            grid.cells.forEachIndexed { i, cell -> Box { renderCell(cell, layers[i].content) } }
        }) { measurables, constraints ->
            val px = 1.dp.toPx().toDouble()
            val boxCount = layers.sumOf { it.boxes.size }
            // Unbounded: a cell takes its own size, never the rest of the line.
            val contents = measurables.drop(boxCount + painted.size).map { it.measure(Constraints()) }
            val gapInline = if (lines == null) inlineSpacing.toPx() / px else 0.0
            val gapBlock = if (lines == null) blockSpacing.toPx() / px else 0.0
            val rows = VerticalTableGrid.tracks(grid.rows, contents.map { it.width / px }, grid.cells.map { it.row },
                grid.rowMin, lines?.blockStart ?: gapBlock, gapBlock, lines?.blockEnd ?: gapBlock)
            val cols = VerticalTableGrid.tracks(grid.cols, contents.map { it.height / px }, grid.cells.map { it.col },
                emptyList(), lines?.inlineStart ?: gapInline, gapInline, lines?.inlineEnd ?: gapInline)
            // A declared table size arrives as fixed constraints and wins.
            val width = constraints.constrainWidth((rows.extent * px).roundToInt())
            val height = constraints.constrainHeight((cols.extent * px).roundToInt())
            // Edges are rounded, not sizes: neighbours then meet without a gap.
            fun x(from: Double, to: Double): IntRange {
                val a = (from * px).roundToInt(); val b = (to * px).roundToInt()
                return if (grid.sides.blockStartRight) (width - b)..(width - a) else a..b
            }
            fun y(from: Double, to: Double): IntRange {
                val a = (from * px).roundToInt(); val b = (to * px).roundToInt()
                return if (grid.sides.inlineStartBottom) (height - b)..(height - a) else a..b
            }
            fun size(r: IntRange) = (r.last - r.first).coerceAtLeast(0)
            val areas = grid.cells.map { c ->
                x(rows.starts[c.row], rows.starts[c.row] + rows.sizes[c.row]) to
                    y(cols.starts[c.col], cols.starts[c.col] + cols.sizes[c.col])
            }
            val at = areas.flatMapIndexed { i, a -> List(layers[i].boxes.size) { a } } +
                lines?.segments(rows, cols).orEmpty().map { s -> x(s.blockFrom, s.blockTo) to y(s.inlineFrom, s.inlineTo) }
            val boxes = at.mapIndexed { i, (h, v) -> measurables[i].measure(Constraints.fixed(size(h), size(v))) }
            layout(width, height) {
                // `place`: left and top are physical here, rtl is already in the ranges.
                boxes.forEachIndexed { i, p -> p.place(at[i].first.first, at[i].second.first) }
                contents.forEachIndexed { i, p ->
                    val (h, v) = areas[i]
                    val slack = ((size(h) - p.width) * grid.cells[i].align).roundToInt()
                    p.place(
                        if (grid.sides.blockStartRight) h.last - slack - p.width else h.first + slack,
                        if (grid.sides.inlineStartBottom) v.last - p.height else v.first)
                }
            }
        }
    }
}
