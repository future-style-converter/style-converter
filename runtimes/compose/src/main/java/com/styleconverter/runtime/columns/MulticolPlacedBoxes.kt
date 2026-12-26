// Wave 59 lane L1 — absolute boxes that are cut with their containing block.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import kotlin.math.ceil

/**
 * A multicol container whose columns hold absolute boxes that hang on a box
 * INSIDE the columns. css-break-3 §3: the containing block is cut at the column
 * edges, so its absolute boxes are cut there too. The runtimes drew each of them
 * whole, at the place it has in the first piece of its container
 * (css-anchor-position/anchor-position-multicol-012: a green bar of 200px down
 * the first column, red in the second).
 *
 * THE MODEL. When every box has a px size, the whole content is one strip: each
 * box, in flow or absolute, is a range on the block axis of that strip. The
 * columns are bands of it, and a box shows one piece per band it meets (§5.4
 * `slice`: the box is painted as if whole and cut). The strip has an axis, not a
 * direction, so vertical columns are the same thing turned.
 *
 * [MulticolPlacedReader] makes the strip from the document and refuses shapes it
 * does not know, this file cuts it, [MulticolPlacedLayout] draws it. Not as Chrome
 * has it: an inset from the start of a border or padding whose box a column edge
 * cuts (Chrome counts from the border edge there), and the height of balanced
 * columns after a spanner inside the containing block (Chrome counts the box in).
 * Plain in-flow boxes stay with [MulticolBoxFlow]. SwiftUI twin:
 * MulticolPlacedBoxes.swift, same test rows.
 */
internal object MulticolPlacedBoxes {

    /** A shape the reader does not know to the pixel: the caller keeps its old path. */
    class Refused(reason: String) : Exception(reason)

    /**
     * The writing mode's axes as physical names: `Top` in `PaddingTop`.
     * [reversed]: blocks go from right to left (`vertical-rl`).
     */
    data class Axes(val vertical: Boolean = false, val reversed: Boolean = false) {
        val blockStart = if (reversed) "Right" else if (vertical) "Left" else "Top"
        val blockEnd = if (reversed) "Left" else if (vertical) "Right" else "Bottom"
        val lineStart = if (vertical) "Top" else "Left"
        val lineEnd = if (vertical) "Bottom" else "Right"
        val blockSize = if (vertical) "Width" else "Height"
        val lineSize = if (vertical) "Height" else "Width"

        /** The wire word of the writing mode. */
        val word = if (reversed) "VERTICAL_RL" else if (vertical) "VERTICAL_LR" else "HORIZONTAL_TB"
    }

    /**
     * One painted border box in the strip: [start] to [end] on the block axis,
     * [line] from the line-start edge of its column.
     */
    data class Placed(
        val component: IRComponent, val start: Double, val end: Double, val line: Double, val width: Double
    )

    /** A `column-span: all` box, between the content before and after [at]. */
    data class Spanner(val component: IRComponent, val at: Double, val size: Double, val width: Double)

    /** The strip of a container. */
    data class Strip(
        val axes: Axes,
        /** The content box of the container on the two axes. */
        val roomPx: Double, val linePx: Double,
        val count: Int, val gapPx: Double, val fillAuto: Boolean,
        /** How long the in-flow content is. */
        val lengthPx: Double,
        /** In paint order (CSS 2.1 Appendix E): boxes in flow, then positioned ones. */
        val flow: List<Placed>, val above: List<Placed>,
        val spanners: List<Spanner>,
        /**
         * Borders and paddings around content, (start, end): a column edge in one is
         * refused, because a browser does not cut there but moves things.
         */
        val bands: List<Pair<Double, Double>>,
        /** False for a box without columns: nothing is cut, content that is too long sticks out. */
        val breaks: Boolean = true
    ) {
        val columnPx: Double get() = (linePx - (count - 1) * gapPx) / count
    }

    /**
     * One piece: a window on the container's content box, and where the whole
     * border box ([fullWidth] x [fullHeight]) stands behind it.
     */
    data class Piece(
        val component: IRComponent, val x: Double, val y: Double, val width: Double, val height: Double,
        val shiftX: Double, val shiftY: Double, val fullWidth: Double, val fullHeight: Double
    )

    data class Plan(val pieces: List<Piece>, val width: Double, val height: Double)

    /** The columns between two spanners: [from] to [to] of the strip, in bands of [height]. */
    private data class Row(val from: Double, val to: Double, val at: Double, val height: Double, val isLast: Boolean)

    private const val EPS = 1e-6

    /** Chrome lays out in 64ths of a pixel; a balanced height is rounded up to one. */
    private const val UNITS = 64.0
    private const val MAX_COLUMNS = 400

