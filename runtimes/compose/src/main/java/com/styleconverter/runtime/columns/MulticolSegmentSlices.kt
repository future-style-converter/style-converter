// Wave 56 lane L17 (U3-spanner-slices). The css-multicol-1 §6.1 segments
// between spanners, sliced across the columns — split from
// MulticolSpannerFlow.kt because that file is far past the size target.
package com.styleconverter.runtime.columns

/**
 * Slices for a multicol container with a painted spanner.
 *
 * A `column-span: all` child cuts the content into segments; each segment
 * balances on its own (css-multicol-1 §7.1), so its column block-size is
 * ceil(T / N) and a taller child must continue in the next column. Until
 * wave 56 only the sole-flow-child shape was sliced; with content on both
 * sides of the spanner every child was placed whole
 * (css-multicol column-balancing-paged-001-print: the 288px boxes stayed in
 * column one and ran out below the container).
 *
 * The model is the one the run pass uses: all children stack once into a
 * continuous strip, and every visible band of it is one fragment (clip
 * rect + translation) for the caller's replay. The bands of different
 * segments never overlap in the strip, so each clip shows only its own.
 *
 * Pure geometry; twin of the SwiftUI MulticolSegmentSlices.swift, same
 * G-table in both test suites.
 */
internal object MulticolSegmentSlices {

    /** Strip offset per child, the bands to replay, and the container height. */
    data class Plan(
        val stripOffsetsPx: List<Int>,
        val fragments: List<FragmentGeometry.Fragment>,
        val containerBlockSizePx: Int
    )

    /**
     * The sliced plan, or null when no child is cut or the shape needs
     * break points this pass does not know. Null keeps the whole-child
     * placement of [MulticolSpannerFlow.plan].
     */
    fun plan(
        children: List<MulticolSpannerFlow.Child>,
        columnCount: Int,
        columnWidthPx: Int,
        columnGapPx: Int,
        containerWidthPx: Int
    ): Plan? {
        // One column cannot be sliced: its content overflows, uncut.
        if (columnCount < 2) return null
        // Without a spanner this is ordinary balancing, owned elsewhere.
        if (children.none { it.role == MulticolSpannerFlow.Role.SPANNER }) return null
        // Abspos anchors would be replayed into every column, and forced
        // breaks own whole columns (the chunk walk of the spanner plan).
        if (children.any {
                it.role != MulticolSpannerFlow.Role.SPANNER && it.role != MulticolSpannerFlow.Role.FLOW
            }) return null
        val offsets = ArrayList<Int>(children.size)
        val fragments = ArrayList<FragmentGeometry.Fragment>()
        // Next free position in the strip, and in the container.
        var strip = 0
        var top = 0
        var cut = false
        var i = 0
        while (i < children.size) {
            val child = children[i]
            if (child.role == MulticolSpannerFlow.Role.SPANNER) {
                // §6.1: full container width, at the current flow bottom.
                val h = maxOf(0, child.heightPx)
                // Overflow of a spanner paints over the columns below it.
                if (child.reachPx > h) return null
                offsets += strip
                if (h > 0) fragments += FragmentGeometry.Fragment(
                    columnIndex = 0, clipLeft = 0, clipTop = top,
                    clipWidth = containerWidthPx, clipHeight = h,
                    translateX = 0, translateY = top - strip
                )
                strip += h
                top += h
                i++
                continue
            }
            // The segment [i, j): the children up to the next spanner.
            var j = i
            while (j < children.size && children[j].role == MulticolSpannerFlow.Role.FLOW) j++
            val segment = children.subList(i, j)
            // Where each child starts, from the top of the segment.
            val starts = segment.runningFold(0) { y, c -> y + maxOf(0, c.heightPx) }
            // The segment ends with its paint (css-break-3 §4: overflow and
            // absolute boxes are cut like the box around them).
            val total = segment.indices.maxOf { starts[it] + segment[it].reachPx }
            // §7.1 balance: ceil(T / N), exactly the spanner plan's H.
            val columnHeight = (total + columnCount - 1) / columnCount
            if (segment.indices.any { crosses(starts[it], segment[it].reachPx, columnHeight) }) {
                // Several children balance at their edges and line boxes, not
                // at T / N; only one box of known content is an exact slice:
                // its height is declared, or its overflow is proven.
                if (j - i > 1 || (!child.explicitBlockSize && child.reachPx <= child.heightPx)) return null
                cut = true
            }
            // A moved box can paint where no band of the strip shows it.
            if (columnHeight > 0 && segment.indices.any { k ->
                    segment[k].paint?.let {
                        !MulticolPositioned.stripShows(it, starts[k].toDouble(), columnHeight.toDouble())
                    } ?: false
                }) return null
            // Stack the segment in the strip, its paint included, so that the
            // bands of the next one show nothing of it …
            val stripTop = strip
            segment.indices.forEach { offsets += stripTop + starts[it] }
            strip += total
            // … and show it as one band per column, below the last spanner.
            if (total > 0) FragmentGeometry.fragmentGeometry(
                childBlockSizePx = total, columnBlockSizePx = columnHeight,
                columnWidthPx = columnWidthPx, columnGapPx = columnGapPx, columnCount = columnCount
            ).forEach {
                fragments += it.copy(
                    clipTop = top, translateY = top - stripTop + it.translateY,
                    // The last band ends with the segment: a full one would also
                    // show the first rows of what follows in the strip.
                    clipHeight = minOf(columnHeight, total - it.columnIndex * columnHeight)
                )
            }
            top += columnHeight
            i = j
        }
        // Nothing cut: the whole-child placement already draws this right.
        return if (cut) Plan(offsets, fragments, top) else null
    }

    /** The first baseline of the container (css-align-3 §9.1): that of the first
     *  child with a line, where the replay shows it. [baselines] are the children's
     *  own, null without a line. The strip's positions are not the painted ones, so
     *  Compose's inherited value would be wrong (WPT css-multicol/baseline-006). */
    fun firstBaseline(plan: Plan, baselines: List<Int?>): Int? {
        val index = baselines.indexOfFirst { it != null }.takeIf { it >= 0 } ?: return null
        val y = plan.stripOffsetsPx[index] + baselines[index]!!
        val band = plan.fragments.firstOrNull { y + it.translateY in it.clipTop until it.clipTop + it.clipHeight }
        return band?.let { y + it.translateY }
    }

    /** True when a child of height [h] at [y] spans a multiple of [columnHeight]. */
    private fun crosses(y: Int, h: Int, columnHeight: Int): Boolean =
        // Column of the first pixel against column of the last one.
        h > 0 && y / columnHeight != (y + h - 1) / columnHeight
}
