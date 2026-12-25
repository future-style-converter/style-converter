package com.styleconverter.runtime.table

// Wave 57 — a negative top margin on the only box of a table cell.
//
// A cell starts a block formatting context (CSS 2.1 §17.5.3, §9.4.1), so the
// margin stays inside it, and §10.6.7 ends the cell's auto height at the child's
// bottom edge: a 35 px box with `margin-top: -15px` makes a 20 px cell. The
// runtime's negative margins only MOVE a box (MarginApplier), so the cell stayed
// 35 px high and the table's `overflow: hidden` cut nothing below it:
// CSS2/css21-errata/s-11-1-1b-002 kept the red strip its text says must not show.
//
// Only the reported height changes; the child paints where it did.
//
// LIMITS: cells only, because elsewhere the margin may leave the parent
// (§8.3.1), and a single plain px margin; every other shape is left as it was.
// Twin of the SwiftUI NegativeTopInCell.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.typography.text.VerticalFlowSides

internal object NegativeTopInCell {

    /** The last keyword of [type] on [c], in the wire's upper-case spelling. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()

    /** The px of margin [type] on [c]; null when absent, `auto`, or relative (em, %). */
    private fun marginPx(c: IRComponent, type: String): Float? =
        (extractLength(c.properties.lastOrNull { it.type == type }?.data) as? LengthValue.Exact)?.px?.toFloat()

    /** The negative margin (px) by which [child] shortens [cell], or null. */
    fun shortenPx(cell: IRComponent, child: IRComponent): Float? {
        val top = marginPx(child, "MarginTop")?.takeIf { it < 0f } ?: return null   // the cheap test first
        if (TableBoxTree.roleOf(cell, useUaTagDefaults = true) != TableBoxTree.Role.CELL) return null
        // Text or a sibling would have to move up with the box; nothing here does that.
        if (cell.children?.size != 1 || !cell._text.isNullOrEmpty()) return null
        // Out-of-flow boxes and floats take no part in the height (§10.6.7 / §9.5).
        if (keyword(child, "Position") in setOf("ABSOLUTE", "FIXED")) return null
        if ((keyword(child, "Float") ?: "NONE") != "NONE") return null
        // A negative bottom margin moves the box as well (MarginApplier): not modelled.
        if ((marginPx(child, "MarginBottom") ?: 0f) < 0f) return null
        // A state or media rule could change the margin after this static read.
        if (child.selectors.isNotEmpty() || child.media.isNotEmpty()) return null
        // In a vertical mode the top margin lies on the inline axis.
        if (VerticalFlowSides.of(cell.properties) != null) return null
        return top
    }

    /** What the child reports: its height less the pull, never below 0 or the parent's minimum. */
    fun reportedHeight(childPx: Int, pullPx: Int, minPx: Int): Int =
        (childPx + pullPx).coerceAtLeast(0).coerceAtLeast(minPx)

    /** The modifier around [child]'s own chain in [cell], after its out-of-flow slot
     *  (an identity for the in-flow child this is for); empty for every other pair. */
    fun mount(cell: IRComponent, child: IRComponent): Modifier {
        val pull = shortenPx(cell, child) ?: return Modifier
        return Modifier.layout { measurable, constraints ->
            val pullPx = pull.dp.roundToPx()
            // The row has already taken the shorter height, so the child gets the
            // pulled part back or its declared height would be squeezed.
            val max = if (constraints.maxHeight == Constraints.Infinity) Constraints.Infinity
                else constraints.maxHeight - pullPx
            val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = max))
            layout(placeable.width, reportedHeight(placeable.height, pullPx, constraints.minHeight)) {
                // At the origin: the child's own margin step already moves it up.
                placeable.place(0, 0)
            }
        }
    }
}
