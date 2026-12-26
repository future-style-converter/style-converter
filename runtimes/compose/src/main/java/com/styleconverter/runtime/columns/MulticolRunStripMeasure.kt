// Wave 57 lane L7 (U2-strip-per-column) — the Compose layout of an admitted
// text-and-blocks strip. The caller's drawWithContent replays the strip once
// per column, as it does for every other sliced shape. SwiftUI does this in
// MulticolSliceWindows.
package com.styleconverter.runtime.columns

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints

/**
 * The ids of the boxes whose content may run past their declared height inside
 * a sliced container. Compose's `height()` would squeeze that content to the
 * box; the slices need it at full length (css-overflow-3 §3 `visible`).
 */
internal val LocalMulticolOverflowingBoxes = compositionLocalOf<Set<String>> { emptySet() }

internal object MulticolRunStripMeasure {

    /**
     * Measures and places a [MulticolRunStrip], or null when the container is
     * no such strip (then the caller's other passes run, unchanged).
     *
     * @param definiteBlockSize whether the constraints carry a declared height.
     * @param fragmentsBridge the measure-to-draw state; written only in the
     *   placement block, like every other pass here (B-RC6 contract).
     */
    fun MeasureScope.measureRunStrip(
        measurables: List<Measurable>,
        constraints: Constraints,
        childSpecs: List<MulticolSpannerFlow.ChildSpec>?,
        usedCount: Int,
        columnWidthPx: Int,
        gapPx: Int,
        definiteBlockSize: Boolean,
        fragmentsBridge: MutableState<List<FragmentGeometry.Fragment>>,
        logFallback: (String) -> Unit
    ): MeasureResult? {
        // Only the strip builder sets the item, on every spec or on none.
        val items = childSpecs?.mapNotNull { it.stripItem }.orEmpty()
        if (items.isEmpty() || constraints.maxWidth == Constraints.Infinity) return null
        // A list of another length would place the wrong things.
        if (items.size != measurables.size) {
            logFallback("column strip items/measurables mismatch (${items.size} vs ${measurables.size})")
            return null
        }
        // The proof is in CSS px (= dp), the layout in device px.
        val scaled = items.map { it.copy(flowPx = it.flowPx * density, inkPx = it.inkPx * density) }
        val plan = MulticolStripBalance.plan(
            scaled, usedCount, if (definiteBlockSize) constraints.maxHeight.toDouble() else null
        ) ?: run {
            logFallback("column strip: a line of text sits on a column edge; whole items placed")
            return null
        }
        val placeables = measurables.mapIndexed { index, measurable ->
            measurable.measure(constraints.copy(
                minWidth = 0,
                // A word wider than its column overflows it on one line.
                maxWidth = if (items[index].isLine) Constraints.Infinity else columnWidthPx,
                minHeight = 0, maxHeight = Constraints.Infinity
            ))
        }
        val fragments = plan.columnStartsPx.mapIndexed { column, start ->
            val x = column * (columnWidthPx + gapPx)
            FragmentGeometry.Fragment(
                columnIndex = column, clipLeft = x, clipTop = 0,
                // An overflowing word shows up to the middle of the gap.
                clipWidth = columnWidthPx + gapPx / 2, clipHeight = plan.columnHeightPx,
                translateX = x, translateY = -start
            )
        }
        // A declared height stays the box height when the columns are shorter.
        val height = if (definiteBlockSize) constraints.maxHeight else plan.columnHeightPx
        return layout(constraints.maxWidth, height) {
            fragmentsBridge.value = fragments
            // Every item once, on the strip; the replay shows it per column.
            placeables.forEachIndexed { index, item -> item.place(0, plan.offsetsPx[index]) }
        }
    }
}
