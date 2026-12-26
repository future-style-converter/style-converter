package com.styleconverter.runtime.core.renderer

// Wave 59 (lane L5, U1) — what stands in a box that declares `writing-mode:
// vertical-rl | vertical-lr`, written so that the vertical seams can lay it out.
//
// 1. Generated text belongs to the line. An `inside` marker and a `::before`
//    are the first inline content of their element (css-lists-3 §3.1, CSS 2.1
//    §12.1). Only the `::before` of a tag with UA block margins (`p`, `h1`): any
//    other may be inline, and keeps its path. The horizontal paths draw them in a row BESIDE the element's text,
//    which in a vertical box is a column of its own. Here they become the start
//    of the text, and [VerticalBoxLine] puts them on its line.
// 2. The UA block margins of `p`, `ul` and their like (HTML §15.3) stand on the
//    BLOCK axis, left and right here (css-logical-1 §4.1). Siblings collapse
//    (CSS 2.1 §8.3.1: the larger one); at the ends of the box they stay, since a
//    box with its own writing mode is a block formatting context
//    (css-writing-modes-4 §7.3). Without them the paragraphs of css-counter-
//    styles/counter-style-at-rule/disclosure-styles stood shoulder to shoulder.
//
// A rewrite of the document, once, where the writing mode is declared; the seams
// themselves stay as they are. SwiftUI twin: Renderer/VerticalFlowContent.swift.

import com.styleconverter.runtime.content.PseudoTextBridge
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.lists.ListStyleExtractor
import com.styleconverter.runtime.lists.ListStylePosition
import com.styleconverter.runtime.spacing.UaBlockMarginFontBasis
import com.styleconverter.runtime.spacing.uaVerticalBlockMargins
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.max

internal object VerticalFlowContent {

    /** Margins on the block axis of a vertical box; one of them is an author's word. */
    private val BLOCK_MARGINS = setOf("MarginLeft", "MarginRight", "MarginBlockStart", "MarginBlockEnd")

    /** `display` values of a box that is not on its parent's line. */
    private val BLOCK_LEVEL = setOf("", "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLEX", "GRID", "TABLE")

    /** [component] with its content rewritten, or the same instance. [inherited]:
     *  what its parent hands down. */
    fun resolve(component: IRComponent, inherited: List<IRProperty>, enabled: Boolean): IRComponent {
        if (!enabled || component.children.isNullOrEmpty()) return component
        val mode = keyword(component.properties, "WritingMode")
        if (mode != "VERTICAL_RL" && mode != "VERTICAL_LR") return component
        val lists = (inherited + component.properties).filter { it.type in LIST }
        val children = component.children.map { generated(it, lists) }
        // Inside a parent of the same mode it is no formatting context of its own.
        val alone = keyword(inherited, "WritingMode") !in setOf("VERTICAL_RL", "VERTICAL_LR")
        val spaced = if (!alone || !component._text.isNullOrEmpty()) children
            else margins(children, (inherited + component.properties), rightToLeft = mode == "VERTICAL_RL")
        if (spaced.indices.all { spaced[it] === component.children[it] }) return component
        return component.copy(children = spaced)
    }

    private val LIST = setOf("ListStyleType", "ListStylePosition", "ListStyle")

    // ── 1. generated text ──────────────────────────────────────────────

    /** [box] and what is in it with markers and `::before` text in the text. */
    private fun generated(box: IRComponent, lists: List<IRProperty>): IRComponent {
        // Its own writing mode: it is rewritten by itself, or it is horizontal.
        if (box.properties.any { it.type == "WritingMode" }) return box
        val own = lists + box.properties.filter { it.type in LIST }
        val children = box.children
        if (children.isNullOrEmpty()) return if (box._tag?.lowercase() == "li") marked(box, own) else withBefore(box)
        val new = children.map { generated(it, own) }
        return if (new.indices.all { new[it] === children[it] }) box else box.copy(children = new)
    }

    /** An `<li>` of plain text with a string marker inside it. Counter styles
     *  keep their path: their text needs the list's numbering. */
    private fun marked(item: IRComponent, lists: List<IRProperty>): IRComponent {
        if (item._text.isNullOrEmpty() || item.runs != null || !item.decorations.isNullOrEmpty()) return item
        val style = ListStyleExtractor.extractListStyleConfig(lists.map { it.type to it.data })
        val marker = style.markerString ?: return item
        if (style.listStylePosition != ListStylePosition.INSIDE || marker.isEmpty()) return item
        if (!plainMarker(item, only = true)) return item
        return shifted(item, marker).copy(
            // The marker is spent; what is left is a block of text.
            _tag = null, pseudos = null, properties = blockified(item.properties))
    }

