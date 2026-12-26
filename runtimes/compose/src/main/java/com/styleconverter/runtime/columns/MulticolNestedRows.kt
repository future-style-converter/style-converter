// Wave 58 lane L3 (U3-nested-rows-compose): the twin of MulticolNestedRows.swift.
//
// A multicol container INSIDE the column of another one. css-break-3 §3: the
// inner columns are fragmentainers nested in the outer ones, so an inner column
// is never taller than what is left of the outer column it starts in. Where an
// outer column edge cuts the inner container its columns come in ROWS: the
// first as tall as the rest of the outer column, each later one as tall as an
// outer column, every row with the used count of columns (css-multicol-1 §2).
//
// Pure, CSS px. The outer side proves where its edges fall (`cuts`), the inner
// side turns that into windows (`rows`). The proof itself is in
// MulticolNestedProof.kt. Same tables as the Swift tests (N and P rows).
package com.styleconverter.runtime.columns

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent

internal object MulticolNestedRows {

    /** Where the outer column edges fall inside one inner container. */
    data class Cuts(
        /** From the inner content top to the first outer edge below it. */
        val firstRowPx: Double,
        /** The outer column height: the height of every later row. */
        val rowPx: Double,
    )

    /** One inner column: [consumedPx] of the strip was shown before it. */
    data class Window(val column: Int, val consumedPx: Double)

    /** One row of inner columns, [topPx] below the inner content top. */
    data class Row(val index: Int, val topPx: Double, val heightPx: Double, val windows: List<Window>)

    /** What the inner container's layout needs: its cuts and its strip height. */
    data class Input(val cuts: Cuts, val contentPx: Double)

    /** Set by an outer container for its child's subtree: cuts by inner container id. */
    val LocalCuts = compositionLocalOf<Map<String, Cuts>> { emptyMap() }

    /** Set by a cut inner container for its own layout; null everywhere else. */
    val LocalInput = compositionLocalOf<Input?> { null }

    /** The tracker key of a cut container that keeps its old picture. */
    const val UNPLANNED = "MulticolNestedRows:cut-without-rows"

    /** A cap on rows and overflow columns: a plan is geometry, not a loop. */
    private const val LIMIT = 64

    /**
     * The inner containers under [child] that an outer column edge cuts, by
     * id. [child] is the outer container's only child, so its border-box top
     * is the top of the outer strip. Only proven places get an entry.
     */
    fun cuts(child: IRComponent, columnHeightPx: Double): Map<String, Cuts> {
        // A top margin would move the strip start (CSS 2.1 §8.3.1): refused.
        if (columnHeightPx <= 0 || !MulticolNestedProof.marginsAreZero(child)) return emptyMap()
        val found = LinkedHashMap<String, Cuts>()
        MulticolNestedProof.walk(child, 0.0, columnHeightPx, found)
        return found
    }

    /**
     * The cuts an [outer] container makes in its only child, from the
     * document alone: a px content height is the column height. Empty when
     * that is not proven. The Swift twin reads its fragment plan instead,
     * which exists only when the child is taller than a column; so the child's
     * proven height must be greater than the column height here too. Without
     * that the outer container is not fragmented, no slice cuts the inner one,
     * and a short child whose inner container overflows it (in flow or
     * absolute) would still record a cut.
     */
    fun cutsOf(outer: IRComponent): Map<String, Cuts> {
        val only = outer.children.orEmpty().singleOrNull() ?: return emptyMap()
        // Vertical columns and a column height of its own are other plans.
        if (!MulticolNestedProof.isPlainBlock(outer) || MulticolNestedProof.declares(outer, "ColumnHeight") ||
            MulticolNestedProof.keyword(outer, "BoxSizing") == "BORDER_BOX") return emptyMap()
        val height = MulticolNestedProof.px(outer, "Height") ?: return emptyMap()
        val strip = MulticolNestedProof.flowHeightPx(only) ?: return emptyMap()
        return if (strip > height) cuts(only, height) else emptyMap()
    }

    /** What a cut [inner] container hands to its layout, or null. */
    fun inputFor(inner: IRComponent, cuts: Cuts?): Input? {
        if (cuts == null) return null
        // The strip is the only child; its height must be proven.
        val content = inner.children.orEmpty().singleOrNull()?.let { MulticolNestedProof.flowHeightPx(it) }
        // No silent fallthrough: cut by an outer edge, drawn as before.
        if (!drawsRows(inner, content)) PropertyTracker.markUnhandled(UNPLANNED)
        return content?.let { Input(cuts, it) }
    }

    /**
     * Does a cut [inner] container with a strip of [contentPx] get its rows?
     * Not without a proven strip height, and not when the strip fits the
     * container's own px height: the layout then takes its path for content
     * that does not overflow, which never reads the rows (the Swift twin logs
     * the same case in noteCutWithoutPlan).
     */
    fun drawsRows(inner: IRComponent, contentPx: Double?): Boolean {
        if (contentPx == null) return false
        val own = MulticolNestedProof.px(inner, "Height") ?: return true
        return contentPx > own
    }

    /**
     * The rows of an inner container with [cuts]: [innerHeightPx] is its
     * content height, [contentPx] the height of its strip, [columnCount] its
     * used column count (css-multicol-1 §3).
     */
    fun rows(cuts: Cuts, innerHeightPx: Double, contentPx: Double, columnCount: Int): List<Row> {
        val rows = ArrayList<Row>()
        var consumed = 0.0
        var top = 0.0
        var left = innerHeightPx
        var row = minOf(cuts.firstRowPx, left)
        while (consumed < contentPx && left > 0 && row > 0 && rows.size < LIMIT) {
            // The piece that ends the inner box keeps what is left over in
            // overflow columns (css-multicol-1 §8.2); every other piece
            // continues in the next outer column.
            val endsBox = left - row <= 0
            val windows = ArrayList<Window>()
            while (consumed < contentPx && (windows.size < columnCount || (endsBox && windows.size < LIMIT))) {
                windows.add(Window(windows.size, consumed))
                consumed += row
            }
            rows.add(Row(rows.size, top, row, windows))
            top += row
            left -= row
            row = minOf(cuts.rowPx, left)
        }
        return rows
    }

    /**
     * The rows as draw fragments in device px. [scale] is device px per CSS
     * px; the edges are rounded one by one so that rows stay flush.
     */
    fun fragments(
        input: Input, scale: Float, innerHeightDevicePx: Int,
        columnWidthPx: Int, columnGapPx: Int, columnCount: Int,
    ): List<FragmentGeometry.Fragment>? {
        if (scale <= 0f || columnCount < 1) return null
        val rows = rows(input.cuts, innerHeightDevicePx / scale.toDouble(), input.contentPx, columnCount)
        if (rows.isEmpty()) return null
        fun device(px: Double) = Math.round(px * scale).toInt()
        return rows.flatMap { row ->
            val top = device(row.topPx)
            val height = device(row.topPx + row.heightPx) - top
            row.windows.map { window ->
                val left = window.column * (columnWidthPx + columnGapPx)
                // Band `consumed…` of the strip lands at the row top.
                FragmentGeometry.Fragment(
                    columnIndex = window.column, clipLeft = left, clipTop = top,
                    clipWidth = columnWidthPx, clipHeight = height,
                    translateX = left, translateY = top - device(window.consumedPx))
            }
        }
    }
}
