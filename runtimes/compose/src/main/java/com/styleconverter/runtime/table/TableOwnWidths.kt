package com.styleconverter.runtime.table

// ── Wave 60 — how wide and how slim a table can be ───────────────────────
//
// CSS 2.1 §17.5.2.2: the least width of a table is the sum of the least widths of its
// columns, its widest the sum of their one-line widths. The layout of the table had no
// answer of its own, so Compose measured it without a limit and gave the widest for
// both. A table with a picture of 600px inside the cell of another table then held that
// cell at 600px on a screen of 390 (a newsletter is tables in tables).

import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.layout.IntrinsicChannel
import kotlin.math.roundToInt

/** [layout] with its own answers for the two widths; [contents] are the places of the cells' contents. */
internal class TableOwnWidths(
    private val grid: TableSpanGrid.Grid,
    private val spacing: TableSeparatedTracks.Spacing,
    private val contents: List<Int>,
    private val layout: MeasurePolicy,
) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult =
        with(layout) { measure(measurables, constraints) }

    private fun IntrinsicMeasureScope.width(measurables: List<IntrinsicMeasurable>, least: Boolean): Int? {
        val gaps = spacing.horizontalPx.dp.toPx().toDouble()
        val cells = contents.map { measurables[it] }
        fun ask(question: () -> Int): Double? =
            IntrinsicChannel.probe("TableOwnWidths", TableSpanLayout.WIDTH_REFUSAL, question)?.toDouble()
        val beside = CollapsedLineShare.outerGaps(grid, layoutDirection == LayoutDirection.Rtl).map { (it.first + it.second) * density }
        val texts = cells.map { m -> ask { m.maxIntrinsicWidth(Constraints.Infinity) } ?: return null }
        val natural = texts.mapIndexed { i, w -> w + beside[i] }
        val small = cells.mapIndexed { i, m ->
            if (!least) 0.0 else TableLeastWidths.of(grid, grid.cells[i], texts[i], ask { m.minIntrinsicWidth(Constraints.Infinity) }) + beside[i]
        }
        val sum = TableFittedColumns.columns(grid, natural, small, gaps).sumOf { if (least) it.least else maxOf(it.least, it.line) } +
            gaps * (grid.cols + 1)
        return maxOf(sum, grid.tableWidth?.dp?.toPx()?.toDouble() ?: 0.0).roundToInt()
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        width(measurables, least = true) ?: with(layout) { minIntrinsicWidth(measurables, height) }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        width(measurables, least = false) ?: with(layout) { maxIntrinsicWidth(measurables, height) }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        with(layout) { minIntrinsicHeight(measurables, width) }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        with(layout) { maxIntrinsicHeight(measurables, width) }
}
