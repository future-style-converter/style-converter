package com.styleconverter.runtime.spacing

// Wave 58 — what a negative top or bottom margin does to the space a box takes.
//
// In CSS the margin box is what a parent stacks (CSS 2.1 §8.1, §10.6.3), so a
// negative margin makes it SMALLER than the border box: `margin-top: -15px`
// moves the box up and lets its follower up with it, and `margin-bottom:
// -100px` leaves the box where it is and slides its follower over it.
// The runtime only moved the box (Modifier.offset), and by the bottom margin
// too: css-cascade/unset-val-001's green underlay, `margin-bottom: -100px`,
// stood 100 px below the red square it has to cover.
//
// So the box reports its height plus both negative margins, and stands at the
// top one, as the outermost step of its chain (MarginApplier.applyBlockPull).
// A parent that asks for a height asks for the MARGIN box, so the box
// itself is offered the difference on top (a 35 px box in a 20 px table row
// stays 35 px high).
//
// LIMIT: a box cannot report less than nothing. Pulled by more than its own
// height it takes no space, and its followers lose the rest of the pull. The
// page's own roots do not have this limit (harness NegativeRootGaps.kt).
// Twin: SwiftUI MarginApplier, whose negative `.padding` does the same.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

internal object NegativeBlockMargin {

    /** The largest finite height Compose `Constraints` can hold (18 bits less the
     *  infinity mark); beside a width above 8190 px even less fits, which
     *  `fitPrioritizingWidth` sees to. */
    private const val MAX_PX = 262142L

    /** The height reported for a box [heightPx] high; [topPx] and [bottomPx] are ≤ 0. */
    fun reportedHeight(heightPx: Int, topPx: Int, bottomPx: Int): Int =
        // In Long: two extreme margins must not wrap around Int.
        (heightPx.toLong() + topPx + bottomPx).coerceAtLeast(0L).toInt()

    /**
     * What the box itself is offered when its margin box is offered [margin].
     * The sum is bounded: `padding-bottom: 99999px; margin-bottom: -99999px` at
     * density 3 asks for 302397 px, and Constraints throws above 262142.
     */
    fun offered(margin: Constraints, topPx: Int, bottomPx: Int): Constraints {
        val more = -(topPx.toLong() + bottomPx)
        fun grow(px: Int): Int = (px + more).coerceIn(0L, MAX_PX).toInt()
        // No minimum stays no minimum: only a real demand grows.
        val minHeight = if (margin.minHeight == 0) 0 else grow(margin.minHeight)
        val maxHeight = if (margin.hasBoundedHeight) grow(margin.maxHeight) else Constraints.Infinity
        val fit = Constraints.fitPrioritizingWidth(margin.minWidth, margin.maxWidth, minHeight, maxHeight)
        val cut = margin.hasBoundedHeight && fit.maxHeight < margin.maxHeight + more
        return if (cut) fit.copy(maxHeight = Constraints.Infinity) else fit
    }

    /** The margin step for the negative parts [top] and [bottom] (both ≤ 0). */
    fun modifier(top: Dp, bottom: Dp): Modifier =
        if (top.value == 0f && bottom.value == 0f) Modifier
        else Modifier.layout { measurable, constraints ->
            val topPx = top.roundToPx()
            val bottomPx = bottom.roundToPx()
            val box = measurable.measure(offered(constraints, topPx, bottomPx))
            layout(box.width, reportedHeight(box.height, topPx, bottomPx).coerceAtLeast(constraints.minHeight)) {
                box.place(0, topPx)
            }
        }
}
