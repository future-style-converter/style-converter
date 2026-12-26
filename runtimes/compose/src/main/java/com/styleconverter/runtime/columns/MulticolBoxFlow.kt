// Wave 58 lane L4 — where every piece of a box in a multicol container goes,
// when the boxes are known to the pixel before layout.
package com.styleconverter.runtime.columns

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Block fragmentation for plain boxes (css-break-3 §3 to §5, css-multicol-1 §7
 * and §8, css-multicol-2 `column-height` and `column-wrap`).
 *
 * The other passes of this folder stack the children once and cut that strip.
 * A strip cannot show a box that must stay whole, content that runs out of a
 * box of a declared height (it goes on beside the next box), a cloned border,
 * or a second ROW of columns. This planner walks the boxes with a position
 * (column, y) as a browser does; [MulticolBoxPass] is that walk, this file
 * splits the content at its spanners, stacks the rows and balances.
 *
 * Every rule was compared with Chrome 155 on several thousand random boxes. A
 * shape where the two differed is refused ([Refused]), so a plan is either the
 * browser's or absent. SwiftUI twin: MulticolBoxFlow.swift, same test rows.
 */
internal object MulticolBoxFlow {

    /** Rounding guard for sums of fractional column heights. */
    const val EPS = 1e-6

    /** Chrome lays out in 64ths of a pixel; a balanced height is rounded up to one. */
    private const val UNITS = 64.0

    /** More rows than this are not worth a picture. */
    private const val MAX_ROWS = 100

    /** A shape the planner does not know to the pixel: the caller keeps its old path. */
    class Refused(reason: String) : Exception(reason)

    /** One box. Sizes are px; [top] to [right] are border plus padding of that side. */
    data class Box(
        val id: String,
        val children: List<Box> = emptyList(),
        /** The content height, or null for `auto`. */
        val height: Double? = null,
        val top: Double = 0.0, val bottom: Double = 0.0,
        val left: Double = 0.0, val right: Double = 0.0,
        /** The content width, null = fills; with [widthIsPercent] a percentage. */
        val width: Double? = null, val widthIsPercent: Boolean = false,
        /** `break-inside: avoid`. */
        val avoid: Boolean = false,
        /** Never cut: size containment, an inline-block, a picture. */
        val whole: Boolean = false,
        /** `box-decoration-break: clone`. */
        val clone: Boolean = false,
        val spanner: Boolean = false,
        /** `break-before: column`. */
        val breakBefore: Boolean = false,
        /** An absolute box at its static place; [width] and [height] are px. */
        val absolute: Boolean = false,
        /** The box paints something of its own. */
        val paints: Boolean = true,
        /** Lines of text directly in the box, all [linePx] high. */
        val lineCount: Int = 0, val linePx: Double = 0.0
    ) {
        val inFlow: List<Box> get() = children.filter { !it.absolute }

        /** The height of the border box when nothing cuts it. */
        val blockSize: Double get() = top + bottom + (height ?: contentSize)

        val contentSize: Double get() = lineCount * linePx + inFlow.sumOf { it.blockSize }

        /** The border-box width in a containing block of [available] px. */
        fun usedWidth(available: Double): Double = when {
            width == null -> available
            else -> (if (widthIsPercent) width * available / 100 else width) + left + right
        }
    }

    /** The container's used values. */
    data class Columns(
        val widthPx: Double,
        val count: Int,
        val gapPx: Double = 0.0,
        /** The container's own content height, or null for `auto`. */
        val heightPx: Double? = null,
        /** `column-height`, or null for `auto`. */
        val rowHeightPx: Double? = null,
        /** True when the columns wrap into rows (`column-wrap`). */
        val wraps: Boolean = false,
        val rowGapPx: Double = 0.0,
        val fillAuto: Boolean = false
    ) {
        /** §3.4 with a known count. */
        val columnWidthPx: Double get() = (widthPx - (count - 1) * gapPx) / count
    }

