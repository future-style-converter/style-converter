package com.styleconverter.runtime.borders

// Wave 57 (lane L12, U2) — draws the frame FieldsetBox generates: the legend
// centred on the top border, the border's bands around it with a gap where the
// legend is, and the content below.
// Twin of iOS StyleEngine/borders/FieldsetFrame.swift.

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.sides.AllBordersConfig
import com.styleconverter.runtime.borders.sides.BorderSideApplier
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.FractionalStack
import com.styleconverter.runtime.spacing.BlockMarginCollapse
import kotlin.math.roundToInt

/** The frame's numbers, in px. */
internal data class FieldsetFrameMetrics(
    val top: Double,                                                            // border widths
    val right: Double,
    val bottom: Double,
    val left: Double,
    val padLeft: Double,                                                        // the legend starts after it
    val height: Double?,                                                        // border-box height, when declared
    val marginLeft: Double = 0.0,                                               // set for an auto-width fieldset only
    val marginRight: Double = 0.0,
    val padRight: Double = 0.0,
) {
    constructor(props: List<IRProperty>) : this(
        FieldsetValues.border(props, "Top"), FieldsetValues.border(props, "Right"),
        FieldsetValues.border(props, "Bottom"), FieldsetValues.border(props, "Left"),
        FieldsetValues.padding(props, "Left"), FieldsetValues.px(props, "Height"),
        FieldsetValues.px(props, "MarginLeft") ?: 0.0, FieldsetValues.px(props, "MarginRight") ?: 0.0,
        FieldsetValues.padding(props, "Right"),
    )

    /** The row the legend and the top border share. */
    fun rowHeight(legend: Double): Double = maxOf(top, legend)

    /** How far the top border moves down when the legend is taller than it.
     *  Whole px, as Chrome snaps border lines. */
    fun borderTop(legend: Double): Double = maxOf(0.0, (legend - top) / 2).roundToInt().toDouble()

    /** How far a legend thinner than the border moves down. */
    fun legendTop(legend: Double): Double = maxOf(0.0, (top - legend) / 2)
}

internal object FieldsetFrame {

    /** An empty box that paints only the given sides of the fieldset's border. */
    @Composable
    private fun Bands(all: AllBordersConfig, top: Boolean = false, end: Boolean = false, bottom: Boolean = false, start: Boolean = false) {
        val none = BorderSideConfig()
        val sides = AllBordersConfig(
            top = if (top) all.top else none, end = if (end) all.end else none,
            bottom = if (bottom) all.bottom else none, start = if (start) all.start else none,
        )
        Box(BorderSideApplier.applyBorders(Modifier.clipToBounds(), sides))
    }

    @Composable
    fun Render(component: IRComponent, modifier: Modifier = Modifier) {
        val props = component.properties
        val metrics = FieldsetFrameMetrics(props)
        val (legend, content) = component.children.orEmpty()
        // The inherited list supplies `currentcolor` for a border without a colour.
        val merged = ComponentRenderer.mergeInherited(props, ComponentRenderer.LocalInheritedProperties.current)
        val sides = BorderSideExtractor.extractBorderConfig(merged.map { it.type to it.data }, wptCaptureMode = true)
        val fill = ValueExtractors.extractColor(props.lastOrNull { it.type == "BackgroundColor" }?.data) ?: Color.Transparent
        val round = FieldsetRound.of(props)
        val gap = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0 to 0) }
        val legendWidth = FieldsetValues.staticWidth(legend)
        // Wave 58 (L2 U4): fractional edges, already rounded in place.
        val edges = FractionalStack.LocalSlots.current[component.id]
        Layout(
            modifier = modifier,
            content = {
                // Children 0…3: the background and the three pieces of the border.
                Box(round?.draw(fill, sides.top.color ?: Color.Black) { gap.value } ?: Modifier.background(fill))
                Bands(sides, top = round == null, start = round == null)
                Bands(sides, top = round == null, end = round == null)
                Bands(sides, start = round == null, end = round == null, bottom = round == null)
                // Nothing this box's parent decided about margins is meant for them.
                CompositionLocalProvider(
                    BlockMarginCollapse.LocalCollapsedMargin provides null,
                    ComponentRenderer.LocalBlockCollapsePlan provides null,
                ) {
                    // 4: shrink-to-fit, so the block width fill stays off.
                    CompositionLocalProvider(ComponentRenderer.LocalSelfAlignmentHandled provides true) {
                        Box { ComponentRenderer.RenderComponent(legend) }
                    }
                    // 5: an ordinary block between the side borders.
                    CompositionLocalProvider(ComponentRenderer.LocalSelfAlignmentHandled provides false) {
                        Box { ComponentRenderer.RenderComponent(content) }
                    }
                }
            },
        ) { boxes, constraints ->
            fun px(css: Double): Int = css.dp.roundToPx()                       // 1 CSS px is 1 dp
            val outer = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
            val before = px(metrics.marginLeft)                                 // where the border box starts
            val width = maxOf(0, outer - before - px(metrics.marginRight))
            val left = px(metrics.left)
            val start = px(metrics.left + metrics.padLeft)
            val inner = maxOf(0, width - left - px(metrics.right))
            // A legend with fixed content overflows a narrower fieldset, it does not shrink.
            val room = maxOf(inner, px(legendWidth ?: 0.0))
            val label = boxes[4].measure(Constraints(maxWidth = room))
            // `<legend align=center>` is `text-align` on the wire, and `justify-self` for a legend (HTML §15.3.13).
            val free = (width - start - px(metrics.right + metrics.padRight) - label.width).coerceAtLeast(0)
            val inset = start + when (FieldsetValues.keyword(legend.properties, "TextAlign")) { "CENTER" -> free / 2; "RIGHT" -> free; else -> 0 }
            val body = boxes[5].measure(Constraints(minWidth = inner, maxWidth = inner))
            val row = edges?.contentTop ?: maxOf(px(metrics.top), label.height)
            val top = edges?.borderTop ?: px(metrics.borderTop(label.height.toDp().value.toDouble()))
            val height = edges?.height ?: metrics.height?.let { px(it) } ?: (row + body.height + px(metrics.bottom))
            val gapEnd = inset + label.width                                    // the border resumes here
            if (round != null) gap.value = inset to gapEnd
            fun fixed(w: Int, h: Int) = Constraints.fixed(maxOf(0, w), maxOf(0, h))
            val ground = boxes[0].measure(fixed(width, height - top))
            val lead = boxes[1].measure(fixed(inset, row - top))
            val trail = boxes[2].measure(fixed(width - gapEnd, row - top))
            val below = boxes[3].measure(fixed(width, height - row))
            layout(outer, height) {
                ground.place(before, top)
                lead.place(before, top)
                trail.place(before + gapEnd, top)
                below.place(before, row)
                label.place(before + inset, edges?.legendTop ?: px(metrics.legendTop(label.height.toDp().value.toDouble())))
                body.place(before + left, row)
            }
        }
    }
}
