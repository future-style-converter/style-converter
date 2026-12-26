// Wave 58 lane L4 — the walk behind MulticolBoxFlow.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.EPS
import com.styleconverter.runtime.columns.MulticolBoxFlow.Piece
import com.styleconverter.runtime.columns.MulticolBoxFlow.Refused

/**
 * Lays boxes through columns of the given heights and records the pieces and
 * the numbers that balancing needs. One instance is one walk.
 *
 * A position is (column, y). A box with a declared height ends where that
 * height ends; its children go on from its start on their own, so content that
 * is taller than its parent runs into further columns beside the parent's next
 * sibling (css-break-3 §4.4, "parallel fragmentation flows").
 */
internal class MulticolBoxPass(private val columnWidthPx: Double, private val heightOf: (Int) -> Double) {

    class At(val column: Int, val y: Double)

    /** The part of each column that content may use: less inside a cloned border. */
    class Room(val top: (Int) -> Double, val bottom: (Int) -> Double)

    /** A piece, with x and y counted from its column. */
    class Placed(val column: Int, val piece: Piece)

    var columnsUsed = 0
        private set

    /** The smallest extra column height that would let something more fit. */
    var shortagePx = Double.POSITIVE_INFINITY
        private set

    /** How far down each column is used, and the tallest thing in it that must stay whole. */
    private val runs = HashMap<Int, Double>()
    private val whole = HashMap<Int, Double>()

    val tallestPx: Double get() = runs.values.maxOrNull() ?: 0.0
    fun runsFrom(column: Int): List<Double> = (column until columnsUsed).map { runs[it] ?: 0.0 }
    fun wholeFrom(column: Int): Double = whole.filterKeys { it >= column }.values.maxOrNull() ?: 0.0

    fun run(root: Box): List<Placed> {
        val out = ArrayList<Placed>()
        children(root, At(0, 0.0), 0.0, columnWidthPx, Room({ 0.0 }, heightOf), out)
        return out
    }

    fun reach(column: Int, y: Double) {
        columnsUsed = maxOf(columnsUsed, column + 1)
        runs[column] = maxOf(runs[column] ?: 0.0, y)
    }

    fun lacks(px: Double) {
        if (px > EPS) shortagePx = minOf(shortagePx, px)
    }

    private fun place(box: Box, start: At, x: Double, width: Double, room: Room, out: MutableList<Placed>): At {
        if (box.absolute) {
            // Its containing block lies outside the columns: it is not cut.
            out += Placed(start.column, Piece(box.id, x, start.y, width, box.blockSize, 0.0, box.blockSize))
            return start
        }
        var column = start.column
        var y = start.y
        if (box.breakBefore && (column > 0 || y > 0)) { column++; y = room.top(column) }
        val lead = leadPx(box)
        if (lead > 0) lacks(y + lead - room.bottom(column))
        // No break between a border and the first content behind it, so a
        // border alone at the end of a column moves too.
        val bands = box.top + box.bottom > 0 && !box.avoid && !box.whole && box.inFlow.any { it.blockSize > 0 }
        val fits = y + lead <= room.bottom(column) + if (bands) -EPS else EPS
        if (lead > 0 && !fits && y > room.top(column) + EPS) { column++; y = room.top(column) }
        if (lead > room.bottom(column) - room.top(column) + EPS) throw Refused("a whole box taller than its column")
        whole[column] = maxOf(whole[column] ?: 0.0, lead)
        if (box.whole) {
            reach(column, y + box.blockSize)
            wholePieces(box, x, y, width).forEach { out += Placed(column, it) }
            return At(column, y + box.blockSize)
        }
        box.columns?.let { return MulticolBoxNested(it, room, At(column, y)).place(box, x, width, this, out) }
        val innerX = x + box.left
        val innerWidth = width - box.left - box.right
        val from = At(column, y + box.top)
        // The box paints below its content: its pieces go first, once its end is known.
        val slot = out.size
        val end: At
        val ends: Room
        if (box.clone) {
            val inside = cloned(box, room, Int.MAX_VALUE)
            ends = room
            end = if (box.height == null) children(box, from, innerX, innerWidth, inside, out)
            else advance(from, box.height, inside).also {
                // Behind the last piece there is no cloned border to leave room for.
                children(box, from, innerX, innerWidth, cloned(box, room, it.column), out)
            }
        } else {
            ends = room
            val declared = box.height?.let { advance(from, it, room) }
            val content = children(box, from, innerX, innerWidth, room, out)
            end = declared ?: content
            if (box.bottom > 0 && end.y + box.bottom > room.bottom(end.column) + EPS)
                throw Refused("a column edge in the closing border or padding")
        }
        val last = At(end.column, end.y + box.bottom)
        val spans = (column..last.column).map { c ->
            val top = if (c == column) y else ends.top(c)
            Triple(c, top, (if (c == last.column) last.y else ends.bottom(c)) - top)
        }
        val full = spans.sumOf { it.third }
        var offset = 0.0
        out.addAll(slot, spans.map { (c, top, h) ->
            Placed(c, Piece(box.id, x, top, width, h, if (box.clone) 0.0 else offset, if (box.clone) h else full))
                .also { offset += h }
        })
        if (full > 0) reach(last.column, last.y)
        return last
    }

    /** The room inside a cloned border, whose box ends in [lastColumn]. */
    private fun cloned(box: Box, room: Room, lastColumn: Int) = Room(
        { c -> if (c > lastColumn) room.top(c) else room.top(c) + box.top },
        { c -> if (c >= lastColumn) room.bottom(c) else room.bottom(c) - box.bottom })

    private fun children(
        box: Box, start: At, x: Double, width: Double, room: Room, out: MutableList<Placed>
    ): At {
        var at = start
        repeat(box.lineCount) {
            val over = at.y + box.linePx - room.bottom(at.column)
            lacks(over)
            // A line is never cut (css-break-3 §4.1).
            if (over > EPS && at.y > room.top(at.column) + EPS) at = At(at.column + 1, room.top(at.column + 1))
            at = At(at.column, at.y + box.linePx)
            reach(at.column, at.y)
        }
        for (child in box.children) at = place(child, at, x, child.usedWidth(width), room, out)
        return at
    }

    /** [px] of a box that may be cut anywhere, from [start]. */
    private fun advance(start: At, px: Double, room: Room): At {
        var column = start.column
        var y = start.y
        var left = px
        while (y + left > room.bottom(column) + EPS) {
            left -= maxOf(0.0, room.bottom(column) - y)
            lacks(left)
            column++
            y = room.top(column)
            if (column > MAX_COLUMNS) throw Refused("more than $MAX_COLUMNS columns")
        }
        return At(column, y + left)
    }

    companion object {
        private const val MAX_COLUMNS = 400

        /** What must stay together at the start of [box]. */
        fun leadPx(box: Box): Double = when {
            box.absolute -> 0.0
            box.whole || box.avoid -> box.blockSize
            else -> box.top + (if (box.clone) box.bottom else 0.0) +
                if (box.lineCount > 0) box.linePx else box.inFlow.firstOrNull()?.let(::leadPx) ?: 0.0
        }

        /** [box] and what is in it, uncut, at one place. */
        fun wholePieces(box: Box, x: Double, y: Double, width: Double): List<Piece> {
            val out = arrayListOf(Piece(box.id, x, y, width, box.blockSize, 0.0, box.blockSize))
            var childY = y + box.top
            for (child in box.children) {
                val childWidth = child.usedWidth(width - box.left - box.right)
                out += wholePieces(child, x + box.left, childY, childWidth)
                if (!child.absolute) childY += child.blockSize
            }
            return out
        }
    }
}
