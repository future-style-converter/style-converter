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

    /** The box being placed is an absolute one or in one. */
    var inAbsolute = false

    /** The missing height is not known to be the one a browser would try. */
    var isUnsure = false

    /** An opening border took a whole column: how a browser cuts it is not known. */
    var borderFills = false
        private set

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
        if (box.breakBefore) { column++; y = room.top(column); reach(column, y) }
        // At the column's end, or behind an uncuttable box that ran out of it.
        val isPast = if (hold == Hold.CUT) y >= room.bottom(column) - EPS
            else hold == Hold.FREE && y > room.bottom(column) + EPS
        if (isPast && y > room.top(column) + EPS) { column++; y = room.top(column) }
        val space = room.bottom(column) - y
        val lead = MulticolBoxLead.leadPx(box, space)
        val isBorder = MulticolBoxLead.leadIsBorder(box, space)
        if (lead > 0) MulticolBoxLead.note(this, box, lead, space, isBorder, atTop = y <= room.top(column) + EPS)
        val fits = lead <= space + if (isBorder) -EPS else EPS
        val moves = hold == Hold.FREE || hold == Hold.CUT && box.whole
        if (lead > 0 && !fits && y > room.top(column) + EPS && moves) { column++; y = room.top(column) }
        // Which break inside it a browser then takes needs a search.
        val isStiff = !box.whole && (box.avoid || MulticolBoxLead.firstAvoids(box))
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
        if (hold != Hold.FREE && box.top > 0 && y + box.top > room.bottom(column) + EPS)
            throw Refused("a column edge in the opening border or padding")
        val isTop = y <= room.top(column) + EPS
        if (isTop && box.top > 0 && box.contentSize > 0 && y + box.top >= room.bottom(column) - EPS) borderFills = true
        val from = At(column, y + box.top)
        if (box.relative) frames += MulticolBoxFrame(from, innerX, innerWidth)
        // The box ends in this column, whatever runs out of it: its first box stays too.
        val isFull = y >= room.bottom(column) - EPS
        val left = if (isFull) room.bottom(column + 1) - room.top(column + 1) else room.bottom(column) - y
        // A lead taller than a whole column must break somewhere: a browser takes
        // the last place, behind all borders and in front of the uncuttable box.
        val isTooTall = hold == Hold.FREE && y + lead > room.bottom(column) + EPS
        if (isTooTall && box.clone) throw Refused("a cloned border before a box taller than its column")
        if (isTooTall && inAbsolute && box.top > 0)
            throw Refused("a border before a box taller than its column, in an absolute box")
        val inside = when {
            box.height != null && box.blockSize <= left + EPS -> Hold.STAY
            isTooTall -> Hold.CUT
            else -> hold
        }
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
            end = box.height?.let { advance(from, it, ends, tail = box.bottom) } ?: content
            if (box.bottom > 0 && end.y + box.bottom > ends.bottom(end.column) + EPS)
                throw Refused("a column edge in the closing border or padding")
        }
        if (box.clone && stretched.isNotEmpty()) throw Refused("a cloned border around a box taller than its column")
        val last = At(end.column, end.y + box.bottom)
        // What runs out below the box's own end does not stretch the boxes around it.
        stretched = HashMap(stretched.filterKeys { it < last.column })
        if (last.y > room.bottom(last.column) + EPS) stretched[last.column] = last.y
        val holdsTall = stretched.isNotEmpty()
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
        if (box.relative) frames.removeAt(frames.lastIndex).placeWaiting(this, end, ends, room, out)
        if (holdsTall) frames.lastOrNull()?.holdsTall = true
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
        var previous: Box? = null
        for (child in box.children) {
            if (child.insets != null) {
                // An absolute box is placed once the height of its containing block is known.
                val frame = frames.lastOrNull() ?: throw Refused("an absolute box without its containing block")
                frame.waiting += MulticolBoxFrame.Waiting(child, at, x, if (first == Hold.STAY) first else Hold.CUT)
                continue
            }
            // From the end of a column a break leads to the next one, but behind an empty
            // box or one that content runs out of, Chrome is a column further already.
            val past = at.y - room.bottom(at.column)
            val isKnown = previous != null && (previous.whole || past <= EPS && previous.blockSize > 0)
            if (child.breakBefore && past >= -EPS && !isKnown)
                throw Refused("a forced break right at the end of a column")
            if (child.takesRoom) previous = child
            val outer = HashMap(stretched)
            val next = place(child, at, x, child.usedWidth(width), room, out, if (child.takesRoom) first else Hold.FREE)
            if (child.floats) stretched = outer else at = next
            if (child.takesRoom) first = Hold.FREE
        }
        return at
    }

    /**
     * [px] of a box that may be cut anywhere, from [start]. What is missing then
     * is the rest of it with the [tail] behind it; null: this is a place, not a box.
     */
    fun advance(start: At, px: Double, room: Room, tail: Double? = 0.0): At {
        var column = start.column
        var y = start.y
        var left = px
        while (y + left > room.bottom(column) + EPS) {
            left -= maxOf(0.0, room.bottom(column) - y)
            if (tail != null) lacks(left + tail)
            column++
            y = room.top(column)
            if (column > MAX_COLUMNS) throw Refused("more than $MAX_COLUMNS columns")
        }
        return At(column, y + left)
    }

    companion object {
        private const val MAX_COLUMNS = 400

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
