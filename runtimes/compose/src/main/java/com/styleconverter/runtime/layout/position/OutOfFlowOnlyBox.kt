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
// Wave 58 (L2 U2) — every relative box, not only a transformed one, and also
// the box that has in-flow children beside the absolute ones: there the
// absolute child is taller than the flow and the box grew to it (css-multicol/
// column-balancing-with-span-and-oof-001: 200 px for 100 px of flow, so the
// proof of its painted extent no longer matched). See [autoHeight].

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

object OutOfFlowOnlyBox {

    /** Any of these can give the box a height of its own → keep today's. */
    private val HEIGHT_TYPES = setOf(
        "Height", "BlockSize", "MinHeight", "MinBlockSize", "AspectRatio",
    )

    /**
     * Is the height of this relative box the height of its in-flow content?
     * Then an absolute child must report no height to it.
     */
    fun autoHeight(properties: List<IRProperty>): Boolean {
        // `auto` is the one height keyword that leaves the box content-sized.
        if (properties.any { p ->
                p.type in HEIGHT_TYPES &&
                    ValueExtractors.extractKeyword(p.data)?.lowercase() != "auto"
            }
        ) return false
        // `position: relative` only: an out-of-flow container can also be
        // sized by its insets, a static one never reaches this branch unless
        // it is a 3D context (backface-visibility-hidden-001, passing).
        return properties.lastOrNull { it.type == "Position" }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() } == "RELATIVE"
    }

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
    ): Boolean =
        // Only in-flow content makes an auto height non-zero.
        !hasText && childrenOutOfFlow.isNotEmpty() && childrenOutOfFlow.all { it } && autoHeight(properties)

    /** Measures as usual, reports height 0, paints unclipped from the top. */
    fun zeroHeight(): Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        // A minimum the parent insists on still wins, as for any box.
        layout(placeable.width, constraints.minHeight) { placeable.place(0, 0) }
    }
}
