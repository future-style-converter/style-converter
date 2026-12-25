package com.styleconverter.runtime.layout.position

// Wave 56 (lane L10, U6) — the height of an auto-height box whose children
// are all out of flow is ZERO (CSS 2.1 §10.6.3 counts in-flow children only).
//
// The positioned-container branch of ComponentRenderer hosts its children in
// a Box, and each out-of-flow child reports its own size to it
// (absposOverflowMeasure), so the Box grew to the tallest child. Normally
// that is invisible — nothing paints there — but a transform measures its
// origin from the box: css-transforms/css-scale-of-clip-path (`scale(.25)`
// around two 671 px tall absolute circles) scaled about y = 335.5 instead of
// y = 0 and drew everything 251 px too low.
//
// Deliberately NOT applied without a transform. 27 other scored tests have
// an auto-height relative box with only absolute children; for them the
// change would move following siblings, which nobody has measured.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.transforms.TransformExtractor

object OutOfFlowOnlyBox {

    /** Any of these can give the box a height of its own → keep today's. */
    private val HEIGHT_TYPES = setOf(
        "Height", "BlockSize", "MinHeight", "MinBlockSize", "AspectRatio",
    )

    /**
     * Must this container report a zero content height?
     *
     * @param hasText the container also paints a text run of its own (which
     *   IS in flow and gives it a height).
     * @param childrenOutOfFlow one flag per child.
     */
    fun collapses(
        properties: List<IRProperty>,
        hasText: Boolean,
        childrenOutOfFlow: List<Boolean>,
    ): Boolean {
        // Only in-flow content makes an auto height non-zero.
        if (hasText || childrenOutOfFlow.isEmpty() || childrenOutOfFlow.any { !it }) return false
        // `auto` is the one height keyword that leaves the box content-sized.
        if (properties.any { p ->
                p.type in HEIGHT_TYPES &&
                    ValueExtractors.extractKeyword(p.data)?.lowercase() != "auto"
            }
        ) return false
        // `position: relative` only: an out-of-flow container can also be
        // sized by its insets, a static one never reaches this branch unless
        // it is a 3D context (backface-visibility-hidden-001, passing).
        if (properties.lastOrNull { it.type == "Position" }
                ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() } != "RELATIVE"
        ) return false
        // A used transform is what makes the wrong height visible.
        return TransformExtractor.extractTransformConfig(properties.map { it.type to it.data }).hasTransform
    }

    /** Measures as usual, reports height 0, paints unclipped from the top. */
    fun zeroHeight(): Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        // A minimum the parent insists on still wins, as for any box.
        layout(placeable.width, constraints.minHeight) { placeable.place(0, 0) }
    }
}
