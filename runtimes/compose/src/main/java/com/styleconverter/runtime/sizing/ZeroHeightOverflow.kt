package com.styleconverter.runtime.sizing

// Wave 56 (lane L11, U5-definite-height) — the content of a block that is
// higher than the block still lays out at its own height and overflows.
//
// `Modifier.height(0.dp)` hands the children a maximum height of 0, and a
// child's `Modifier.height(100.dp)` is coerced into it, so the child vanishes.
// CSS does the opposite: a definite height is used as declared and the excess
// is painted outside the parent (`overflow: visible`, css-overflow-3 §3).
// Measured on css-view-transitions/empty-render-target-capture: a 100×100
// green box in a 0×0 block is missing on Android only (0.9565). The width axis
// has had this rule since wave 12 (ExactWidthOverflow).
//
// Wave 58 (lane L2, U3) — the same for a block of any px height whose content
// is known to be higher (ContentHeightFloor); until then only at 0px. A 100px
// box in a 100px block lost its 10px of borders (css-view-transitions/
// element-with-overflow), a 50px float in a 10px block 40 of its 50px
// (CSS2/floats-clear/adjoining-float-nested-forced-clearance-004).
//
// Wave 58 (lane L2, U9) — also for a box that clips: css-overflow/clip-002 moves
// a 100px child up by 20px in a 50px `overflow: clip` box; cut to 50px first, it
// left the lower 20px of the box uncovered.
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
import com.styleconverter.runtime.columns.MultiColumnExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty

internal object ZeroHeightOverflow {

    /**
     * Does [component], with the resolved list [properties], need the rule?
     * [insideMulticol]: any multi-column ancestor. Fragmentation decides the
     * place of overflowing content there, so the box is left alone.
     */
    fun applies(properties: List<IRProperty>, component: IRComponent, insideMulticol: Boolean): Boolean {
        if (insideMulticol) return false
        val height = ContentHeightFloor.definitePx(properties) ?: return false
        // Only block flow stacks children by their own heights.
        if (keyword(properties, "Display") !in setOf(null, "BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM")) return false
        // A scroller lays its content out without a limit by itself. A box that
        // clips needs the rule: its content may be moved into sight (U9).
        val overflow = listOf("OverflowX", "OverflowY").map { keyword(properties, it) ?: "VISIBLE" }
        if (overflow.any { it !in setOf("VISIBLE", "CLIP", "HIDDEN") }) return false
        if (MultiColumnExtractor.makesColumns(properties)) return false
        val horizontal = keyword(properties, "WritingMode") in setOf(null, "HORIZONTAL_TB")
        // Text only: its lines have their own height. A vertical run is left
        // alone, because its line length is measured against the height.
        if (component.children.isNullOrEmpty()) return height == 0.0 && !component._text.isNullOrBlank() &&
            horizontal && overflow.all { it == "VISIBLE" }
        if (!horizontal) return false
        val flow = component.children.orEmpty().filter {
            keyword(it.properties, "Position") !in setOf("ABSOLUTE", "FIXED")
        }
        // Wave 58 (L2 U1): one absolute child alone, as a positioned ::after
        // is (css-anchor-position/anchor-function-chain-pseudo-elements). A
        // second one would be stacked below the first; a positioned parent
        // gives its absolute children a slot without a limit already.
        if (flow.isEmpty()) return height == 0.0 && keyword(properties, "Position") in setOf(null, "STATIC") &&
            component.children!!.singleOrNull()?.let { c ->
                (px(c.properties, "Height") ?: 0.0) > 0.0 &&
                    // Without its own place it is still laid out in the flow (L9 U4).
                    listOf("Left", "Top").all { side -> px(c.properties, side) != null }
            } == true
        // Half a px is rounding, not overflow.
        return (ContentHeightFloor.withMargins(properties, component.children!!) ?: 0.0) > height + 0.5
    }

    /** The content's constraints: no height limit. */
    fun contentConstraints(c: Constraints): Constraints = c.copy(maxHeight = Constraints.Infinity)

    private fun px(p: List<IRProperty>, type: String): Double? = ContentHeightFloor.px(p, type)

    private fun keyword(p: List<IRProperty>, type: String): String? = ContentHeightFloor.keyword(p, type)
}

/**
 * The modifier: chained INNERMOST, below `height(…)`. The content measures
 * without a height limit and is placed at the top edge; the box still reports
 * its own height, so siblings do not move. Compose does not clip, so the
 * excess paints.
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
