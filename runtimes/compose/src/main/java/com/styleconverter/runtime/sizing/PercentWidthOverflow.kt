package com.styleconverter.runtime.sizing

// Wave 59 (L4) — `width: 200%`. The box is twice as wide as its parent and
// overflows it at the end edge (css-sizing-3 §5.2.1, css-overflow-3 §3). The
// fillMaxWidth route stopped at 100%: filter-effects/backdrop-filter-image-
// size-filter-size-mismatch drew its 400px box 200px wide.
//
// Like exactWidth (ExactWidthOverflow.kt) the box is painted wide but REPORTS
// the width of the parent, so the parts that draw outside the sizing step ask
// [factor] for the painted width.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.transforms.TransformConfig
import com.styleconverter.runtime.transforms.TransformFunction
import kotlin.math.roundToInt

internal object PercentWidthOverflow {

    /** Painted width over reported width: 2 for `width: 200%`, 1 for every width that fits. */
    fun factor(sizing: SizingConfig): Float {
        val v = (sizing.width ?: sizing.inlineSize) as? LengthValue.Relative ?: return 1f
        // A bound on the same axis takes the clamp route (PercentSizeClamp).
        val bounded = listOf(sizing.minWidth, sizing.minInlineSize, sizing.maxWidth, sizing.maxInlineSize).any { it != null }
        return if (v.unit == LengthUnit.PERCENT && !bounded) maxOf(1f, v.value.toFloat() / 100f) else 1f
    }

    /**
     * [config] with every fraction of the element's own width written as a
     * fraction of the REPORTED width, which is what the transform node knows.
     */
    fun conjugate(config: TransformConfig, factor: Float): TransformConfig = if (factor == 1f) config else config.copy(
        originX = config.originX * factor,
        translateXFraction = config.translateXFraction?.times(factor),
        functions = config.functions.map {
            if (it is TransformFunction.Translate) it.copy(xFraction = it.xFraction * factor) else it
        },
    )
}

internal fun Modifier.percentWidthOverflow(factor: Float): Modifier = this.layout { measurable, constraints ->
    // Without a parent width a percentage behaves as auto (css-sizing-3 §5.2.1).
    if (!constraints.hasBoundedWidth) {
        val free = measurable.measure(constraints)
        return@layout layout(free.width, free.height) { free.placeRelative(0, 0) }
    }
    val target = (constraints.maxWidth * factor).roundToInt()
    val placeable = measurable.measure(constraints.copy(minWidth = target, maxWidth = target))
    // Start-anchored, and the parent is told its own width: exactWidth's contract.
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(0, 0) }
}
