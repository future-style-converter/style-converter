// Wave 57 lane L7 (U2-strip-per-column, U3-painted-extent) — what a multicol
// container composes in WPT capture. Moved out of ComponentRenderer, which
// keeps one call: the decisions belong to the columns folder.
package com.styleconverter.runtime.columns

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.spacing.ChUnitMetrics
import com.styleconverter.runtime.spacing.resolveToDp
import com.styleconverter.runtime.spacing.usesChUnit
import com.styleconverter.runtime.typography.text.VerticalInlineAxis

/**
 * The container as the columns lay it out.
 *
 * @param component the container, with the children to compose
 * @param childSpecs the role of each child for the layout; null without children
 * @param overflowing the ids of the boxes whose overflow the column slices need
 *   whole ([LocalMulticolOverflowingBoxes])
 */
internal data class MulticolCaptureContent(
    val component: IRComponent,
    val childSpecs: List<MulticolSpannerFlow.ChildSpec>?,
    val overflowing: Set<String>
) {
    companion object {

        /** The content of [component]; outside [capture] the container as it is. */
        fun of(component: IRComponent, capture: Boolean): MulticolCaptureContent {
            // Text and blocks as one column strip, or null for any other shape.
            val strip = if (capture) MulticolRunStrip.resolve(component) else null
            // A strip composes its children with their used heights, and every
            // block of it may be cut by a column edge.
            if (strip != null) return MulticolCaptureContent(
                component.copy(children = strip.children), strip.specs, strip.children.map { it.id }.toSet())
            // A spanner one level down is lifted first, then the absolute boxes
            // of a column get their static place.
            val composed = if (capture)
                MulticolPositioned.placingStatics(MulticolDescendantSpanner.resolve(component))
            else component
            val specs = composed.children?.let {
                MulticolSpannerFlow.specsFor(it, !composed._text.isNullOrEmpty())
            }
            return MulticolCaptureContent(composed, specs,
                if (capture) MulticolPositioned.overflowingBoxes(composed, specs) else emptySet())
        }

        /**
         * [config] with the used value of a `normal` gap: 1em in a multicol
         * container (css-align-3 §8). A declared gap, and every render outside
         * [capture], keeps its config.
         */
        fun withNormalGap(config: MultiColumnConfig, component: IRComponent, capture: Boolean): MultiColumnConfig =
            if (!capture || config.columnGap != null) config
            else config.copy(columnGap = declaredGap(component.properties)
                ?: DynamicValueResolver.fontSizePxOf(component.properties)?.dp)

        /**
         * Wave 58 (L25 U7) — a declared gap in a unit the px reader leaves out
         * (`column-gap: 1ch`), or null for `normal` and for no declaration. WPT
         * css-overflow/line-clamp/discard/discard-multicol-001…-004: the gap fell
         * back to 1em and the second and third columns stood too far right.
         */
        internal fun declaredGap(properties: List<IRProperty>): Dp? {
            val gap = extractLength(properties.lastOrNull { it.type == "ColumnGap" }?.data)
            // A percentage needs the container's width, which this step has not.
            if (gap !is LengthValue.Relative || gap.unit == LengthUnit.PERCENT) return null
            val config = StyleApplier.extractConfig(properties.map { it.type to it.data })
            val base = StyleApplier.buildSpacingContext(config, wptCaptureMode = true)
            // The builder measures "0" for sizing values only (TableBoxTree does the same).
            val ctx = if (!usesChUnit(gap)) base else base.copy(chAdvancePx = ChUnitMetrics.measure(
                config.typography.fontFamily, base.fontSizePx,
                VerticalInlineAxis.chAdvanceIsVertical(config.writingMode.writingMode, config.writingMode.textOrientation)))
            return resolveToDp(gap, ctx).takeIf { it.value.isFinite() && it.value >= 0f }
        }
    }
}
