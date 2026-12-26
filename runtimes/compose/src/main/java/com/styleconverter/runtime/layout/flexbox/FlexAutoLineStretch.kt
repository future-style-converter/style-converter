package com.styleconverter.runtime.layout.flexbox

// Wave 58 (lane L25, U3) — items stretch to the line of an AUTO-height row.
//
// css-flexbox-1 §9.4 step 8: without a definite container height the line is as
// high as its highest item; step 11 then gives that height to every stretched
// item. FlexCrossStretch stands down there, because `fillMaxHeight` in a Row
// without a height fills what is left of the canvas. WPT css-writing-modes/
// flexbox_align-items-stretch-writing-modes: two items of 50 px beside items of
// 100 px stayed 50 px high.
//
// This modifier, chained innermost on the Row, hands the Row its line height as
// the maximum, and a stretched item fills that maximum. When a descendant
// cannot answer the probe (IntrinsicChannel) nothing is bounded and nothing is
// filled: the picture stays as it was.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.layout.IntrinsicChannel

class FlexAutoLineStretch {

    /** The probe was refused. A subtree refuses always or never, so a plain
     *  field is enough: the Row's pass writes it before its items read it. */
    private var refused = false

    /** Chain this innermost on the Row that [engages]. */
    fun lineHeight(modifier: Modifier): Modifier = modifier.then(lineHeightStep())

    /** The step alone, for the test that counts its queries. */
    internal fun lineHeightStep(): LayoutModifier = LineHeight()

    /**
     * A class, not `Modifier.layout`: the default intrinsic methods of a layout
     * lambda re-run the measure block, which here makes TWO queries of the Row
     * (the probe and the measure). Rows inside rows then cost about 3.4 times
     * more per level. The Row's own intrinsic size already is the line, so each
     * query is passed on once and the cost is linear in the nesting depth.
     */
    private inner class LineHeight : LayoutModifier {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val probed = IntrinsicChannel.probe("FlexAutoLineStretch",
                "the height of an auto-height flex line was not measured; its items keep their own heights") {
                measurable.maxIntrinsicHeight(constraints.maxWidth)
            }
            refused = probed == null
            val placeable = measurable.measure(lineConstraints(constraints, probed))
            return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }

        override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
            measurable.minIntrinsicWidth(height)

        override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
            measurable.maxIntrinsicWidth(height)

        override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
            measurable.minIntrinsicHeight(width)

        override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
            measurable.maxIntrinsicHeight(width)
    }

    /** A stretched item of that Row: as high as the line (§9.4 step 11). */
    fun fillLine(modifier: Modifier): Modifier = modifier.layout { measurable, constraints ->
        // The intrinsic probe itself comes through here without a height.
        val fills = !refused && constraints.hasBoundedHeight
        val placeable = measurable.measure(
            if (fills) constraints.copy(minHeight = constraints.maxHeight) else constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    companion object {

        /**
         * Does this single-line row need its line height measured? Only when an
         * item stretches and another in-flow item can be higher than it.
         *
         * @param containerCrossDefinite the row declares a height: FlexCrossStretch
         *   already has a target.
         */
        fun engages(
            container: IRComponent,
            containerCrossDefinite: Boolean,
            isOutOfFlow: (List<IRProperty>) -> Boolean,
            hasDefiniteHeight: (List<IRProperty>) -> Boolean,
        ): Boolean {
            if (containerCrossDefinite) return false
            val items = container.children.orEmpty()
                .map { it.properties }
                .filter { !isOutOfFlow(it) && FlexCrossStretch.childGeneratesBox(it) }
            if (items.size < 2) return false
            val stretch = FlexCrossStretch.containerAlignItemsStretches(container.properties)
            return items.any { item ->
                FlexCrossStretch.effectiveStretch(
                    alignSelf = ItemPlacementExtractor.extract(item).alignSelf,
                    rowAxis = true,
                    containerItemsStretch = stretch,
                    containerCrossDefinite = true,
                    childCrossDefinite = hasDefiniteHeight(item),
                    childIsOutOfFlow = false,
                    childGeneratesBox = true,
                )
            }
        }

        /** The Row's constraints with the line height as its maximum; unchanged
         *  when [probedPx] is null (refused). A minimum from outside (min-height,
         *  a stretched row) raises the line (§9.4 step 8). */
        internal fun lineConstraints(incoming: Constraints, probedPx: Int?): Constraints =
            if (probedPx == null) incoming
            else incoming.copy(maxHeight = probedPx.coerceIn(incoming.minHeight, incoming.maxHeight))
    }
}