    /**
     * One painted piece of box [id], in the container's content box. The box
     * is drawn [fullPx] high and shows from [offsetPx] on: all pieces of a
     * sliced box have one [fullPx], a cloned piece is a whole box of its own.
     */
    data class Piece(
        val id: String, val x: Double, val y: Double, val width: Double, val height: Double,
        val offsetPx: Double, val fullPx: Double
    )

    /** One row of columns, for the column rules: how many columns have content. */
    data class Row(val y: Double, val height: Double, val filled: Int)

    data class Plan(val pieces: List<Piece>, val rows: List<Row>, val heightPx: Double, val columnWidthPx: Double)

    /** Content between two spanners, or one spanner. */
    private class Segment(val root: Box?, val spanner: Box?)

    /** The plan of the boxes in [root]; [root] itself is the container and paints nothing here. */
    fun plan(root: Box, columns: Columns): Plan {
        val definite = columns.heightPx
        val asked = columns.rowHeightPx ?: if (columns.wraps) definite else null
        // A balanced row is never taller than the container.
        val rowPx = if (asked != null && definite != null && !columns.fillAuto) minOf(asked, definite) else asked
        // Row tops keep the asked distance, whatever the used row height is.
        val periodPx = if (asked == null) 0.0 else asked + columns.rowGapPx
        val segments = split(root).map { Segment(it.takeIf { b -> !b.spanner }, it.takeIf { b -> b.spanner }) }
        MulticolBoxGate.check(root, columns, rowPx, segments.any { it.spanner != null },
            endsWithSpanner = segments.size > 1 && segments.last().root!!.blockSize == 0.0)
        val used = segments.filter { it.spanner != null || segments.size == 1 || it.root!!.children.isNotEmpty() }
        val pieces = ArrayList<Piece>()
        val rows = ArrayList<Row>()
        // The block cursor, the top of the row it is in, and the container's end.
        var y = 0.0
        var rowTop = 0.0
        var end = 0.0
        used.forEachIndexed { index, segment ->
            val spanner = segment.spanner
            if (spanner != null) {
                val h = spanner.blockSize
                // A spanner that does not fit below content starts a row.
                if (rowPx != null && y > rowTop + EPS && y + h > rowTop + rowPx + EPS) {
                    while (rowTop < y - EPS) rowTop += periodPx
                    y = rowTop
                }
                pieces += MulticolBoxPass.wholePieces(spanner, 0.0, y, columns.widthPx)
                y += h
                end = if (rowPx != null) maxOf(y, rowTop + rowPx) else y
                return@forEachIndexed
            }
            // What stands before a spanner is always balanced (css-multicol-1 §6.1).
            val balance = index < used.lastIndex || !columns.fillAuto
            if (rowPx != null) while (y - rowTop >= rowPx - EPS) {
                rowTop += periodPx
                y = maxOf(y, rowTop)
            }
            val first = if (rowPx != null) rowTop + rowPx - y else if (definite != null) definite - y else null
            if (first != null && first <= EPS) throw Refused("no room below a spanner")
            val heights = rowHeights(segment.root!!, columns, first, rowPx, balance)
            val pass = MulticolBoxPass(columns.columnWidthPx) { c -> heights[rowOf(c, columns, rowPx, heights)] }
            val placed = pass.run(segment.root)
            fun topOf(row: Int) = if (row == 0) y else rowTop + row * periodPx
            for (p in placed) {
                val row = if (rowPx == null) 0 else p.column / columns.count
                val slot = if (rowPx == null) p.column else p.column % columns.count
                pieces += p.piece.copy(
                    x = p.piece.x + slot * (columns.columnWidthPx + columns.gapPx), y = p.piece.y + topOf(row))
            }
            if (pass.columnsUsed == 0) return@forEachIndexed
            heights.forEachIndexed { row, h ->
                // Without rows, further columns stand beside the last one, with rules too.
                val most = if (rowPx == null) pass.columnsUsed else columns.count
                rows += Row(topOf(row), h, (pass.columnsUsed - row * columns.count).coerceIn(0, most))
            }
            y = topOf(heights.lastIndex) + heights.last()
            rowTop += heights.lastIndex * periodPx
            // A row keeps its asked height also when its columns are balanced shorter.
            end = if (rowPx != null) rowTop + rowPx else y
        }
        return Plan(pieces, rows, definite ?: end, columns.columnWidthPx)
    }

