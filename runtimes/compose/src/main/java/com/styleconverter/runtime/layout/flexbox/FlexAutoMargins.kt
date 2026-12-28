package com.styleconverter.runtime.layout.flexbox

// Wave 59 (lane L8, U2) — `margin: auto` on an item of a one-line flex box.
//
// css-flexbox-1 §8.1: "prior to alignment via justify-content and align-self,
// any positive free space is distributed to auto margins in that dimension."
//  - along the line (§9.5 step 12) the free space is shared equally by all auto
//    margins of the line, and justify-content has nothing left to do;
//  - across the line (§9.6 step 13) the item's own free space goes to its auto
//    margins: both, it is centred; one, it stands at the other side;
//  - an item with an auto margin across the line is not stretched (§8.3).
// MarginApplier can only move a box inside a minimum size it is given, and a Row
// gives none, so an auto margin along the line did nothing, and across it the
// item was stretched all the same.
//
// The line reads the sides here, and the item loses them: across the line they
// are an `align-self`, along it they are the arrangement's. Lines that wrap keep
// the old rules. Twin: SwiftUI FlexAutoMargins.swift.

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object FlexAutoMargins {

    /** One axis of an item: is the margin at its start, at its end, `auto`? */
    data class Ends(val start: Boolean, val end: Boolean) {
        val count: Int get() = (if (start) 1 else 0) + (if (end) 1 else 0)
        fun flipped() = Ends(end, start)
    }

    /**
     * The auto margins of [item] along one axis, left to right or downwards. The
     * logical longhands map as everywhere in this runtime (css-logical-1 §4.2). With [rtl]
     * the start is the right side; the older rows flip the answer themselves.
     */
    fun ends(item: IRComponent, horizontal: Boolean, rtl: Boolean = false): Ends =
        if (isOutOfFlow(item)) Ends(start = false, end = false)       // §4.1: no item; AbsposAutoMargin owns it
        // In a right-to-left line the start is the right side, and the inline names follow it.
        else if (horizontal && rtl) Ends(auto(item, START_AT_RIGHT), auto(item, END_AT_LEFT))
        else if (horizontal) Ends(auto(item, LEFT), auto(item, RIGHT))
        else Ends(auto(item, TOP), auto(item, BOTTOM))

    /** The children of a line as it lays them out: see the note above. The same list when none has an auto margin. */
    fun items(children: List<IRComponent>, rowAxis: Boolean, rtl: Boolean): List<IRComponent> {
        if (children.none { ends(it, true).count + ends(it, false).count > 0 }) return children
        return children.map { child ->
            val across = ends(child, horizontal = !rowAxis).let { if (rtl && !rowAxis) it.flipped() else it }
            if (across.count == 0 && ends(child, horizontal = rowAxis).count == 0) return@map child
            val kept = child.properties.filterNot { it.type in ALL && isAuto(it) }
            child.copy(properties = if (across.count == 0) kept
                else kept.filterNot { it.type == "AlignSelf" } + IRProperty("AlignSelf", JsonPrimitive(when {
                    across.count == 2 -> "CENTER"
                    across.start -> "FLEX_END"
                    else -> "FLEX_START"
                })))
        }
    }

    /**
     * §9.5 step 12: the start of each item of [sizes], or null when the line has no
     * auto margin or no free space (justify-content then places the items).
     */
    fun mainOffsets(sizes: IntArray, ends: List<Ends>, total: Int, gap: Int): IntArray? {
        val count = ends.sumOf { it.count }
        val free = total - sizes.sum() - gap * (sizes.size - 1)
        if (count == 0 || free <= 0) return null
        var cursor = 0
        var given = 0
        // The n-th share ends at the nearest pixel, so the shares add up to all of the space.
        fun upTo(n: Int) = (2 * free * n + count) / (2 * count)
        fun share() { given++; cursor += upTo(given) - upTo(given - 1) }
        return IntArray(sizes.size) { i ->
            if (ends[i].start) share()
            val at = cursor
            cursor += sizes[i] + gap
            if (ends[i].end) share()
            at
        }
    }

    /** [inner] (justify-content and the gap), unless auto margins take the free space of the line. */
    fun horizontal(inner: Arrangement.Horizontal, sorted: List<IRComponent>): Arrangement.Horizontal {
        val line = Line.of(sorted, horizontal = true) ?: return inner
        return object : Arrangement.Horizontal {
            override val spacing: Dp = inner.spacing
            override fun Density.arrange(
                totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray,
            ) {
                val rtl = layoutDirection == LayoutDirection.Rtl
                val ends = line.endsFor(sizes)?.let { e -> if (rtl) e.map(Ends::flipped) else e }
                val at = ends?.let { mainOffsets(sizes, it, totalSize, spacing.roundToPx()) }
                    ?: return with(inner) { arrange(totalSize, sizes, layoutDirection, outPositions) }
                at.forEachIndexed { i, x -> outPositions[i] = if (rtl) totalSize - x - sizes[i] else x }
            }
        }
    }

    /** The Column twin of [horizontal]. */
    fun vertical(inner: Arrangement.Vertical, sorted: List<IRComponent>): Arrangement.Vertical {
        val line = Line.of(sorted, horizontal = false) ?: return inner
        return object : Arrangement.Vertical {
            override val spacing: Dp = inner.spacing
            override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
                line.endsFor(sizes)?.let { mainOffsets(sizes, it, totalSize, spacing.roundToPx()) }
                    ?.copyInto(outPositions) ?: with(inner) { arrange(totalSize, sizes, outPositions) }
            }
        }
    }

    /** A line is asked with all its children, or with its items only (OutOfFlowInLine). */
    private class Line(private val all: List<Ends>, private val items: List<Ends>) {
        fun endsFor(sizes: IntArray): List<Ends>? = when (sizes.size) {
            all.size -> all
            items.size -> items
            else -> null
        }

        companion object {
            fun of(sorted: List<IRComponent>, horizontal: Boolean): Line? {
                val all = sorted.map { ends(it, horizontal) }
                if (all.all { it.count == 0 }) return null
                return Line(all, all.filterIndexed { i, _ -> !isOutOfFlow(sorted[i]) })
            }
        }
    }

    private fun auto(item: IRComponent, types: Set<String>) =
        item.properties.lastOrNull { it.type in types }?.let(::isAuto) == true

    private fun isAuto(p: IRProperty) = ValueExtractors.extractKeyword(p.data)?.equals("auto", ignoreCase = true) == true

    private fun isOutOfFlow(item: IRComponent) = ValueExtractors
        .extractKeyword(item.properties.lastOrNull { it.type == "Position" }?.data)?.uppercase() in setOf("ABSOLUTE", "FIXED")

    private val LEFT = setOf("MarginLeft", "MarginInlineStart")
    private val RIGHT = setOf("MarginRight", "MarginInlineEnd")
    private val START_AT_RIGHT = setOf("MarginRight", "MarginInlineStart")
    private val END_AT_LEFT = setOf("MarginLeft", "MarginInlineEnd")
    private val TOP = setOf("MarginTop", "MarginBlockStart")
    private val BOTTOM = setOf("MarginBottom", "MarginBlockEnd")
    private val ALL = LEFT + RIGHT + TOP + BOTTOM
}
