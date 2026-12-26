package com.styleconverter.runtime.layout.position

// Wave 56 (lane L16, U3) — the one in-flow child of a vertical container that
// declares its own writing mode, and the absolute box inside that child.
//
// css-writing-modes/abs-pos-border-offset-003: a green 80 × 100 `vertical-rl`
// block holds one auto-sized child with transparent borders; the child holds a
// 10 × 20 box and an inset-free absolute blue one. Two things were wrong:
//   1. The child was laid out as a full-width block at the left. Its block
//      axis is the container's horizontal one, so it is as wide as its content
//      and sits at the container's block start — the RIGHT edge in `-rl`
//      (css-writing-modes-4 §7.3).
//   2. The absolute box took up room in the child's flow, which made the child
//      30 px wider or taller than CSS makes it (css-position-3 §2.1).
//
// Swift twin: StyleEngine/layout/position/VerticalBlockStartChild.swift.

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.position.VerticalFlowStart.Corner
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.WritingModeConfig

internal object VerticalBlockStartChild {

    /** The id of the child this rule placed, so only ITS absolute children —
     *  not those of a box further down — give up their room in the flow. */
    val LocalOwner = compositionLocalOf<String?> { null }

    // The declared writing mode of a list, inheritance-merged or own.
    private fun modeOf(properties: List<IRProperty>): WritingModeConfig =
        TextExtractor.extractWritingModeConfig(properties.map { it.type to it.data })

    /**
     * The corner [child] is placed from, or null when this pair of boxes is
     * not the shape above. Deliberately narrow: exactly one in-flow child, so
     * there is no sibling whose extent would have to be stacked first.
     *
     * @param container the container's inheritance-merged declarations
     * @param inFlow its in-flow children
     */
    fun corner(container: List<IRProperty>, inFlow: List<IRComponent>, hasText: Boolean): Corner? {
        val child = inFlow.singleOrNull() ?: return null
        // Own text would be a sibling line.
        if (hasText || !VerticalFlowStart.isRelative(container) ||
            !VerticalFlowStart.isDefiniteBlock(container)) return null
        // The child's OWN mode is what makes its flow a separate one; without
        // it the box stays in the container's modeled vertical flow.
        if (child.properties.none { it.type == "WritingMode" }) return null
        // A float or another display keeps its own lane.
        if (child.properties.any { it.type in OWN_LANE_TYPES }) return null
        // A declared size is fine when it covers both axes and nothing in the
        // child has to be placed AFTER its content, whose extent a sized box
        // no longer tells (wave 57, L5 U5: abs-pos-border-offset-001 / -002).
        if (child.properties.any { it.type in WIDTH_TYPES } &&
            (!VerticalFlowStart.isDefiniteBlock(child.properties) || absoluteAfterContent(child))) return null
        // Text in the child needs an available width this rule does not give.
        if (hasAnyText(child)) return null
        val wm = modeOf(container)
        return VerticalFlowStart.corner(wm.writingMode, wm.isRtl)
    }

    // Declarations that size or place the child by other rules.
    private val OWN_LANE_TYPES = setOf("Float", "Display")

    // The sizes that can fix the child's width, by any name.
    private val WIDTH_TYPES = setOf("Width", "InlineSize", "BlockSize")

    // Does an inset-free absolute box of [c] stand behind in-flow content?
    private fun absoluteAfterContent(c: IRComponent): Boolean {
        val children = c.children.orEmpty().map { it.properties }
        return children.any(VerticalFlowStart::isStatic) && !children.all(VerticalFlowStart::isOutOfFlow)
    }

    // Is there text anywhere in this box?
    private fun hasAnyText(c: IRComponent): Boolean =
        !c._text.isNullOrEmpty() || c.children.orEmpty().any { hasAnyText(it) }

    /** Does the child fill the container's height? Yes when its lines run
     *  vertically too: an auto inline size fills the available one. */
    fun fillsHeight(child: List<IRProperty>): Boolean =
        modeOf(child).isVertical && !VerticalFlowStart.declaresHeight(child)

    /**
     * Place the child at [corner]: measured without a maximum width, so the
     * block-level "fill the container" modifier finds nothing to fill and the
     * box takes the width of its content.
     */
    fun mount(corner: Corner, fillHeight: Boolean): Modifier = Modifier.layout { measurable, constraints ->
        val maxH = constraints.maxHeight
        val placeable = measurable.measure(Constraints(
            minHeight = if (fillHeight && constraints.hasBoundedHeight) maxH else 0,
            maxHeight = maxH))
        // The overlay fills the container: its maximum is the container.
        val w = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
        val h = if (constraints.hasBoundedHeight) maxH else placeable.height
        layout(w, h) {
            placeable.place(
                x = VerticalFlowStart.originPx(w, placeable.width, corner.right),
                y = VerticalFlowStart.originPx(h, placeable.height, corner.bottom))
        }
    }

    /**
     * The static slot of an absolute box inside such a child: no room in the
     * flow, and the ink growing away from the start corner of the child's own
     * mode. The slot already stands after the in-flow siblings, because the
     * child's own layout put it there.
     *
     * @param properties the child's inheritance-merged declarations
     */
    fun slot(properties: List<IRProperty>): Modifier {
        val wm = modeOf(properties)
        // Horizontal: only the inline start moves, to the right under rtl.
        val from = VerticalFlowStart.corner(wm.writingMode, wm.isRtl) ?: Corner(right = wm.isRtl, bottom = false)
        return Modifier.layout { measurable, constraints ->
            // An absolute box is sized by itself, never by the slot.
            val placeable = measurable.measure(Constraints())
            val available = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
            layout(0, 0) {
                // The slot has no width, so growing leftwards starts at −width;
                // the far end of the inline axis is the available height.
                placeable.place(
                    x = VerticalFlowStart.originPx(0, placeable.width, from.right),
                    y = VerticalFlowStart.originPx(available, placeable.height, from.bottom))
            }
        }
    }

    /** The slot for [child] inside [component], or null when an inset is
     *  declared or neither rule covers the pair: an empty sized vertical box
     *  gives its start corner to anybody; otherwise [owner] — the value of
     *  [LocalOwner] — has to be this component. */
    fun slotFor(owner: String?, component: IRComponent, child: IRComponent): Modifier? {
        if (!VerticalFlowStart.isStatic(child.properties)) return null
        VerticalFlowStart.staticCorner(
            component.properties,
            inFlowChildren = component.children.orEmpty().count { !VerticalFlowStart.isOutOfFlow(it.properties) },
            hasText = !component._text.isNullOrEmpty(),
        )?.let { return VerticalFlowStart.flowMount(it) }
        return if (owner != null && owner == component.id) slot(component.properties) else null
    }
}