    private fun rowOf(column: Int, columns: Columns, rowPx: Double?, heights: List<Double>) =
        if (rowPx == null) 0 else minOf(column / columns.count, heights.lastIndex)

    /** The used column height of every row this content needs; the last one is balanced. */
    private fun rowHeights(
        root: Box, columns: Columns, firstPx: Double?, rowPx: Double?, balance: Boolean
    ): List<Double> {
        fun pass(heights: List<Double>) = MulticolBoxPass(columns.columnWidthPx) { c ->
            heights[rowOf(c, columns, rowPx, heights)]
        }.also { it.run(root) }
        val full = ArrayList<Double>()
        while (full.size < MAX_ROWS) {
            full += if (full.isEmpty()) firstPx ?: Double.POSITIVE_INFINITY else rowPx!!
            val limit = full.size * columns.count
            val fits = pass(full).columnsUsed <= limit
            // One row of columns overflows sideways instead (css-multicol-1 §8.2).
            if (!fits && rowPx != null) continue
            val before = full.dropLast(1)
            if (firstPx == null && !balance) return listOf(pass(full).tallestPx)
            if (!balance || !fits) return full
            // How tall the runs of the last row are when nothing cuts them.
            val open = pass(before + Double.POSITIVE_INFINITY)
            return before + balanced(open.runsFrom(before.size * columns.count), columns.count,
                open.wholeFrom(before.size * columns.count), full.last()) { h ->
                pass(before + h).let { if (it.columnsUsed <= limit) null else it.shortagePx }
            }
        }
        throw Refused("more than $MAX_ROWS rows")
    }

    /**
     * The balanced height (css-multicol-1 §7.1), found the way Chrome finds it:
     * share the runs between forced breaks over the columns, then grow by the
     * smallest amount that lets one more thing fit. [shortage] is null when the
     * content fits.
     */
    private fun balanced(
        runs: List<Double>, count: Int, wholePx: Double, limitPx: Double, shortage: (Double) -> Double?
    ): Double {
        if (runs.isEmpty()) return 0.0
        val shares = IntArray(runs.size) { 1 }
        repeat(count - runs.size) { shares[runs.indices.maxBy { runs[it] / shares[it] }]++ }
        val share = runs.indices.maxOf { runs[it] / shares[it] }
        var h = minOf(limitPx, maxOf(ceil(share * UNITS - EPS) / UNITS, wholePx))
        repeat(500) {
            val more = shortage(h) ?: return h
            if (h >= limitPx || more.isInfinite()) return h
            h = minOf(limitPx, h + more)
        }
        return h
    }

    /**
     * [root] cut at its spanners, at any depth: a list of spanners and of
     * copies of [root] that hold what stands between them.
     */
    private fun split(root: Box): List<Box> {
        val parts = ArrayList<Any>()
        var current = ArrayList<Box>()
        fun close() { parts.add(current); current = ArrayList() }
        for (child in root.children) {
            if (child.spanner) { close(); parts.add(child); continue }
            val inner = split(child)
            if (inner.size == 1) { current += child; continue }
            for (part in inner) if (part.spanner) { close(); parts.add(part) } else current += part
        }
        close()
        if (parts.size == 1) return listOf(root)
        @Suppress("UNCHECKED_CAST")
        return parts.map { if (it is Box) it else root.copy(children = it as List<Box>) }
    }

    /** A piece edge on whole pixels, as a browser paints a plain box. */
    fun snapped(v: Double): Double = floor(v + 0.5)
}
