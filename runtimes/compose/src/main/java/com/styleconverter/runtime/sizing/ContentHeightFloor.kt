package com.styleconverter.runtime.sizing

// Wave 58 (lane L2, U3) — how high the content of a block is AT LEAST, read
// from the px values of the IR. ZeroHeightOverflow lifts a box's height limit
// only when this says that the content cannot fit in it.
//
// A lower bound is enough: text, inline rows and boxes without a height count
// as 0 or as their tallest part. Null means that lifting the limit could change
// the answer of something in there, or that it is not known; the box then keeps
// its limit.

import com.styleconverter.runtime.columns.MultiColumnExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonPrimitive

internal object ContentHeightFloor {

    private val HORIZONTAL = setOf(null, "HORIZONTAL_TB")
    private val BLOCK_FLOW = setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "INLINE_BLOCK")
    private val IN_COLUMN = setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "TABLE", "FLEX", "GRID")

    /** The height of the content box of a box that declares a px height, else null. */
    fun definitePx(p: List<IRProperty>): Double? {
        val declared = px(p, "Height") ?: return null
        return maxOf(0.0, if (keyword(p, "BoxSizing") == "BORDER_BOX") declared - bandsPx(p) else declared)
    }

    /** The least height of all [children] of a box with the list [parent]. */
    fun of(parent: List<IRProperty>, children: List<IRComponent>): Double? {
        val floors = children.map { outer(it) ?: return null }
        // Only blocks below each other add up; a row is as high as its tallest item.
        return if (stacks(parent, children)) floors.sum() else floors.maxOrNull() ?: 0.0
    }

    private fun stacks(parent: List<IRProperty>, children: List<IRComponent>): Boolean =
        keyword(parent, "Display") in BLOCK_FLOW && children.all { outOfFlow(it) ||
            (keyword(it.properties, "Float") in setOf(null, "NONE") && keyword(it.properties, "Display") in IN_COLUMN) }

    /**
     * [of] with the positive margins of [children] added: the room the block
     * layout needs. A margin takes its px from the limit first and the box gets
     * what is left: 20px of text with 16px above and below had no height in a
     * 20px box (WPT css-lists/change-list-style-type-002: the word of item 5 was
     * gone). CSS shortens no box by a margin. Too large when an edge margin
     * collapses out of the box; lifting the limit then changes nothing.
     */
    fun withMargins(parent: List<IRProperty>, children: List<IRComponent>): Double? {
        val floor = of(parent, children) ?: return null
        return if (stacks(parent, children)) floor + marginsPx(children.filterNot(::outOfFlow)) else floor
    }

    /** The positive px margins of [stack], a column of boxes; two neighbours share the larger one. */
    fun marginsPx(stack: List<IRComponent>): Double {
        val shown = stack.filter { keyword(it.properties, "Display") != "NONE" }
        if (shown.isEmpty()) return 0.0
        fun margin(c: IRComponent, type: String) = maxOf(0.0, px(c.properties, type) ?: 0.0)
        return margin(shown.first(), "MarginTop") + margin(shown.last(), "MarginBottom") +
            shown.zipWithNext { a, b -> maxOf(margin(a, "MarginBottom"), margin(b, "MarginTop")) }.sum()
    }

    private fun outer(c: IRComponent): Double? {
        val p = c.properties
        if (keyword(p, "Display") == "NONE") return 0.0
        // It takes no room, but `bottom` counts from the limit that would go.
        if (outOfFlow(c)) return if (declares(p, "Bottom") && !declares(p, "Top")) null else 0.0
        if (keyword(p, "WritingMode") !in HORIZONTAL) return null
        // Columns are cut at the limit they get.
        if (MultiColumnExtractor.makesColumns(p)) return null
        if (keyword(p, "ColumnSpan") !in setOf(null, "NONE")) return null
        // Any size but px and `auto` may be relative to the limit.
        for (type in listOf("Height", "MinHeight", "MaxHeight")) if (declares(p, type) && px(p, type) == null) return null
        val bands = bandsPx(p)
        val borderBox = keyword(p, "BoxSizing") == "BORDER_BOX"
        fun box(type: String) = px(p, type)?.let { if (borderBox) it else it + bands }
        var height = box("Height") ?: ((of(p, c.children.orEmpty()) ?: return null) + bands)
        box("MaxHeight")?.let { height = minOf(height, it) }
        box("MinHeight")?.let { height = maxOf(height, it) }
        // A positive margin may collapse away, a negative one always counts.
        val margins = listOf("MarginTop", "MarginBottom").sumOf { minOf(0.0, px(p, it) ?: 0.0) }
        return maxOf(0.0, height + margins)
    }

    private fun outOfFlow(c: IRComponent) = keyword(c.properties, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun bandsPx(p: List<IRProperty>): Double = listOf("Top", "Bottom").sumOf { side ->
        val border = if (keyword(p, "Border${side}Style") in setOf(null, "NONE", "HIDDEN")) 0.0
            else px(p, "Border${side}Width") ?: 0.0
        border + (px(p, "Padding$side") ?: 0.0)
    }

    private fun declares(p: List<IRProperty>, type: String): Boolean =
        p.any { it.type == type } && keyword(p, type) !in setOf("AUTO", "NONE")

    fun px(p: List<IRProperty>, type: String): Double? =
        (p.lastOrNull { it.type == type }?.let { extractLength(it.data) } as? LengthValue.Exact)?.px

    fun keyword(p: List<IRProperty>, type: String): String? =
        (p.lastOrNull { it.type == type }?.data as? JsonPrimitive)
            ?.takeIf { it.isString }?.content?.uppercase()?.replace('-', '_')
}
