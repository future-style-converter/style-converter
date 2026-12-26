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

    /**
     * What a box may do when its start does not fit: move to the next column;
     * be cut, and only a `whole` box moves; or stay in any case.
     */
    enum class Hold { FREE, CUT, STAY }

    var columnsUsed = 0
        private set

    /** The smallest extra column height that would let something more fit. */
    var shortagePx = Double.POSITIVE_INFINITY
        private set

    /** How far down each column is used, and the tallest thing in it that must stay whole. */
    private val runs = HashMap<Int, Double>()
    private val whole = HashMap<Int, Double>()

    /** The containing blocks around the box being placed, and what waits for them. */
    private val frames = ArrayList<MulticolBoxFrame>()

    /**
     * The bottom of an uncuttable box that is taller than its column: the
     * boxes around it are not cut above that (Chrome's rule).
     */
    private var stretched = HashMap<Int, Double>()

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

    /**
     * No break is allowed between a box and its first child, so what holds the
     * box holds the first boxes in it.
     */
    fun place(
        box: Box, start: At, x: Double, width: Double, room: Room, out: MutableList<Placed>, hold: Hold = Hold.FREE
    ): At {
        if (box.absolute) {
            // Its containing block lies outside the columns: it is not cut.
            out += Placed(start.column, Piece(box.id, x, start.y, width, box.blockSize, 0.0, box.blockSize))
            return start
        }
        var column = start.column
        var y = start.y
        if (box.breakBefore && (column > 0 || y > 0)) { column++; y = room.top(column) }
        // At the column's end, or behind an uncuttable box that ran out of it.
        val isPast = if (hold == Hold.CUT) y >= room.bottom(column) - EPS
            else hold == Hold.FREE && y > room.bottom(column) + EPS
        if (isPast && y > room.top(column) + EPS) { column++; y = room.top(column) }
        val lead = leadPx(box, room.bottom(column) - y)
        if (lead > 0) lacks(y + lead - room.bottom(column))
        // No break between a border and the first content behind it, so a
        // border alone at the end of a column moves too.
        val bands = box.top + box.bottom > 0 && !box.avoid && !box.whole && box.inFlow.any { it.blockSize > 0 } &&
            lead == box.top
        val fits = y + lead <= room.bottom(column) + if (bands) -EPS else EPS
        val moves = hold == Hold.FREE || hold == Hold.CUT && box.whole
        if (lead > 0 && !fits && y > room.top(column) + EPS && moves) { column++; y = room.top(column) }
        // Which break inside it a browser then takes needs a search.
        val isStiff = !box.whole && (box.avoid || firstAvoids(box))
        if (isStiff && hold == Hold.FREE && lead > room.bottom(column) - room.top(column) + EPS)
            throw Refused("a box that avoids breaks, taller than its column")
        whole[column] = maxOf(whole[column] ?: 0.0, lead)
        if (box.whole) {
            reach(column, y + box.blockSize)
            if (y + box.blockSize > room.bottom(column) + EPS)
                stretched[column] = maxOf(stretched[column] ?: 0.0, y + box.blockSize)
            wholePieces(box, x, y, width).forEach { out += Placed(column, it) }
            return At(column, y + box.blockSize)
        }
        box.columns?.let { return MulticolBoxNested(it, room, At(column, y)).place(box, x, width, this, out) }
        val innerX = x + box.left
        val innerWidth = width - box.left - box.right
        if (hold == Hold.CUT && box.top > 0 && y + box.top > room.bottom(column) + EPS)
            throw Refused("a column edge in the opening border or padding")
        val from = At(column, y + box.top)
        if (box.relative) frames += MulticolBoxFrame(from, innerX, innerWidth)
        // The box ends in this column, whatever runs out of it: its first box stays too.
        val isFull = y >= room.bottom(column) - EPS
        val left = if (isFull) room.bottom(column + 1) - room.top(column + 1) else room.bottom(column) - y
        val inside = if (box.height != null && box.blockSize <= left + EPS) Hold.STAY else hold
        val outerStretched = stretched
        stretched = HashMap()
        // The box paints below its content: its pieces go first, once its end is known.
        val slot = out.size
        val end: At
        val ends: Room
        if (box.clone) {
            val within = cloned(box, room, Int.MAX_VALUE)
            ends = room
            end = if (box.height == null) children(box, from, innerX, innerWidth, within, out)
            else advance(from, box.height, within).also {
                // Behind the last piece there is no cloned border to leave room for.
                children(box, from, innerX, innerWidth, cloned(box, room, it.column), out)
            }
        } else {
            val content = children(box, from, innerX, innerWidth, room, out, inside)
            val own = stretched
            ends = if (own.isEmpty()) room else Room(room.top) { c -> maxOf(room.bottom(c), own[c] ?: 0.0) }
            end = box.height?.let { advance(from, it, ends) } ?: content
            if (box.bottom > 0 && end.y + box.bottom > ends.bottom(end.column) + EPS)
                throw Refused("a column edge in the closing border or padding")
        }
        val last = At(end.column, end.y + box.bottom)
        // What runs out below the box's own end does not stretch the boxes around it.
        stretched = HashMap(stretched.filterKeys { it < last.column })
        if (last.y > room.bottom(last.column) + EPS) stretched[last.column] = last.y
        for ((c, bottom) in outerStretched) stretched[c] = maxOf(stretched[c] ?: 0.0, bottom)
        val spans = (column..maxOf(column, last.column)).map { c ->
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
        if (box.relative) frames.removeAt(frames.lastIndex).placeWaiting(this, end, room, out)
        return last
    }

    /** The room inside a cloned border, whose box ends in [lastColumn]. */
    private fun cloned(box: Box, room: Room, lastColumn: Int) = Room(
        { c -> if (c > lastColumn) room.top(c) else room.top(c) + box.top },
        { c -> if (c >= lastColumn) room.bottom(c) else room.bottom(c) - box.bottom })

    private fun children(
        box: Box, start: At, x: Double, width: Double, room: Room, out: MutableList<Placed>, hold: Hold = Hold.FREE
    ): At {
        var at = start
        repeat(box.lineCount) { line ->
            val over = at.y + box.linePx - room.bottom(at.column)
            lacks(over)
            // A line is never cut (css-break-3 §4.1).
            if (line == 0 && over > EPS && hold == Hold.STAY) throw Refused("a line that runs out of its box")
            if (over > EPS && at.y > room.top(at.column) + EPS) at = At(at.column + 1, room.top(at.column + 1))
            at = At(at.column, at.y + box.linePx)
            reach(at.column, at.y)
        }
        var first = if (box.lineCount == 0) hold else Hold.FREE
        for (child in box.children) {
            if (child.insets != null) {
                // An absolute box is placed once the height of its containing block is known.
                val frame = frames.lastOrNull() ?: throw Refused("an absolute box without its containing block")
                frame.waiting += MulticolBoxFrame.Waiting(child, at, x, if (first == Hold.STAY) first else Hold.CUT)
                continue
            }
            val outer = HashMap(stretched)
            val next = place(child, at, x, child.usedWidth(width), room, out, if (child.takesRoom) first else Hold.FREE)
            if (child.floats) stretched = outer else at = next
            if (child.takesRoom) first = Hold.FREE
        }
        return at
    }

    /** [px] of a box that may be cut anywhere, from [start]. */
    fun advance(start: At, px: Double, room: Room): At {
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
        fun leadPx(box: Box, space: Double): Double {
            if (box.absolute || box.insets != null) return 0.0
            if (box.whole || box.avoid) return box.blockSize
            val bands = box.top + if (box.clone) box.bottom else 0.0
            // A box of a declared height that fits is not moved for what runs out of it.
            if (box.height != null && box.contentSize > box.height && box.blockSize <= space) return bands
            if (box.lineCount > 0) return bands + box.linePx
            return bands + (box.inFlow.firstOrNull()?.let { leadPx(it, space - bands) } ?: 0.0)
        }

        /** The first box in [box], at any depth, avoids breaks. */
        fun firstAvoids(box: Box): Boolean = box.inFlow.firstOrNull().let { it != null && (it.avoid || firstAvoids(it)) }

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
