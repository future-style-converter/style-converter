package com.styleconverter.runtime.layout.flexbox

// Wave 59 (lane L8, U2) — a box that shrinks to fit has no free space for the
// auto margins of a flex line in it.
//
// CSS 2.1 §10.3.5, §10.3.9: a float and an atomic inline box are as wide as their
// content, and so is everything of automatic width inside them. The page's block
// fill makes some of these boxes as wide as their container: a floated flex box,
// and a block of a float or of a `fit-content` box. The space it adds is not
// there, and FlexAutoMargins would share it out.
//
// So such a flex box, and each box between it and the one that shrinks, says so on
// the wire: `width: fit-content`, which both runtimes lay out as wide as the
// content. Only boxes around a line with an auto margin across the page are
// written, every other component keeps its instance. NOT modelled: a wider
// sibling, which gives the line real space (its items stay together, as before).
// Twin: SwiftUI FlexAutoMarginHug.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object FlexAutoMarginHug {

    /** [root] with the rule applied to it and everything below it. */
    fun applied(root: IRComponent): IRComponent = walk(root, inShrinking = false, isItem = false)

    /** [inShrinking]: the containing block shrinks to fit. [isItem]: a flex or grid layout sizes the box. */
    private fun walk(box: IRComponent, inShrinking: Boolean, isItem: Boolean): IRComponent {
        // In a vertical mode the line runs down the page and its room is a height.
        if ((keyword(box, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return box
        val shrinks = when {
            // A selector or media bucket could change any of these.
            box.selectors.isNotEmpty() || box.media.isNotEmpty() -> false
            box.properties.any { it.type in WIDTHS } -> keyword(box, "Width") in CONTENT_WIDTHS
            isItem || isOutOfFlow(box) || box.properties.any { it.type == "AspectRatio" } -> false
            else -> inShrinking || keyword(box, "Float") !in setOf(null, "NONE") ||
                display(box) in setOf("INLINE_FLEX", "INLINE_BLOCK")
        }
        val kids = box.children ?: return box
        val done = kids.map { walk(it, inShrinking = shrinks && flowsBlocks(box), isItem = display(box) in ITEM_CONTAINERS) }
        val out = if (done.indices.all { done[it] === kids[it] }) box else box.copy(children = done)
        if (!shrinks || box.properties.any { it.type in WIDTHS } || !holdsLine(box)) return out
        return out.copy(properties = out.properties + IRProperty("Width", JsonPrimitive("fit-content")))
    }

    /** Is [box] a one-line flex box with an auto margin across the page, or a block around one? */
    private fun holdsLine(box: IRComponent): Boolean {
        val kids = box.children.orEmpty()
        if (display(box) in FLEX) return keyword(box, "FlexWrap") in setOf(null, "NOWRAP") &&
            kids.any { FlexAutoMargins.ends(it, horizontal = true).count > 0 }
        return flowsBlocks(box) &&
            kids.any { kid -> !isOutOfFlow(kid) && kid.properties.none { it.type in WIDTHS } && holdsLine(kid) }
    }

    private fun flowsBlocks(box: IRComponent) = display(box) in setOf(null, "BLOCK", "INLINE_BLOCK", "FLOW_ROOT")

    private fun isOutOfFlow(c: IRComponent) = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun display(c: IRComponent) = keyword(c, "Display")

    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    private val WIDTHS = setOf("Width", "InlineSize")
    private val CONTENT_WIDTHS = setOf("FIT_CONTENT", "MIN_CONTENT", "MAX_CONTENT")
    private val FLEX = setOf("FLEX", "INLINE_FLEX")
    private val ITEM_CONTAINERS = FLEX + setOf("GRID", "INLINE_GRID")
}