    private fun withBefore(box: IRComponent): IRComponent {
        val pseudos = box.pseudos ?: return box
        val before = pseudos["before"] as? JsonObject ?: return box
        if (box.runs != null || !box.decorations.isNullOrEmpty() || !plainMarker(box, only = false)) return box
        // Only a box that is block-level by its tag; an inline one is on its parent's line.
        if (UaBlockMarginFontBasis.uaBlockMarginEm(box._tag) == null) return box
        val run = PseudoTextBridge.inlineRun(before, box) ?: return box
        // A styled `::before` cannot be part of one uniform text.
        if (run.styling.isNotEmpty()) return box
        return shifted(box, run.text).copy(pseudos = null)
    }

    /** Is a `::marker` in the box's own font, so that one text can hold both?
     *  [only]: no other pseudo-element beside it; else a `::before` may be. */
    private fun plainMarker(box: IRComponent, only: Boolean): Boolean {
        val pseudos = box.pseudos ?: return true
        val allowed = if (only) setOf("marker") else setOf("marker", "before")
        if (pseudos.keys.any { it !in allowed }) return false
        val marker = (pseudos["marker"] as? JsonObject)?.get("properties") as? JsonObject ?: return true
        return marker.all { (_, v) -> (v as? JsonPrimitive)?.contentOrNull == "inherit" }
    }

    private fun shifted(box: IRComponent, prefix: String): IRComponent =
        com.styleconverter.runtime.typography.inline.TextRanges.moved(box, prefix.length)
            .copy(_text = prefix + box._text.orEmpty())

    // ── 2. margins ─────────────────────────────────────────────────────

    /** [children] with the UA margins as physical ones, already collapsed. */
    private fun margins(children: List<IRComponent>, own: List<IRProperty>, rightToLeft: Boolean): List<IRComponent> {
        val flow = children.filter(::isInFlow)
        val gaps = flow.map { child ->
            // An author's margin, a line, a baked box or an empty one: this
            // does not know the whole answer, so the container stays as it is.
            if (child.properties.any { it.type in BLOCK_MARGINS } || !isBlockLevel(child) ||
                BakedLayoutSignature.bakedPhysicalBox(child.properties) ||
                (child.children.isNullOrEmpty() && child._text.isNullOrEmpty())) return children
            val em = UaBlockMarginFontBasis.ownFontSizePx(own, sourceTag = null)
            uaVerticalBlockMargins(child._tag,
                UaBlockMarginFontBasis.ownFontSizePx(child.properties, em ?: 16f, child._tag) ?: em)
        }
        if (gaps.all { it.first == 0f && it.second == 0f }) return children
        val used = HashMap<String, List<IRProperty>>()
        flow.forEachIndexed { n, child ->
            // The gap between two siblings is written on the later one.
            val start = max(gaps[n].first, if (n > 0) gaps[n - 1].second else 0f)
            val end = if (n == flow.lastIndex) gaps[n].second else 0f
            used[child.id] = listOf(px(if (rightToLeft) "MarginRight" else "MarginLeft", start),
                px(if (rightToLeft) "MarginLeft" else "MarginRight", end))
        }
        return children.map { child ->
            used[child.id]?.let { child.copy(properties = blockified(child.properties) + it) } ?: child
        }
    }

    private fun px(type: String, value: Float) =
        IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(value))))

    /** Says `display: block`, which the tag alone said before. */
    private fun blockified(properties: List<IRProperty>): List<IRProperty> =
        if (properties.any { it.type == "Display" }) properties
        else properties + IRProperty("Display", JsonPrimitive("BLOCK"))

    private fun isInFlow(child: IRComponent): Boolean =
        keyword(child.properties, "Position") !in setOf("ABSOLUTE", "FIXED") &&
            keyword(child.properties, "Float") in setOf("", "NONE") && keyword(child.properties, "Display") != "NONE"

    /** Block-level by its `display`, and not a bare text box (VerticalInlineLeaf). */
    private fun isBlockLevel(child: IRComponent): Boolean =
        keyword(child.properties, "Display") in BLOCK_LEVEL &&
            (UaBlockMarginFontBasis.uaBlockMarginEm(child._tag) != null || !VerticalInlineLeaf.isInline(child))

    private fun keyword(properties: List<IRProperty>, type: String): String =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)
            .orEmpty().uppercase().replace('-', '_')
}
