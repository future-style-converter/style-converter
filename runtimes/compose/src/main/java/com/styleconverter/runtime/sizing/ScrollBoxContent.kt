package com.styleconverter.runtime.sizing

// Wave 58 (lane L24, U9) — the children of a scroll container keep their own
// heights.
//
// css-overflow-3 §2.2: content higher than a scroll container overflows into its
// scrollable area; `overflow` never shortens a child. A Compose Column gives each
// child only the height its siblings left over, so the 202px box of WPT
// filter-effects/backdrop-filter-edge-behavior (after a 100px one in a 250px
// scroller) was drawn 150px high, with its bottom border inside the frame.
// What stands past the edge is cut by the clip of the box, as before.
//
// ZeroHeightOverflow is the same rule for boxes that do not scroll; a `hidden`
// box can meet both, and the second then changes nothing. `overflow: clip` makes no scroll container and is not claimed here.

import com.styleconverter.runtime.columns.MultiColumnExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength

internal object ScrollBoxContent {

    /**
     * Must the content of [box] be measured without the height limit? True only
     * when the px heights and margins of its children go past its own px height.
     * [insideMulticol]: fragmentation places overflowing content there.
     */
    fun applies(properties: List<IRProperty>, box: IRComponent, insideMulticol: Boolean): Boolean {
        if (insideMulticol || keyword(properties, "OverflowY") !in SCROLLS) return false
        val height = px(properties, "Height") ?: return false
        // Only block flow, from top to bottom, adds the heights up.
        if (keyword(properties, "Display") !in BLOCK_FLOW || keyword(properties, "WritingMode") !in HORIZONTAL) return false
        if (MultiColumnExtractor.makesColumns(properties)) return false
        val (outOfFlow, inFlow) = box.children.orEmpty().partition {
            keyword(it.properties, "Position") in setOf("ABSOLUTE", "FIXED")
        }
        // `bottom` alone counts from the limit that would go.
        if (outOfFlow.any { c -> declares(c, "Bottom") && !declares(c, "Top") }) return false
        if (inFlow.any { !stacks(it) || relativeHeight(it) }) return false
        val content = inFlow.sumOf { c ->
            val own = px(c.properties, "Height") ?: 0.0
            if (keyword(c.properties, "BoxSizing") == "BORDER_BOX") own else own + bands(c.properties)
            // Margins are scrolled over too: 250px above and below a 100px box in
            // 300px left it no height (WPT css-anchor-position/anchor-scroll-chained-fallback).
        } + ContentHeightFloor.marginsPx(inFlow)
        val inner = if (keyword(properties, "BoxSizing") == "BORDER_BOX") height - bands(properties) else height
        // Half a px is rounding, not overflow.
        return content > inner + 0.5
    }

    /** A block below the one before it: no float, no inline-level box. */
    private fun stacks(c: IRComponent): Boolean =
        keyword(c.properties, "Float") in setOf(null, "NONE") &&
            keyword(c.properties, "Display") in setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "TABLE", "FLEX", "GRID")

    /** A height that is neither px nor auto may be relative to the limit. */
    private fun relativeHeight(c: IRComponent): Boolean =
        c.properties.any { p ->
            p.type in setOf("Height", "MinHeight", "MaxHeight") && extractLength(p.data).let {
                it !is LengthValue.Exact && it !is LengthValue.Auto && it !is LengthValue.None
            }
        }

    private fun bands(p: List<IRProperty>): Double = listOf("Top", "Bottom").sumOf { side ->
        val line = keyword(p, "Border${side}Style") !in setOf(null, "NONE", "HIDDEN")
        (px(p, "Padding$side") ?: 0.0) + (if (line) px(p, "Border${side}Width") ?: 0.0 else 0.0)
    }

    private fun declares(c: IRComponent, type: String): Boolean =
        c.properties.any { it.type == type } && keyword(c.properties, type) !in setOf("AUTO", "NONE")

    private fun px(p: List<IRProperty>, type: String): Double? =
        (p.lastOrNull { it.type == type }?.let { extractLength(it.data) } as? LengthValue.Exact)?.px

    private fun keyword(p: List<IRProperty>, type: String): String? =
        p.lastOrNull { it.type == type }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase()?.replace('-', '_') }

    private val SCROLLS = setOf("SCROLL", "HIDDEN", "AUTO")
    private val BLOCK_FLOW = setOf(null, "BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM")
    private val HORIZONTAL = setOf(null, "HORIZONTAL_TB")
}
