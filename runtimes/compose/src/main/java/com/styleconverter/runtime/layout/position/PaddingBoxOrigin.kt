package com.styleconverter.runtime.layout.position

// Wave 58 (lane L2, U10) — insets count from the padding box.
//
// CSS 2.1 §10.1: the containing block of an absolute box is the PADDING box of
// its positioned ancestor. The slot that draws the child lies inside that box's
// padding, so `top: 0` in a box with `padding-top: 5px` stood 5 px too low
// (css-transforms/3d-rendering-context-and-z-ordering-001). An axis without an
// inset keeps the slot: its static position is in the content box (§10.6.4).
// The SwiftUI runtime lays these children over the padding box already.

import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.SpacingExtractor
import com.styleconverter.runtime.spacing.resolveToDp

internal object PaddingBoxOrigin {

    /**
     * How far [child] moves from the content corner its insets were counted
     * from, right and down in dp. [config]: the child's readable insets.
     */
    fun shift(container: List<IRProperty>, child: List<IRProperty>, config: PositionConfig, isRtl: Boolean): Pair<Float, Float> {
        // A fixed box has another containing block than this container, unless a
        // transform (or its like) made it one (css-transforms-1 §3; wave 59, L1).
        val holds = config.type == PositionType.ABSOLUTE ||
            (config.type == PositionType.FIXED && CanvasRootHoist.establishesTransformContainingBlock(container))
        if (!holds) return 0f to 0f
        val pad = SpacingExtractor.extractPaddingConfig(container.map { it.type to it.data }).resolve(isRtl)
        // A percentage has no known basis here and counts as nothing.
        val ctx = SpacingContext(percentIndefiniteAsZero = true)
        fun sized(vararg names: String) = child.any { it.type in names }
        fun axis(start: Any?, end: Any?, sized: Boolean, before: Float, after: Float): Float = when {
            // Both insets and no size: the box stretches between them, and
            // moving it would leave its other edge short. Not handled.
            start != null && end != null && !sized -> 0f
            start != null -> -before
            end != null -> after
            else -> 0f
        }
        return axis(config.resolvedStart, config.resolvedEnd, sized("Width", "InlineSize"),
            resolveToDp(pad.left, ctx).value, resolveToDp(pad.right, ctx).value) to
            axis(config.resolvedTop, config.resolvedBottom, sized("Height", "BlockSize"),
                resolveToDp(pad.top, ctx).value, resolveToDp(pad.bottom, ctx).value)
    }

    fun mount(container: List<IRProperty>, child: List<IRProperty>, config: PositionConfig, isRtl: Boolean): Modifier {
        val (x, y) = shift(container, child, config, isRtl)
        return if (x == 0f && y == 0f) Modifier else Modifier.absoluteOffset(x.dp, y.dp)
    }
}
