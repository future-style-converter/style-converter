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
 * Every rule was compared with Chrome 155 on random pages, and a shape where
 * the two were seen to differ is refused ([Refused]). A plan can still differ:
 * - now and then in the height of balanced columns, which Chrome finds by
 *   steps of its own;
 * - for an absolute box in a containing block with a border above or below:
 *   beside content that is cut, Chrome counts the insets from the border's
 *   outer edge. The planner counts from the padding edge (CSS 2.1 §10.1).
 * Seen in 9 of 2489 and in 15 of 3106 plans of random pages with floats,
 * absolute boxes and forced breaks; nothing says that no other shape differs.
 *
 * SwiftUI twin: MulticolBoxFlow.swift, same test rows.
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
        val lineCount: Int = 0, val linePx: Double = 0.0,
        /** The box is a multicol container itself. */
        val columns: Inner? = null,
        /** `position: relative`: the containing block of the [insets] boxes in it. */
        val relative: Boolean = false,
        /**
         * An absolute box whose containing block lies in the columns: it is cut
         * like any other box (css-break-3 §2, [MulticolBoxFrame]).
         */
        val insets: Insets? = null,
        /** A float that fills its column: it takes no room, but counts as content. */
        val floats: Boolean = false
    ) {
        val takesRoom: Boolean get() = !absolute && insets == null && !floats
        val inFlow: List<Box> get() = children.filter { it.takesRoom }

        /** The height of the border box when nothing cuts it. */
        val blockSize: Double get() = top + bottom + (height ?: contentSize)

        val contentSize: Double get() = lineCount * linePx + inFlow.sumOf { it.blockSize }

        /**
         * css-break-3 §3.1: a forced break before a first child is a break
         * before its parent, and before the first box of all it does nothing.
         * A float or an absolute box does not move for one, its own or a lifted
         * one: break-before is for boxes in flow (§3.1).
         */
        fun liftingBreaks(): Box = lifted().copy(breakBefore = breakBefore)

        private fun lifted(): Box {
            val own = breakBefore && takesRoom
            if (whole) return copy(breakBefore = own)
            val inner = children.map { it.lifted() }
            val first = inner.indexOfFirst { it.takesRoom }
            if (first < 0 || !inner[first].breakBefore) return copy(breakBefore = own, children = inner)
            return copy(breakBefore = takesRoom,
                children = inner.mapIndexed { i, b -> if (i == first) b.copy(breakBefore = false) else b })
        }

        /** The border-box width in a containing block of [available] px. */
        fun usedWidth(available: Double): Double = when {
            width == null -> available
            else -> (if (widthIsPercent) width * available / 100 else width) + left + right
        }
    }

    /** The px insets of an absolute box; null is `auto`. */
    data class Insets(val top: Double? = null, val bottom: Double? = null, val left: Double? = null)

    /** A multicol container of `auto` height in a column; [MulticolBoxNested] places it. */
    data class Inner(
        val count: Int, val gapPx: Double = 0.0,
        /** `column-height`, or null for `auto`; [rowGapPx] stands between its rows. */
        val rowHeightPx: Double? = null, val rowGapPx: Double = 0.0, val fillAuto: Boolean = false
    )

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

    /** The plan of the boxes in [given]; [given] itself is the container and paints nothing here. */
    fun plan(given: Box, columns: Columns): Plan {
        val root = given.liftingBreaks()
        val definite = columns.heightPx
        val asked = columns.rowHeightPx ?: if (columns.wraps) definite else null
        // A balanced row is never taller than the container.
        val rowPx = if (asked != null && definite != null && !columns.fillAuto) minOf(asked, definite) else asked
        // Row tops keep the asked distance, whatever the used row height is.
        val periodPx = if (asked == null) 0.0 else asked + columns.rowGapPx
        // The row loops below step by the period until the cursor is inside a
        // row: a row of no height (`column-height: 0`, `height: 0`) or a period
        // of none (a gap that cancels the height) would never get there.
        if (rowPx != null && (rowPx <= EPS || periodPx <= EPS)) throw Refused("rows of no height")
        // A break right behind a spanner has nothing before it either.
        val segments = split(root).map {
            if (it.spanner) Segment(null, it) else Segment(it.liftingBreaks(), null)
        }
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
            val heights = rowHeights(segment.root!!, columns.count, columns.columnWidthPx, wraps = rowPx != null,
                balance = balance, balanceOpen = balance) { row ->
                (if (row == 0) first else rowPx) ?: Double.POSITIVE_INFINITY
            }
            val pass = MulticolBoxPass(columns.columnWidthPx) { c ->
                heights[if (rowPx == null) 0 else minOf(c / columns.count, heights.lastIndex)]
            }
            val placed = pass.run(segment.root)
            if (pass.borderFills) throw Refused("a border as high as its column")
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

    /**
     * The used column height of every row this content needs; the last one is
     * balanced. [cap] is the most a row can have. Without [wraps] there is one
     * row, which overflows sideways (css-multicol-1 §8.2). [balanceOpen]: also
     * balance a row that has no height limit.
     */
    fun rowHeights(
        root: Box, count: Int, columnWidthPx: Double, wraps: Boolean, balance: Boolean, balanceOpen: Boolean,
        cap: (Int) -> Double
    ): List<Double> {
        fun pass(heights: List<Double>) = MulticolBoxPass(columnWidthPx) { c ->
            heights[if (wraps) minOf(c / count, heights.lastIndex) else 0]
        }.also { it.run(root) }
        val full = ArrayList<Double>()
        while (full.size < MAX_ROWS) {
            full += cap(full.size)
            val limit = full.size * count
            val fits = pass(full).columnsUsed <= limit
            if (!fits && wraps) continue
            val isOpen = full.last().isInfinite()
            // Forced breaks can fill more columns than there are, without any height limit.
            if (isOpen && (!balanceOpen || !fits)) return listOf(pass(full).tallestPx)
            if (!fits || !(balance || isOpen)) return full
            // How tall the runs of the last row are when nothing cuts them.
            val before = full.dropLast(1)
            val open = pass(before + Double.POSITIVE_INFINITY)
            val from = before.size * count
            return before + balanced(open.runsFrom(from), count, open.wholeFrom(from), full.last()) { h ->
                pass(before + h).let {
                    if (it.columnsUsed <= limit) return@let null
                    if (it.isUnsure) throw Refused("a border at the end of a column that is balanced")
                    it.shortagePx
                }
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