    /**
     * The plan of [container], or null when it is another shape. Its list holds
     * the inherited properties too; [inherited] names them.
     */
    fun plan(container: IRComponent, inherited: Set<String>, logRefusal: (String) -> Unit = {}): Plan? {
        // Cheap facts first: almost every component stops here.
        val columns = container.properties.any { it.type == "ColumnCount" } &&
            container.children.orEmpty().any(MulticolPlacedReader::holdsAbsolute)
        if (!columns && !MulticolPlacedReader.isAbsoluteVerticalBlock(container)) return null
        return try {
            cut(MulticolPlacedReader.strip(container, inherited))
        } catch (refused: Refused) {
            logRefusal(refused.message.orEmpty())
            null
        }
    }

    fun cut(strip: Strip): Plan {
        val rows = rows(strip)
        if (strip.breaks) strip.bands.forEach { check(it, rows) }
        val pieces = ArrayList<Piece>()
        strip.flow.forEach { pieces += pieces(it, rows, strip) }
        var before = 0.0
        for (spanner in strip.spanners) {
            val columns = rows.filter { !it.isLast && it.to <= spanner.at + EPS }.sumOf { it.height }
            pieces += piece(spanner.component, strip, block = columns + before, line = 0.0, shown = spanner.size,
                offset = 0.0, full = spanner.size, width = spanner.width)
            before += spanner.size
        }
        strip.above.forEach { pieces += pieces(it, rows, strip) }
        return Plan(pieces, if (strip.axes.vertical) strip.roomPx else strip.linePx,
            if (strip.axes.vertical) strip.linePx else strip.roomPx)
    }

    /**
     * Where every run of columns stands (css-multicol-1 §6.1: content before a
     * spanner is balanced; §7.1: the rest as `column-fill` says).
     */
    private fun rows(strip: Strip): List<Row> {
        val out = ArrayList<Row>()
        var from = 0.0
        var at = 0.0
        val deepest = (strip.flow + strip.above).maxOfOrNull { it.end } ?: 0.0
        (strip.spanners.map { it.at } + strip.lengthPx).forEachIndexed { index, end ->
            val isLast = index == strip.spanners.size
            // Without content in flow there are columns only when a box hangs in them.
            if (end - from > EPS || (isLast && (index == 0 || deepest > end + EPS))) {
                val left = strip.roomPx - at
                if (left <= EPS) throw Refused("no room for columns")
                val balance = !(isLast && strip.fillAuto)
                val share = ceil((end - from) / strip.count * UNITS - EPS) / UNITS
                val height = if (balance) minOf(left, share) else left
                // Which height a browser balances to is known for flow content only.
                if (balance && isLast && deepest > end + EPS) throw Refused("a box past balanced columns")
                if (height <= EPS) throw Refused("columns of no height")
                out += Row(from, end, at, height, isLast)
                at += height
            }
            if (!isLast) at += strip.spanners[index].size
            from = end
        }
        return out
    }

    private fun check(band: Pair<Double, Double>, rows: List<Row>) {
        for (row in rows) {
            var edge = row.from + row.height
            while (edge < minOf(if (row.isLast) Double.MAX_VALUE else row.to, band.second) - EPS) {
                if (edge > band.first + EPS) throw Refused("a column edge in a border or padding")
                edge += row.height
            }
        }
    }

    private fun pieces(box: Placed, rows: List<Row>, strip: Strip): List<Piece> {
        val full = box.end - box.start
        if (!strip.breaks) return listOf(piece(box.component, strip, block = box.start, line = box.line, shown = full,
            offset = 0.0, full = full, width = box.width))
        val out = ArrayList<Piece>()
        for (row in rows) {
            var column = 0
            while (true) {
                val top = row.from + column * row.height
                if (top >= box.end - EPS || (!row.isLast && top >= row.to - EPS)) break
                val bottom = if (row.isLast) top + row.height else minOf(top + row.height, row.to)
                val start = maxOf(box.start, top)
                val end = minOf(box.end, bottom)
                if (end - start > EPS) {
                    out += piece(box.component, strip, block = row.at + start - top,
                        line = column * (strip.columnPx + strip.gapPx) + box.line, shown = end - start,
                        offset = start - box.start, full = full, width = box.width)
                }
                if (++column > MAX_COLUMNS) throw Refused("more than $MAX_COLUMNS columns")
            }
        }
        return out
    }

    /** [shown] px of a box, from [offset] on, at ([block], [line]): the one place that turns the axes. */
    private fun piece(
        component: IRComponent, strip: Strip, block: Double, line: Double, shown: Double,
        offset: Double, full: Double, width: Double
    ): Piece {
        if (!strip.axes.vertical) return Piece(component, line, block, width, shown, 0.0, -offset, width, full)
        val reversed = strip.axes.reversed
        return Piece(component, if (reversed) strip.roomPx - block - shown else block, line, shown, width,
            if (reversed) offset + shown - full else -offset, 0.0, full, width)
    }
}
