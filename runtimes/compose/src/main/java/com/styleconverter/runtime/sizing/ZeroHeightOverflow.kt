package com.styleconverter.runtime.sizing

// Wave 56 (lane L11, U5-definite-height) — the content of a block whose used
// height is ZERO still lays out at its own height and overflows.
//
// `Modifier.height(0.dp)` hands the children a maximum height of 0, and a
// child's `Modifier.height(100.dp)` is coerced into it, so the child vanishes.
// CSS does the opposite: a definite height is used as declared and the excess
// is painted outside the parent (`overflow: visible`, css-overflow-3 §3).
// Measured on css-view-transitions/empty-render-target-capture: a 100×100
// green box in a 0×0 block is missing on Android only (0.9565). The width axis
// has had this rule since wave 12 (ExactWidthOverflow).
//
// Scope: a parent of exactly 0px, not every parent shorter than its child.
// The general rule would touch about 75 passing cells whose layout paths
// (multicol fragments, scrollers, flex shrink) rely on the clamp; at 0px the
// clamp has nothing to keep, because the content is gone. Corpus carriers: the
// one test above — the other 0px parents hold floats, spanners or multicol
// content, which the gate leaves to their own layout code.
//
// Wave 56 (repair R1) — a box that holds only TEXT needs the rule too. The text
// node is coerced to 0px as well, and its layer is then recorded on a canvas
// 0px high: Compose's TextLayout.paint asks `Canvas.getClipBounds` first and
// draws nothing when the clip is empty, whatever the overflow setting. Any
// height above 0 paints all lines, so again only 0px is special. Measured on
// css-pseudo/first-letter-list-item-dynamic-001: its "X" floats inside a div
// that is therefore 0px high; web and iOS painted the X, Android nothing.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonPrimitive

internal object ZeroHeightOverflow {

    /**
     * Does [component], with the resolved list [properties], need the rule?
     * [insideMulticol]: any multi-column ancestor. Fragmentation decides the
     * place of overflowing content there, so the box is left alone.
     */
    fun applies(properties: List<IRProperty>, component: IRComponent, insideMulticol: Boolean): Boolean {
        if (insideMulticol) return false
        if (exactPx(properties, "Height") != 0.0) return false
        // Only block flow stacks children by their own heights.
        if (keyword(properties, "Display") !in setOf(null, "BLOCK", "FLOW_ROOT")) return false
        // A clipping box hides its overflow, so nothing is missing.
        if (listOf("OverflowX", "OverflowY").any { keyword(properties, it) !in setOf(null, "VISIBLE") }) return false
        if (properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" }) return false
        // Text only: its lines have their own height. A vertical run is left
        // alone, because its line length is measured against the height.
        if (component.children.isNullOrEmpty()) return !component._text.isNullOrBlank() &&
            keyword(properties, "WritingMode") in setOf(null, "HORIZONTAL_TB")
        val flow = component.children.orEmpty().filter {
            keyword(it.properties, "Position") !in setOf("ABSOLUTE", "FIXED")
        }
        // Wave 58 (L9 U4) — the same for a box in flow that holds only absolute
        // boxes: they are measured under its 0px too when an ancestor places
        // them. Measured on anchor-function-chain-pseudo-elements, whose five
        // squares were missing on Android only. A positioned box measures its
        // own absolute children without a limit already.
        if (flow.isEmpty()) return keyword(properties, "Position") in setOf(null, "STATIC") &&
            component.children.orEmpty().all { c ->
                (exactPx(c.properties, "Height") ?: 0.0) > 0.0 &&
                    listOf("Left", "Top").all { side -> exactPx(c.properties, side) != null }
            }
        // Every in-flow child must state its own px height: an unbounded
        // measure would change the answer of a percentage or a fill.
        return flow.all { c ->
            (exactPx(c.properties, "Height") ?: 0.0) > 0.0 &&
                keyword(c.properties, "Float") in setOf(null, "NONE") &&
                keyword(c.properties, "ColumnSpan") in setOf(null, "NONE")
        }
    }

    /** The content's constraints: no height limit when the box is 0 high. */
    fun contentConstraints(c: Constraints): Constraints =
        if (c.maxHeight == 0) c.copy(maxHeight = Constraints.Infinity) else c

    private fun exactPx(p: List<IRProperty>, type: String): Double? =
        (p.lastOrNull { it.type == type }?.let { extractLength(it.data) } as? LengthValue.Exact)?.px

    private fun keyword(p: List<IRProperty>, type: String): String? =
        (p.lastOrNull { it.type == type }?.data as? JsonPrimitive)
            ?.takeIf { it.isString }?.content?.uppercase()?.replace('-', '_')
}

/**
 * The modifier: chained INNERMOST, below `height(0.dp)`. The content measures
 * without a height limit and is placed at the top edge; the box still reports
 * 0, so siblings do not move. Compose does not clip, so the excess paints.
 */
internal fun Modifier.zeroHeightOverflow(): Modifier =
    contentOverflow(ZeroHeightOverflow::contentConstraints)

/**
 * Wave 57 (L7) — the same for a box of ANY height. Only for boxes a multicol
 * container names (LocalMulticolOverflowingBoxes): their overflow is cut at
 * the column edges, so it has to exist first.
 */
internal fun Modifier.openHeightOverflow(): Modifier =
    contentOverflow { it.copy(minHeight = 0, maxHeight = Constraints.Infinity) }

/** Measures the content under [content] of the box's limits; the box keeps its size. */
private fun Modifier.contentOverflow(
    content: (Constraints) -> Constraints
): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(content(constraints))
    layout(
        placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth),
        placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight),
    ) { placeable.placeRelative(0, 0) }
}
