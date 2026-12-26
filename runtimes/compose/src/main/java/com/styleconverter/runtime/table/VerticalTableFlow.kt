package com.styleconverter.runtime.table

// Wave 57 (lane L6, U4) — a table in a VERTICAL writing mode.
//
// css-tables-3 §2.1 / css-writing-modes-4 §6: rows follow the table's BLOCK
// axis and cells its INLINE axis. In a vertical mode the rows therefore stand
// side by side and the cells of a row run down (or up). TableApplier only knows
// horizontal tables; it laid css-tables/baseline-vertical out sideways, let the
// first cell fill the row, and drew the demo grid lines of its collapsed look.
//
// Same track arithmetic as every other table (TableSeparatedTracks), same row
// and cell boxes (TableRowBoxes, RenderComponent), other axis. The mode is the
// TABLE's: `writing-mode` does not apply to rows (css-writing-modes-4 §3.2).
//
// SwiftUI twin: StyleEngine/table/VerticalTableFlow.swift + TableSeparatedLayout.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.layout.position.CanvasRootHoist
import com.styleconverter.runtime.typography.text.VerticalFlowSides
import kotlin.math.roundToInt

internal object VerticalTableFlow {

    /** Start offsets of children on one axis, inside a box [extent] long. */
    fun offsets(sizes: List<Int>, spacing: Int, band: Int, fromEnd: Boolean, extent: Int): List<Int> {
        // The shared §17.6.1 arithmetic, run from the start side …
        val starts = TableSeparatedTracks.trackOrigins(
            sizes.map(Int::toDouble), spacing.toDouble(), band.toDouble()).map { it.roundToInt() }
        // … and mirrored when that side is the right or the bottom one.
        return if (fromEnd) starts.mapIndexed { i, s -> extent - s - sizes[i] } else starts
    }

    /**
     * What the box of [component] paints itself: [properties] without the border
     * when it is a collapsing vertical table, whose border VerticalTableLines draws.
     * The same instance for everything else.
     */
    fun paintedByTheBox(component: IRComponent, properties: List<IRProperty>): List<IRProperty> {
        if (VerticalTableGrid.keyword(properties, "BorderCollapse") != "COLLAPSE") return properties
        val grid = VerticalTableGrid.of(component, properties)
        return if (grid == null) properties else VerticalTableLines.withoutBorder(properties)
    }

    /**
     * The table box: rows side by side, cells down. [inlineSpacing] separates
     * the cells and [blockSpacing] the rows (CSS 2.1 §17.6.1's two lengths are
     * logical); both frame the table. Negative in the shared-border model,
     * where neighbours overlap and there is no frame.
     */
    @Composable
    fun Table(
        component: IRComponent,
        sides: VerticalFlowSides,
        inlineSpacing: Dp,
        blockSpacing: Dp,
        modifier: Modifier,
    ) {
        val rows = TableRowBoxes.boxed(TableBoxTree.rowsOf(component.children, useUaTagDefaults = true))
        if (rows.isEmpty()) {
            // Nothing to place; the box still paints itself.
            PropertyTracker.logUnhandled("WritingMode", "vertical table without rows")
        }
        // The hoist's ancestor flag for the levels skipped here — the same
        // mirror ComponentRenderer.RenderTableContent keeps.
        val established = CanvasRootHoist.LocalHasPositionedAncestor.current ||
            TableBoxTree.establishesContainingBlock(component)
        // Wave 58 (L6): shared row and column sizes; what follows is the fallback
        // for shapes VerticalTableGrid does not model.
        val grid = VerticalTableGrid.of(component, component.properties)
        if (grid != null) {
            VerticalTableLayout.Content(component, grid, inlineSpacing, blockSpacing, modifier) { cell, content ->
                val positioned = established || TableBoxTree.establishesContainingBlock(grid.rowBoxes[cell.row])
                CompositionLocalProvider(CanvasRootHoist.LocalHasPositionedAncestor provides positioned) {
                    ComponentRenderer.RenderComponent(content)
                }
            }
            return
        }
        Tracks(horizontal = true, sides, blockSpacing, inlineSpacing, modifier) {
            rows.forEach { row ->
                val positioned = established || TableBoxTree.establishesContainingBlock(row)
                // A row paints its background only: in the separated model it
                // has no border, and it never has padding (CSS 2.1 §17.6.1).
                Tracks(horizontal = false, sides, inlineSpacing, null, TableRowBoxes.paint(row)) {
                    row.children.orEmpty().forEach { cell ->
                        CompositionLocalProvider(
                            CanvasRootHoist.LocalHasPositionedAncestor provides positioned
                        ) { ComponentRenderer.RenderComponent(cell) }
                    }
                }
            }
        }
    }

    /**
     * Children in a line along one axis. [crossBand] is null for a row, which
     * sits inside its table's frame and has none of its own.
     */
    @Composable
    private fun Tracks(
        horizontal: Boolean,
        sides: VerticalFlowSides,
        spacing: Dp,
        crossBand: Dp?,
        modifier: Modifier,
        content: @Composable () -> Unit,
    ) = Layout(content = content, modifier = modifier) { measurables, constraints ->
        // Unbounded: a cell takes its own size and never the rest of the line,
        // which is what let the first cell of a row push the others out.
        val placed = measurables.map { it.measure(Constraints()) }
        val gap = spacing.roundToPx()
        // Shared borders have no frame around the table (§17.6.2).
        val along = if (crossBand == null) 0 else gap.coerceAtLeast(0)
        val across = crossBand?.roundToPx()?.coerceAtLeast(0) ?: 0
        val sizes = placed.map { if (horizontal) it.width else it.height }
        val length = TableSeparatedTracks.trackExtent(
            sizes.map(Int::toDouble), gap.toDouble(), along.toDouble()).roundToInt().coerceAtLeast(0)
        val thickness = (placed.maxOfOrNull { if (horizontal) it.height else it.width } ?: 0) + across * 2
        // A declared table size arrives as fixed constraints and wins.
        val width = constraints.constrainWidth(if (horizontal) length else thickness)
        val height = constraints.constrainHeight(if (horizontal) thickness else length)
        val fromEnd = if (horizontal) sides.blockStartRight else sides.inlineStartBottom
        val at = offsets(sizes, gap, along, fromEnd, if (horizontal) width else height)
        layout(width, height) {
            // `place`: left and top are physical here, rtl is already in `at`.
            placed.forEachIndexed { i, p ->
                // A shorter row or narrower cell keeps to its own start side.
                if (horizontal) {
                    p.place(at[i], if (sides.inlineStartBottom) height - across - p.height else across)
                } else {
                    p.place(if (sides.blockStartRight) width - across - p.width else across, at[i])
                }
            }
        }
    }
}
