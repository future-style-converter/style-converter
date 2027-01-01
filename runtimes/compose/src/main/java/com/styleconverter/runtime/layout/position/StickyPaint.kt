package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.layout.KnownFloatContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull

/**
 * Wave 63: the level a child is painted at beside a sticky box (CSS 2.2 appendix E, steps 7 to 9): the header has to
 * cover the plain blocks that come after it, and a positioned card after it covers the header. Equal levels keep
 * document order. Pure. Twin: SwiftUI StickyPaint.swift.
 */
internal object StickyPaint {
    /** `z-index: auto` and 0: over plain content, under everything with a number. */
    const val POSITIONED = 0.5f

    /** @param isItem a child of a flex box or a grid: its `z-index` counts without `position`. */
    fun level(child: IRComponent, isItem: Boolean = false): Float {
        // Without a box there is nothing to position or to fade (css-display-3 §2.5).
        if (ContentsUnboxing.isDisplayContents(child.properties)) return child.children.orEmpty().maxOfOrNull { level(it, isItem) } ?: 0f
        val positioned = KnownFloatContext.keyword(child, "Position") in setOf("RELATIVE", "ABSOLUTE", "FIXED", "STICKY")
        val z = if (positioned || isItem) ItemPlacementExtractor.zIndex(child.properties) else null
        return if (z != null && z != 0) z.toFloat()
        else if (positioned || z != null || StackingContext.isRoot(child.properties) || OutOfFlowContainingBlock.establishes(child.properties)) POSITIONED
        else 0f
    }

    /**
     * Which of [boxes], the children of one parent, may lie over others with a sticky box in them: one that sticks, or one that
     * is painted as a whole and can overlap. A stacking context is over the plain boxes with all that is in it (CSS 2.2 appendix E).
     * @param levels theirs. @param sticky the ids of the boxes that stick. @param moves does an animation move the box?
     */
    fun lifting(boxes: List<IRComponent>, levels: List<Float>, sticky: Set<String>, moves: (IRComponent) -> Boolean = { false }): List<Int> {
        val arePulled = boxes.any(::isPulled)
        return boxes.indices.filter { i ->
            val box = boxes[i]
            levels[i] != 0f && KnownFloatContext.keyword(box, "Position") !in FREE &&
                (box.id in sticky || (arePulled || leavesItsRoom(box, moves)) && holds(box, sticky))
        }
    }

    /**
     * The sticky boxes in the plain ones of [boxes] whose shadow falls on what comes after: a bar at the end of its section stays
     * in it, but its shadow does not, and it lies over the next plain box (CSS 2.2 appendix E, steps 4 and 8).
     */
    fun reaching(boxes: List<IRComponent>, levels: List<Float>, sticky: Set<String>): Set<String> {
        fun find(box: IRComponent): List<String> = StickyDrawn.beside(box.children.orEmpty()).flatMap { c ->
            if (level(c, StickyRefusal.holdsItems(box)) == 0f) find(c) else if (c.id in sticky && c.properties.any { it.type == "BoxShadow" }) listOf(c.id) else emptyList() }
        return boxes.indices.filter { i -> levels[i] == 0f && (i + 1..boxes.lastIndex).any { levels[it] == 0f } }.flatMapTo(HashSet()) { find(boxes[it]) }
    }

    /** These are painted by the layer that places them, which has levels of its own. */
    val FREE = setOf("ABSOLUTE", "FIXED")

    /** Drawn beside the room it takes: transformed, or relative with an inset. */
    private fun leavesItsRoom(box: IRComponent, moves: (IRComponent) -> Boolean): Boolean =
        StickyRefusal.isTransformed(box) || moves(box) || KnownFloatContext.keyword(box, "Position") == "RELATIVE" && StickyInset.hasAny(box)

    /** A negative margin lays a box over the one before it, or the next one over it. */
    private fun isPulled(box: IRComponent): Boolean = box.properties.any { it.type in ACROSS &&
        (((it.data as? JsonObject)?.get("px") as? JsonPrimitive)?.floatOrNull ?: 0f) < 0f }

    private val ACROSS = setOf("MarginTop", "MarginBottom", "MarginBlockStart", "MarginBlockEnd")

    private fun holds(box: IRComponent, sticky: Set<String>): Boolean = box.children.orEmpty().any { it.id in sticky || holds(it, sticky) }
}
