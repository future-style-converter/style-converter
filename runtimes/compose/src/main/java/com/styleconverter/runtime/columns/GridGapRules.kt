package com.styleconverter.runtime.columns

// Wave 60, round 8 — the lines in the gaps of a GRID (css-gaps-1): the flex hook (GapDecorationHook) reads the
// boxes of the items, a grid knows its tracks. One rule stands in the middle of every gap between two tracks and
// runs along the whole grid. `rule-break: normal` cuts it only where an item spans over the gap; `intersection`
// also at every crossing gap. Insets, styles and the paint order are those of the flex rules.
// Twin: GridGapRules.swift on SwiftUI.

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.grid.GridRenderer.PlacedItem

internal class GridGapRules private constructor(private val config: GapDecorationConfig) {

    /** The tracks of the last layout, in px from the start of the content box. */
    private class Tracks(val columns: List<GapInterval>, val rows: List<GapInterval>, val cells: List<PlacedItem>, val rtl: Boolean)

    private val tracks = mutableStateOf<Tracks?>(null)

    fun report(columns: List<GapInterval>, rows: List<GapInterval>, cells: List<PlacedItem>, rtl: Boolean) {
        tracks.value = Tracks(columns, rows, cells, rtl)
    }

    /** Paints under the items, as the flex rules do. */
    val modifier: Modifier = Modifier.drawBehind {
        val now = tracks.value ?: return@drawBehind
        val scaled = scaleToPixels(config, this)
        val drawn = segments(scaled, now.columns, now.rows, now.cells).map {
            if (now.rtl) GapSegment(GapRect(size.width - it.rect.right, it.rect.top, size.width - it.rect.left, it.rect.bottom), it.axis) else it }
        GapDecorationPainter.paint(this, drawn, scaled)
    }

    companion object {
        /** The rules of [component], or null when it has none that paint. */
        fun of(component: IRComponent): GridGapRules? {
            if (component.properties.none { it.type.endsWith("RuleStyle") }) return null
            return GapDecorationExtractor.extract(component.properties.map { it.type to it.data }).takeIf { it.active }?.let(::GridGapRules)
        }

        /** The rules in paint order (`rule-overlap`). */
        fun segments(config: GapDecorationConfig, columns: List<GapInterval>, rows: List<GapInterval>, cells: List<PlacedItem>): List<GapSegment> {
            val down = family(config.column, GapAxis.COLUMN, columns, rows) { i -> cells.filter { it.col <= i && it.col + it.colSpan > i + 1 }.map { it.row until it.row + it.rowSpan } }
            val across = family(config.row, GapAxis.ROW, rows, columns) { i -> cells.filter { it.row <= i && it.row + it.rowSpan > i + 1 }.map { it.col until it.col + it.colSpan } }
            return if (config.overlap == GapRuleOverlap.ROW_OVER_COLUMN) down + across else across + down
        }

        /** The rules between [tracks], along the [crossing] ones; [covered]: the crossing tracks an item covers over gap i. */
        private fun family(spec: GapRuleSpec, axis: GapAxis, tracks: List<GapInterval>, crossing: List<GapInterval>, covered: (Int) -> List<IntRange>): List<GapSegment> {
            if (!spec.paints || tracks.size < 2 || crossing.isEmpty()) return emptyList()
            val span = GapInterval(crossing.first().start, crossing.last().end)
            val gaps = crossing.zipWithNext { a, b -> GapInterval(a.end, b.start) }
            return (0 until tracks.size - 1).flatMap { i ->
                val gap = GapInterval(tracks[i].end, tracks[i + 1].start)
                if (!gap.isPositionable) return@flatMap emptyList()
                // An item over the gap takes its own tracks and the gaps beside them: the rule ends at the crossing line.
                val under = covered(i).filter { it.first < crossing.size }.map { r ->
                    val last = minOf(r.last, crossing.lastIndex)
                    GapInterval(if (r.first == 0) span.start else crossing[r.first - 1].end, if (last == crossing.lastIndex) span.end else crossing[last + 1].start) }
                val cuts = GapIntervals.union(under + if (spec.breakMode == GapRuleBreak.INTERSECTION) gaps else emptyList())
                val band = GapIntervals.band(gap, spec.effectiveWidthPx)
                GapIntervals.subtract(span, cuts).mapNotNull { piece ->
                    val before = if (piece.start > span.start) gaps.firstOrNull { it.end == piece.start } else null
                    val after = if (piece.end < span.end) gaps.firstOrNull { it.start == piece.end } else null
                    spec.insetPiece(piece, before?.let { it.end - it.start }, after?.let { it.end - it.start })?.let { len ->
                        GapSegment(if (axis == GapAxis.COLUMN) GapIntervals.rect(band, len) else GapIntervals.rect(len, band), axis) }
                }
            }
        }
    }
}
