package com.styleconverter.runtime.layout.flexbox

// Wave 58 (lane L25, U1) — the text a flex or grid box holds DIRECTLY, beside
// element children.
//
// css-flexbox-1 §4 (and css-grid-1 §6): "each contiguous sequence of child text
// runs is wrapped in an anonymous block container flex item". The flex and grid
// paths lay out `children` only, so the text was lost:
//   <div style="display:flex">PA<div>SS</div></div>   painted "SS"
// (css-multicol/baseline-000, -003…-006, css-display/display-contents-flex-001).
// This rewrite gives each run a real child, so every path below sees an item.
// A childless box keeps its own text (ChildlessFlexText places it).
//
// The same walk blockifies an `inline` item (css-display-3 §2.7): the item
// `<div class="inline">S<div>0</div></div>` is a block box, so its "0" stands
// under the "S", not beside it.
//
// Twin: StyleEngine/layout/flexbox/FlexOwnTextItems.swift, which leaves a text that only leads to
// the renderer: iOS paints that one already, through its contentOrPlaceholder path.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.TextRanges

object FlexOwnTextItems {

    /** The displays whose children are items. */
    private val ITEM_CONTAINERS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")

    /** The white-space modes that keep a run of spaces, and the spaces around a word. */
    private val PRESERVING = setOf("PRE", "PRE_WRAP", "BREAK_SPACES")

    /**
     * [component] with its text runs as anonymous children, in `meta.runs`
     * order, and its `inline` items blockified. The same instance when there is
     * nothing to do.
     *
     * Call it BEFORE display:contents children are spliced away: the runs name
     * the children the wire has.
     */
    fun withTextItems(component: IRComponent): IRComponent {
        val children = component.children
        if (children.isNullOrEmpty() || component._text.isNullOrBlank()) return component
        if (keyword(component.properties, "Display") !in ITEM_CONTAINERS) return component
        // Without runs the text leads, the order every other box gives it.
        val plan = InlineRunPlan.resolve(component.runs, children)
        val items = if (plan == null) listOf(ownTextItem(component, component._text)) + children
        else plan.entries.mapIndexedNotNull { at, entry ->
            when (entry) {
                is InlineRunPlan.Entry.Child -> children[entry.index]
                is InlineRunPlan.Entry.Text -> entry.text
                    .takeIf { makesAnItem(it, component.properties) }
                    ?.let { pieceItem(component, at, it) }
            }
        } + plan.unreferenced.map { children[it] }
        return component.copy(children = items, _text = null, runs = null)
    }

    /** The words alone in a row are an item as wide as they are (css-flexbox-1 §4): `text-align` has no room to move them in. */
    fun hugsWords(properties: List<IRProperty>): Boolean = keyword(properties, "Display") in ROWS &&
        keyword(properties, "FlexDirection")?.startsWith("COLUMN") != true
    private val ROWS = setOf("FLEX", "INLINE_FLEX")

    /** [component] with every `inline` item computed to `block`; the same
     *  instance when no item is. Call it AFTER display:contents is resolved. */
    fun blockified(component: IRComponent): IRComponent {
        val children = component.children
        if (children.isNullOrEmpty() || children.none(::isInline)) return component
        if (keyword(component.properties, "Display") !in ITEM_CONTAINERS) return component
        return component.copy(children = children.map { child ->
            // No Display at all is this runtime's block box.
            if (isInline(child)) child.copy(properties = child.properties.filterNot { it.type == "Display" })
            else child
        })
    }

    /** §4: a run of white space alone is not rendered, unless it is preserved. */
    private fun makesAnItem(run: String, properties: List<IRProperty>) =
        run.isNotBlank() || (run.isNotEmpty() && keyword(properties, "WhiteSpace") in PRESERVING)

    /** The item of the whole [text]: the bold words and ranged lines count from its trimmed start. */
    private fun ownTextItem(container: IRComponent, text: String): IRComponent {
        val item = textItem(container, 0, text)
        val lead = text.indexOf(item._text!!)
        val ranged = TextRanges.moved(item.copy(textStyles = container.textStyles), -lead)
        return TextRanges.cut(ranged, item._text.length)
    }

    /** The item of one piece of `meta.runs`: only a line under the WHOLE text; a ranged one would name other letters here. */
    private fun pieceItem(container: IRComponent, at: Int, run: String): IRComponent {
        val item = textItem(container, at, run)
        val whole = item.decorations?.filter { it.start == null && it.end == null }
        if (whole?.size != item.decorations?.size || container.textStyles != null) PropertyTracker.markUnhandled("FlexOwnTextItems::ranges-in-runs")
        return item.copy(decorations = whole)
    }

    /** The anonymous item: no style of its own (css-flexbox-1 §4 — it inherits). */
    private fun textItem(container: IRComponent, at: Int, run: String) = IRComponent(
        id = "${container.id}::text-item-$at",
        name = "${container.name}::text-item-$at",
        // The item starts and ends a line, where collapsible space is removed
        // (css-text-3 §4.1.2).
        _text = if (keyword(container.properties, "WhiteSpace") in PRESERVING) run else run.trim(),
        decorations = container.decorations,
        lang = container.lang,
    )

    private fun isInline(child: IRComponent) = keyword(child.properties, "Display") == "INLINE"

    private fun keyword(properties: List<IRProperty>, type: String): String? =
        properties.lastOrNull { it.type == type }
            ?.let { ValueExtractors.extractKeyword(it.data) }?.uppercase()?.replace('-', '_')
}
