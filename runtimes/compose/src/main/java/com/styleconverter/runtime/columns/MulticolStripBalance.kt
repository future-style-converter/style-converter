// Wave 57 lane L7 (U2-strip-per-column) — the balance step for a strip of
// text lines and blocks. Pure numbers; twin of the SwiftUI
// MulticolStripBalance.swift, same B-table in both test suites.
package com.styleconverter.runtime.columns

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * How tall are the columns, where in the strip does each column start, and
 * which line moves to the next column?
 *
 * The rule, checked against the references of css-break
 * block-(max|min)-height-001 to 003b:
 *  - T is the end of the strip: the end of the flow, or of the paint when a
 *    child overflows its own height (css-break-3 §4 breaks overflow too);
 *  - css-multicol-1 §7.1 balance makes N columns of T / N, a fraction
 *    (230 / 3 = 76.67), unless a declared height caps them;
 *  - under the cap the rest goes to extra columns in the inline direction
 *    (§8.2);
 *  - no column edge may cut a line of text (css-break-3 §4.1 class B): the
 *    line opens the next column, whole.
 */
object MulticolStripBalance {

    /** One strip item, top to bottom. */
    data class Item(
        /** The space the item takes in the flow. */
        val flowPx: Double,
        /** How far down it paints; more than [flowPx] when it overflows. */
        val inkPx: Double,
        /** A line of text: never cut, moved whole instead. */
        val isLine: Boolean
    )

    /** The balanced strip, in whole px. */
    data class Plan(
        /** Strip offset of each item, in item order. */
        val offsetsPx: List<Int>,
        /** Strip offset at which each column starts showing. */
        val columnStartsPx: List<Int>,
        /** The height of one column. */
        val columnHeightPx: Int
    )

    /** Above this many columns the replay costs more than the picture is worth. */
    private const val MAX_COLUMNS = 64

    /**
     * The balanced strip, or null when the break points are not the plain
     * ones above.
     *
     * @param columnCount the used column count N.
     * @param heightPx the container's definite content height, or null.
     */
    fun plan(items: List<Item>, columnCount: Int, heightPx: Double?): Plan? {
        // One column has no edge to cut at; a zero height has no columns.
        if (columnCount <= 1 || items.isEmpty() || (heightPx != null && heightPx <= 0)) return null
        val flush = stack(items, null)
        val balanced = flush.second / columnCount
        // Balance fits under the cap: columns of T / N.
        if (balanced <= (heightPx ?: Double.POSITIVE_INFINITY)) {
            // A line on a balanced edge makes the browser look for a taller
            // column, which T / N does not give: not modelled.
            if (balanced <= 0 || stack(items, balanced) != flush) return null
            return build(flush.first, columnCount, balanced)
        }
        // Capped: columns as tall as the box, and as many as it takes.
        val cap = heightPx ?: return null
        // A line taller than the column would be pushed without end.
        if (items.any { it.isLine && it.flowPx > cap }) return null
        val pushed = stack(items, cap)
        val count = ceil(pushed.second / cap)
        return if (count > MAX_COLUMNS) null else build(pushed.first, count.toInt(), cap)
    }

    /**
     * Stacks the items; with a column height, a line that an edge would cut
     * moves to that edge. Answers the offsets and the end of flow and paint.
     */
    private fun stack(items: List<Item>, columnHeightPx: Double?): Pair<List<Double>, Double> {
        val offsets = ArrayList<Double>(items.size)
        var y = 0.0
        var end = 0.0
        for (item in items) {
            if (columnHeightPx != null && item.isLine) {
                // The edge below the line's top; past it means a cut. The
                // tolerance keeps a line that ends ON a fractional edge.
                val edge = (floor(y / columnHeightPx + 1e-6) + 1) * columnHeightPx
                if (y + item.flowPx > edge + 1e-3) y = edge
            }
            offsets += y
            end = maxOf(end, y + maxOf(item.flowPx, item.inkPx))
            y += item.flowPx
        }
        return offsets to end
    }

    /**
     * Whole-px columns. The browser snaps each painted edge to the pixel
     * grid, so column k starts at the rounded k x H, not at k rounded H.
     */
    private fun build(offsets: List<Double>, count: Int, columnHeightPx: Double) = Plan(
        offsetsPx = offsets.map { it.roundToInt() },
        columnStartsPx = (0 until count).map { (it * columnHeightPx).roundToInt() },
        columnHeightPx = columnHeightPx.roundToInt()
    )
}
