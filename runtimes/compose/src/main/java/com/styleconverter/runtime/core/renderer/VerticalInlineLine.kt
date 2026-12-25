package com.styleconverter.runtime.core.renderer

// Wave 57 (lane L6, U2) — a check box or radio button and its label on ONE
// vertical line.
//
// Inline-level boxes follow each other along the INLINE axis, which runs down
// in a vertical mode (css-writing-modes-4 §6). The vertical block flow put the
// control and its `<label>` side by side instead (css-writing-modes/forms/
// {checkbox,radio}-appearance-native-vertical-*-baseline.optional).
//
// Scope, on purpose narrow: `vertical-rl`/`-lr`, ltr, no own text, and only
// such controls and bare text leaves as children. Everything else keeps its
// flow. SwiftUI twin: Renderer/VerticalInlineLine.swift.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.LocalInlineAtomRunMember
import com.styleconverter.runtime.layout.UAWidgetIntrinsics
import com.styleconverter.runtime.typography.text.DirectionValue
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.TextOrientationValue
import com.styleconverter.runtime.typography.text.WritingModeValue
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

internal object VerticalInlineLine {

    /** Side of a check box or radio button, HTML UA sheet. */
    const val CONTROL_PX = 13.0

    /**
     * How far a sideways line box reaches to the left of its alphabetic
     * baseline, as a share of its thickness: descent plus half the leading.
     * Taken from the strut the inline rows use (4 of 20 px).
     *
     * LIMIT: that strut is the reference page's default face at 16 px with
     * `line-height: normal`. Any other face, or a declared line-height, puts its
     * baseline elsewhere in the line; the size alone scales with the thickness.
     */
    private const val UNDER_SHARE = UAWidgetIntrinsics.STRUT_DESCENT_PX /
        (UAWidgetIntrinsics.STRUT_ASCENT_PX + UAWidgetIntrinsics.STRUT_DESCENT_PX)

    /** One child: a control with its UA margins, or a label (all zero). */
    data class Item(
        val control: Boolean,
        val top: Double = 0.0,
        val bottom: Double = 0.0,
        val left: Double = 0.0,
        val right: Double = 0.0,
        /** A label's negative block-side margins: drawn as an offset by its own
         *  margin modifier, so only the room they give back is counted here. */
        val pull: Double = 0.0,
        /** The collapsed white space between this child and the next. */
        val space: Double = 0.0,
    )

    /** The line of a container: its children, and which baseline they share. */
    data class Line(val items: List<Item>, val central: Boolean)

    /** Where each child goes, and how big the line is. */
    data class Placement(val x: List<Int>, val y: List<Int>, val width: Int, val height: Int)

    /** The line of [component] (its merged properties), or null when the
     *  container is not one of the covered shape. */
    fun of(component: IRComponent): Line? {
        val children = component.children.orEmpty()
        if (children.isEmpty() || !component._text.isNullOrEmpty()) return null
        val axis = TextExtractor.extractWritingModeConfig(component.properties.map { it.type to it.data })
        if (axis.writingMode != WritingModeValue.VERTICAL_RL &&
            axis.writingMode != WritingModeValue.VERTICAL_LR) return null
        // rtl starts at the bottom; no corpus line of this shape does.
        if (axis.direction == DirectionValue.RTL) return null
        val items = children.mapIndexed { i, child -> item(child, last = i == children.lastIndex) ?: return null }
        if (items.none { it.control }) return null
        // css-writing-modes-4 §4.3: `sideways` keeps the alphabetic baseline,
        // every other orientation aligns on the central one.
        return Line(items, central = axis.textOrientation != TextOrientationValue.SIDEWAYS)
    }

    /** One child as an [Item], or null when it is neither kind. */
    private fun item(child: IRComponent, last: Boolean): Item? {
        val kind = ComponentRenderer.atomKindOf(child)
        val space = if (!last && child.role == "ws-after") UAWidgetIntrinsics.ATOM_GAP_PX else 0.0
        // A control with its own style is not the UA box measured here.
        if (kind == UAWidgetIntrinsics.Kind.CHECKBOX && child.properties.isEmpty()) {
            return Item(control = true, top = 3.0, bottom = 3.0, left = 4.0, right = 3.0, space = space)
        }
        if (kind == UAWidgetIntrinsics.Kind.RADIO && child.properties.isEmpty()) {
            return Item(control = true, top = 3.0, bottom = 0.0, left = 5.0, right = 3.0, space = space)
        }
        if (!VerticalInlineLeaf.isInline(child)) return null
        // Out of flow: takes no place on the line.
        if (child.properties.any { it.type == "Position" || it.type == "Float" }) return null
        fun negative(type: String): Double =
            min(0f, ValueExtractors.extractDp(child.properties.lastOrNull { it.type == type }?.data)?.value ?: 0f)
                .toDouble()
        return Item(control = false, pull = negative("MarginTop") + negative("MarginBottom"), space = space)
    }

    /** Children one below the other, aligned on the shared baseline. */
    fun place(line: Line, widths: List<Double>, heights: List<Double>): Placement {
        // How far each child reaches left and right of the baseline.
        val under = line.items.mapIndexed { i, item ->
            when {
                line.central -> item.left + widths[i] / 2
                // A replaced box stands with its margin edge on the baseline.
                item.control -> item.left
                else -> widths[i] * UNDER_SHARE
            }
        }
        val left = under.maxOrNull() ?: 0.0
        val right = line.items.indices.maxOfOrNull { i ->
            line.items[i].left + widths[i] + line.items[i].right - under[i]
        } ?: 0.0
        val x = ArrayList<Int>()
        val y = ArrayList<Int>()
        var cursor = 0.0
        line.items.forEachIndexed { i, item ->
            x += whole(left - under[i] + item.left)
            y += whole(cursor + item.top)
            cursor += item.top + heights[i] + item.bottom + item.pull + item.space
        }
        return Placement(x, y, whole(left + right), whole(max(0.0, cursor)))
    }

    /** Nearest pixel, halves up for negatives too (Swift rounds those away). */
    private fun whole(v: Double): Int = floor(v + 0.5).toInt()
}

/** The line as a layout: [content] must emit one child per item, in order. */
@Composable
internal fun VerticalInlineLineLayout(
    line: VerticalInlineLine.Line,
    modifier: Modifier,
    content: @Composable () -> Unit,
) = Layout(
    // The controls sit on this line, so they bring no line box of their own.
    content = { CompositionLocalProvider(LocalInlineAtomRunMember provides true) { content() } },
    modifier = modifier,
) { measurables, constraints ->
    val density = 1.dp.toPx().toDouble()
    val side = (VerticalInlineLine.CONTROL_PX * density).toInt()
    // Unbounded labels: a line of text takes its own width and length.
    val placed = measurables.take(line.items.size).mapIndexed { i, m ->
        m.measure(if (line.items[i].control) Constraints.fixed(side, side) else Constraints())
    }
    // Same arithmetic in CSS px, whatever the density.
    val at = VerticalInlineLine.place(
        line.copy(items = line.items.take(placed.size)),
        placed.map { it.width / density }, placed.map { it.height / density })
    layout(
        constraints.constrainWidth((at.width * density).toInt()),
        constraints.constrainHeight((at.height * density).toInt()),
    ) {
        placed.forEachIndexed { i, p -> p.place((at.x[i] * density).toInt(), (at.y[i] * density).toInt()) }
    }
}
