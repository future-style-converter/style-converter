// Wave 58 lane L4 — columns in a column, for MulticolBoxFlow.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.EPS
import com.styleconverter.runtime.columns.MulticolBoxFlow.Inner
import com.styleconverter.runtime.columns.MulticolBoxFlow.Piece
import com.styleconverter.runtime.columns.MulticolBoxPass.At
import com.styleconverter.runtime.columns.MulticolBoxPass.Placed
import com.styleconverter.runtime.columns.MulticolBoxPass.Room

/**
 * css-multicol-1 §2 and css-multicol-2 (rows): the inner columns end where the
 * outer column ends and go on in the next one. MulticolBoxGate lists what is
 * admitted; there the places are Chrome's on 3694 random pages. SwiftUI twin:
 * MulticolBoxNested.swift, same test rows.
 */
internal class MulticolBoxNested(private val inner: Inner, private val room: Room, start: At) {

    /** [left] is what a row still owes when its column ended. */
    private class Row(val at: At, val height: Double, val left: Double)

    private val rows = ArrayList<Row>()

    init { add(start) }

    private fun add(at: At) {
        val most = room.bottom(at.column) - at.y
        val wanted = rows.lastOrNull()?.left?.takeIf { it > EPS } ?: inner.rowHeightPx
        rows += if (wanted == null) Row(at, most, 0.0) else Row(at, minOf(wanted, most), maxOf(0.0, wanted - most))
    }

    private fun row(index: Int): Row {
        while (rows.size <= index) {
            val last = rows.last()
            val next = At(last.at.column + 1, room.top(last.at.column + 1))
            if (inner.rowHeightPx == null || last.left > EPS) { add(next); continue }
            // A further row that does not fit moves whole; only the first one is cut.
            val y = last.at.y + last.height + inner.rowGapPx
            add(if (y + inner.rowHeightPx <= room.bottom(last.at.column) + EPS) At(last.at.column, y) else next)
        }
        return rows[index]
    }

    /** Every outer column the container [box] reaches holds rows of its own columns; returns its end. */
    fun place(box: Box, x: Double, width: Double, outer: MulticolBoxPass, out: MutableList<Placed>): At {
        val start = rows[0].at
        val columnWidth = (width - (inner.count - 1) * inner.gapPx) / inner.count
        val content = box.copy(columns = null)
        val heights = MulticolBoxFlow.rowHeights(content, inner.count, columnWidth, wraps = true,
            balance = !inner.fillAuto, balanceOpen = true) { row(it).height }
        val last = heights.lastIndex
        val pass = MulticolBoxPass(columnWidth) { heights[minOf(it / inner.count, last)] }
        val placed = pass.run(content)
        outer.lacks(pass.shortagePx)
        // Unbalanced columns of `auto` height are as high as their content.
        val auto = if (!inner.fillAuto) heights[last]
            else placed.filter { it.column / inner.count == last }.maxOfOrNull { it.piece.y + it.piece.height } ?: 0.0
        val end = row(last).let { At(it.at.column, it.at.y + if (inner.rowHeightPx == null) auto else it.height) }
        val spans = (start.column..end.column).map { c ->
            val top = if (c == start.column) start.y else room.top(c)
            Triple(c, top, (if (c == end.column) end.y else room.bottom(c)) - top)
        }
        val full = spans.sumOf { it.third }
        var offset = 0.0
        for ((column, top, height) in spans) {
            outer.reach(column, top + height)
            out += Placed(column, Piece(box.id, x, top, width, height, offset, full))
            offset += height
        }
        for (p in placed) {
            val at = row(p.column / inner.count).at
            val slot = p.column % inner.count
            out += Placed(at.column, p.piece.copy(
                x = p.piece.x + x + slot * (columnWidth + inner.gapPx), y = p.piece.y + at.y))
        }
        return end
    }
}
