package com.styleconverter.runtime.page

// Wave 58 — NEGATIVE gaps between the composed canvas's stacked roots.
//
// A negative `margin-top` was painted as an offset of the box alone, so its
// slot stayed where it was and every later root kept its place:
// css-flexbox/align-self-003 lays a green strip over a red square with
// `margin-top: -100px` and closes the square with the NEXT strip, which stood
// 100 px too low and left 25 px of red. CSS 2.1 §8.3.1 makes the margin part of
// the gap, so everything after it moves up as well.
//
// A Column cannot hold a negative Spacer, and shortening the box itself loses
// the rest when the pull is larger than the box (here 100 px on a 25 px box).
// So the pulls are summed up: each root is drawn moved up by the pulls above
// it, and the stack reports its height less all of them.
// Twin: `UABlockMargin.splitPulls` (SwiftUI ComposedRootStack.swift).

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor

/** The stack's gaps with the negative ones taken out: [gapsPx] keeps the
 *  `roots + 1` shape and is never negative, [shiftPx] is how far each root
 *  moves (0 or negative), [totalPx] what the whole stack loses. */
internal data class RootGapPulls(val gapsPx: List<Float>, val shiftPx: List<Float>, val totalPx: Float)

/** Split [gaps] (`roots + 1` entries, may be negative) into [RootGapPulls]. */
internal fun splitNegativeGaps(gaps: List<Float>): RootGapPulls {
    var pull = 0f
    // The running sum up to and including the gap above each root.
    val shift = gaps.dropLast(1).map { gap -> pull += minOf(gap, 0f); pull }
    // The gap below the last root shortens the page but moves no root.
    val total = pull + minOf(gaps.last(), 0f)
    return RootGapPulls(gaps.map { maxOf(it, 0f) }, shift, total)
}

/**
 * The z-index a shifted root's wrapper has to carry. The runtime puts
 * `Modifier.zIndex` on the root's own node, which orders it among its siblings
 * only; inside [PulledRoot]'s Box it has none. No positioned or flex condition:
 * the runtime has none either (PositionConfig.hasPosition), so the order of
 * the roots stays what it is without a shift. 0 for `auto`.
 */
internal fun pulledRootZ(properties: List<IRProperty>): Float =
    (ItemPlacementExtractor.zIndex(properties) ?: 0).toFloat()

/** [content] drawn [shiftPx] higher at stack level [z]; without a shift no node is added. */
@Composable
internal fun PulledRoot(shiftPx: Float, z: Float, content: @Composable () -> Unit) {
    if (shiftPx == 0f) content()
    // The minimum passes through: a row member keeps its exact size.
    else Box(pulledRootModifier(shiftPx, z), propagateMinConstraints = true) { content() }
}

/** The wrapper's chain: the z-index first, on the node the stack orders (0 adds nothing). */
internal fun pulledRootModifier(shiftPx: Float, z: Float): Modifier =
    (if (z == 0f) Modifier else Modifier.zIndex(z)).offset(y = shiftPx.dp)

/** The stack's reported height less its pulls; identity without any. */
internal fun Modifier.shortenedByPulls(totalPx: Float): Modifier =
    if (totalPx == 0f) this
    else layout { measurable, constraints ->
        val stack = measurable.measure(constraints)
        val height = (stack.height + totalPx.dp.roundToPx()).coerceAtLeast(constraints.minHeight)
        layout(stack.width, height) { stack.place(0, 0) }
    }
