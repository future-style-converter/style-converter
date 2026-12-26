package com.styleconverter.runtime.table

// Wave 58 (lane L6) — the collapsed borders of a VERTICAL table (CSS 2.1 §17.6.2).
//
// Every grid line has one border, the winner of all boxes that touch it
// (§17.6.2.1), and it lies half on each side of the line: a cell keeps half of
// each of its lines free, the table half of its outer ones. So in css-tables/
// collapsed-border-vertical-rtl-overflow the 40 px lines of one row reach past
// the 2 px lines of the other. A border per cell cannot say that; the lines are
// boxes of their own here, drawn over the backgrounds and under the contents.
//
// SwiftUI twin: StyleEngine/table/VerticalTableLines.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.table.CollapsedBorderConflict.Edge
import com.styleconverter.runtime.table.CollapsedBorderConflict.edge
import com.styleconverter.runtime.table.CollapsedBorderConflict.winner
import com.styleconverter.runtime.typography.text.VerticalFlowSides
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * [rows]`[r][c]` is the line before row r (after the last one for r = count) along
 * column c; [cols]`[r][c]` the line before column c along row r. Null: no border.
 */
internal class VerticalTableLines(private val rows: List<List<Edge?>>, private val cols: List<List<Edge?>>) {

    /** One painted stretch of a line, on the flow axes. */
    data class Segment(
        val edge: Edge, val betweenRows: Boolean,
        val inlineFrom: Double, val inlineTo: Double, val blockFrom: Double, val blockTo: Double,
    )

    /** The table's own frame: half of its widest outer line on each side. */
    val blockStart get() = rows.first().maxOf(::half)
    val blockEnd get() = rows.last().maxOf(::half)
    val inlineStart get() = cols.maxOf { half(it.first()) }
    val inlineEnd get() = cols.maxOf { half(it.last()) }

    /** [cell] with the room its half lines take, as borders that paint nothing. */
    fun inset(cell: VerticalTableGrid.Cell, sides: VerticalFlowSides): IRComponent {
        val s = Sides(sides)
        val r = cell.row; val c = cell.col
        val room = listOf(s.blockStart to rows[r][c], s.blockEnd to rows[r + 1][c],
            s.inlineStart to cols[r][c], s.inlineEnd to cols[r][c + 1])
        return cell.component.copy(properties = withoutBorder(cell.component.properties) +
            room.filter { half(it.second) > 0 }.flatMap { (side, e) ->
                listOf(IRProperty("Border${side}Width", buildJsonObject { put("px", half(e)) }),
                    IRProperty("Border${side}Style", JsonPrimitive("SOLID")),
                    IRProperty("Border${side}Color", CLEAR))
            })
    }

    /** Every line with a border, the weakest first, so that a stronger one covers it where they cross. */
    fun segments(rowTracks: VerticalTableGrid.Tracks, colTracks: VerticalTableGrid.Tracks): List<Segment> {
        val out = mutableListOf<Segment>()
        for (r in rows.indices) for (c in rows[r].indices) {
            val e = rows[r][c]?.takeIf { it.px > 0 } ?: continue
            val line = rowTracks.line(r)
            out += Segment(e, true,
                colTracks.line(c) - reach(e, cols.getOrNull(r - 1)?.get(c), cols.getOrNull(r)?.get(c)),
                colTracks.starts[c] + colTracks.sizes[c] +
                    reach(e, cols.getOrNull(r - 1)?.get(c + 1), cols.getOrNull(r)?.get(c + 1)),
                line - e.px / 2, line + e.px / 2)
        }
        for (r in cols.indices) for (c in cols[r].indices) {
            val e = cols[r][c]?.takeIf { it.px > 0 } ?: continue
            val line = colTracks.line(c)
            out += Segment(e, false, line - e.px / 2, line + e.px / 2,
                rowTracks.starts[r] - reach(e, rows[r].getOrNull(c - 1), rows[r].getOrNull(c)),
                rowTracks.starts[r] + rowTracks.sizes[r] +
                    reach(e, rows[r + 1].getOrNull(c - 1), rows[r + 1].getOrNull(c)))
        }
        return out.sortedBy { it.edge.px }                                      // stable: equals keep their order
    }

    /** How far a stretch goes past a crossing: over it, or back from a wider line. */
    private fun reach(e: Edge, a: Edge?, b: Edge?): Double {
        val widest = maxOf(half(a), half(b))
        return if (widest * 2 > e.px) -widest else widest
    }

    /** The physical names of the flow sides. */
    private class Sides(s: VerticalFlowSides) {
        val blockStart = if (s.blockStartRight) "Right" else "Left"
        val blockEnd = if (s.blockStartRight) "Left" else "Right"
        val inlineStart = if (s.inlineStartBottom) "Bottom" else "Top"
        val inlineEnd = if (s.inlineStartBottom) "Top" else "Bottom"
    }

    companion object {
        private val BORDER = Regex("^Border(Top|Right|Bottom|Left)(Width|Style|Color)$")

        /** `transparent`, in the converter's own shape. */
        private val CLEAR = buildJsonObject {
            putJsonObject("srgb") { put("r", 0); put("g", 0); put("b", 0); put("a", 0) }
            put("original", "transparent")
        }

        private fun half(e: Edge?): Double = (e?.px ?: 0.0) / 2

        fun withoutBorder(properties: List<IRProperty>): List<IRProperty> =
            properties.filterNot { BORDER.matches(it.type) }

        /** The winner of every line. [table] is the table with its used declarations. */
        fun of(grid: VerticalTableGrid.Grid, table: IRComponent): VerticalTableLines {
            val s = Sides(grid.sides)
            // §17.6.2.1 rule 4: cell, row, row group, table; of two alike, the one at the start.
            fun best(vararg edges: Edge?): Edge? = edges.reduce { a, b -> winner(a, b) }
            fun e(c: IRComponent?, side: String) = c?.let { edge(it, side) }
            val last = grid.rows
            val rows = (0..last).map { r ->
                (0 until grid.cols).map { c ->
                    val over = grid.rowBoxes.getOrNull(r - 1); val under = grid.rowBoxes.getOrNull(r)
                    val g = grid.groupOf.getOrNull(r - 1); val h = grid.groupOf.getOrNull(r)
                    best(e(grid.at(r - 1, c)?.component, s.blockEnd), e(grid.at(r, c)?.component, s.blockStart),
                        e(over, s.blockEnd), e(under, s.blockStart),
                        e(g.takeIf { it !== h }, s.blockEnd), e(h.takeIf { it !== g }, s.blockStart),
                        e(table.takeIf { r == 0 }, s.blockStart), e(table.takeIf { r == last }, s.blockEnd))
                }
            }
            val cols = (0 until last).map { r ->
                (0..grid.cols).map { c ->
                    val first = c == 0; val end = c == grid.cols
                    val outer = listOf(grid.rowBoxes[r], grid.groupOf[r], table)
                    best(e(grid.at(r, c - 1)?.component, s.inlineEnd), e(grid.at(r, c)?.component, s.inlineStart),
                        *outer.map { b -> if (first) e(b, s.inlineStart) else null }.toTypedArray(),
                        *outer.map { b -> if (end) e(b, s.inlineEnd) else null }.toTypedArray())
                }
            }
            return VerticalTableLines(rows, cols)
        }
    }
}
