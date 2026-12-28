package com.styleconverter.runtime.columns

// Wave 60, round 3. The layout half of MulticolLinesDown: the boxes stand below each other as
// one strip, and the fragments say which part of it each column shows. As in the other
// helpers the bridge to the drawing is written while placing only, never while measuring.

import androidx.compose.runtime.MutableState
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

internal object MulticolLinesDownPlacement {

    /** Further than any bullet or long word reaches, px. */
    private const val BESIDE = 4096

    /** No higher than the box allows: Compose sets a child that is too high in the middle of its room, and the first line was cut. */
    fun height(strip: Int, constraints: Constraints): Int = strip.coerceIn(constraints.minHeight, constraints.maxHeight)

    fun MeasureScope.place(flow: MulticolLinesDown.Flow, placeables: List<Placeable>, columns: Int, columnWidth: Int, gap: Int,
                           constraints: Constraints, fragmentsBridge: MutableState<List<FragmentGeometry.Fragment>>): MeasureResult {
        fun line(p: Placeable, at: AlignmentLine) = p[at].takeIf { it != AlignmentLine.Unspecified }
        val plan = MulticolLinesDown.plan(flow.boxes, placeables.map {
            MulticolLinesDown.Measured(it.height, line(it, FirstBaseline), line(it, LastBaseline)) }, columns, density, flow.room)
        // Further columns stand beside the last one, or in the next row under a gap.
        val step = flow.room?.rowGap?.let { plan.height + (it * density).roundToInt() }
        val rows = if (step == null) 1 else (plan.columns.size + columns - 1) / columns
        // Columns of a declared height are that high however little stands in them, and so are the rules between them.
        val declared = flow.room?.takeIf { step == null }?.let { (it.height * density).roundToInt().coerceAtMost(constraints.maxHeight) } ?: 0
        return layout(constraints.maxWidth, height(maxOf(plan.height + (rows - 1) * (step ?: 0), declared), constraints)) {
            fragmentsBridge.value = if (plan.columns.size < 2) emptyList() else plan.columns.mapIndexed { i, part ->
                val row = if (step == null) 0 else i / columns
                val x = (i - row * columns) * (columnWidth + gap)
                val y = row * (step ?: 0)
                // What stands beside a column, the bullet of a list item, is not cut there (css-multicol-1 §8.2).
                FragmentGeometry.Fragment(i, x - BESIDE, y, columnWidth + 2 * BESIDE, part.last - part.first + 1, x, y - part.first)
            }
            placeables.forEachIndexed { i, p -> p.place(0, plan.tops[i]) }
        }
    }
}
