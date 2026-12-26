package com.styleconverter.runtime.layout.position

// Wave 58 (lane L3, U2) — the in-flow children of a `position: relative` box
// stack like those of any other block.
//
// ComponentRenderer draws a relative box as ONE Box: that gives its absolute
// children the containing-block origin (CSS 2.1 §10.1). But every in-flow child
// went into the same Box, and a Box puts all its content at one origin: two
// in-flow children were drawn on top of each other and the box was only as
// high as the taller one. `position: relative` does not change how the content
// of a box flows (§9.4.3: the box is laid out as in normal flow), so block
// children stack (§9.4.1).
//
// Measured: a relative box with a blue and a green child of 50px showed one
// green square of 50px. css-multicol/abspos-multicol-in-second-outer-clipped:
// the green box below a 100px spacer was drawn at the top, in the wrong column.
//
// The in-flow children go into a Column inside that Box; the absolute ones stay
// direct content of the Box and keep their origin. Appendix E paints positioned
// boxes over in-flow blocks, which is the order the Box then has.
//
// NOT in a vertical writing mode: its blocks stack sideways, and three rules
// of the Box branch place the in-flow child of such a box themselves.
//
// The SwiftUI twin needs nothing: it overlays positioned children on a stack.

import com.styleconverter.runtime.core.ir.IRComponent
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PositionedFlowStack {

    /**
     * Do the in-flow children of [box] need a column of their own?
     *
     * @param capture WPT capture; the fixture corpus keeps its pictures
     * @param blockFlow [box] lays its content out as a block (not flex, grid,
     *   table or columns, whose items the outer layout places)
     * @param childrenOutOfFlow per child: absolute or fixed
     * @param placedByItsOwnRule one of the vertical-flow rules of the Box
     *   branch places the in-flow content
     */
    fun stacks(
        box: IRComponent,
        capture: Boolean,
        blockFlow: Boolean,
        childrenOutOfFlow: List<Boolean>,
        placedByItsOwnRule: Boolean,
    ): Boolean {
        if (!capture || !blockFlow || placedByItsOwnRule) return false
        // `writing-mode` inherits; the renderer hands over the merged list.
        if (keyword(box, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return false
        // The in-flow children that make a box (`display: none` makes none).
        val flow = box.children.orEmpty().filterIndexed { index, child ->
            childrenOutOfFlow.getOrNull(index) == false && keyword(child, "Display") != "NONE"
        }
        // One in-flow child stands at the origin either way.
        if (flow.size < 2) return false
        // Floats take no room in the flow (§9.5) and inline-level boxes share
        // a line (§9.4.2): the Box branch has neither rule, and a column
        // would stack them. Both keep the old picture.
        return flow.all { keyword(it, "Float") in setOf(null, "NONE") && keyword(it, "Display") in BLOCK_LEVEL }
    }

    /** The outer display types that stack as blocks; none on the wire is `block`. */
    private val BLOCK_LEVEL = setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLEX", "GRID", "TABLE")

    /** The upper-case keyword of the last declaration, or null. */
    private fun keyword(box: IRComponent, type: String): String? =
        (box.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)
            ?.contentOrNull?.uppercase()?.replace('-', '_')
}
