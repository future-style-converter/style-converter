package com.styleconverter.runtime.core.renderer

// Wave 58 (lane L30) — box-tree rules that look at a box AND its parent, run
// once on the composed tree (SlotComposer) before anything else reads it: the
// page lift, the margin planner and the renderer then agree about the boxes.
//
//  T1  `display: contents` generates no box, so `position`, the insets and
//      `z-index` have nothing to act on (css-display-3 §2.5). ContentsUnboxing
//      keeps the wrapper of a positioned contents element — right for a raw
//      tree, where the page lift would still see its position — so the
//      declarations go away here and it unboxes like any other.
//      (css-display display-contents-oof-001/-002: a red box at the top right.)
//  T2  A flex or grid item is block-level: an `inline` item becomes a `block`
//      (css-display-3 §2.7), also when it sits in a `contents` wrapper. Only
//      an item with children is rewritten; a leaf draws the same either way.
//      (display-contents-flex-001: "0" stood beside its "S", not under it.)
//  T3  Two or more cells directly in a table share one anonymous row
//      (CSS 2.1 §17.2.1 rule 2), also when their rows are `contents`.
//      (display-contents-tr-001: "PA" stood above "SS".)
//
// Every untouched component keeps its instance: render keys and captures of
// the rest of the corpus do not move. Twin: Renderer/ComposedTreeRules.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.TableBodyForest
import com.styleconverter.runtime.table.TableBoxTree
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object ComposedTreeRules {

    /** [root] with the three rules applied to it and everything below it. */
    fun applied(root: IRComponent): IRComponent = walk(root, isItem = false)

    /** [isItem]: the box takes part in a flex or grid layout as an item. */
    private fun walk(component: IRComponent, isItem: Boolean): IRComponent {
        var out = component
        val contents = ContentsUnboxing.isDisplayContents(out.properties)
        // A selector or media bucket could change `display`: leave such an element whole.
        val fixed = out.selectors.isEmpty() && out.media.isEmpty()
        if (contents && fixed && out.properties.any { it.type in POSITIONING }) {              // T1
            out = out.copy(properties = out.properties.filterNot { it.type in POSITIONING })
        }
        if (isItem && fixed && display(out) == "INLINE" && !out.children.isNullOrEmpty()) {    // T2
            out = out.copy(properties = out.properties.map {
                if (it.type == "Display") IRProperty("Display", JsonPrimitive("BLOCK")) else it
            })
        }
        val children = out.children ?: return out
        // A contents wrapper hands its own role on: its children are the items.
        val kidsAreItems = if (contents) isItem else display(out) in ITEM_CONTAINERS
        val walked = children.map { walk(it, kidsAreItems) }
        if (walked.indices.any { walked[it] !== children[it] }) out = out.copy(children = walked)
        return withSharedRow(out)                                                              // T3
    }

    /** A table whose in-flow children are all cells, two or more, gets the row they lack. */
    private fun withSharedRow(table: IRComponent): IRComponent {
        if (TableBoxTree.roleOf(table, useUaTagDefaults = true) != TableBoxTree.Role.TABLE) return table
        val boxes = ContentsUnboxing.unboxChildren(table.children) ?: return table
        val (loose, flow) = boxes.partition { keyword(it, "Position") in setOf("ABSOLUTE", "FIXED") }
        if (flow.size < 2 ||
            flow.any { TableBoxTree.roleOf(it, useUaTagDefaults = true) != TableBoxTree.Role.CELL } ||
            flow.any(::hasPercentageHeight)) return table
        val row = IRComponent(
            id = table.id + "#row", name = table.name + "#row",
            properties = listOf(IRProperty("Display", JsonPrimitive("TABLE_ROW"))),
            // The marker keeps the demo cell stroke away, as in AnonymousTableFixup.
            children = flow, role = TableBodyForest.ANONYMOUS_ROLE,
        )
        return table.copy(children = listOf(row) + loose)
    }

    /** css-tables-3 §3.8 gives such a cell the row's height only in a second pass, which no runtime makes. */
    private fun hasPercentageHeight(cell: IRComponent): Boolean {
        val height = cell.properties.lastOrNull { it.type == "Height" }?.data as? JsonObject ?: return false
        return height["type"] == JsonPrimitive("percentage")
    }

    /** Has [table] the row of rule T3? Its cells then hug their text (TableCellHug), or the first took it all. */
    fun hasSharedRow(table: IRComponent): Boolean {
        val row = table.children?.firstOrNull() ?: return false
        return row.id == table.id + "#row" && row.children.orEmpty().size >= 2
    }

    /** The last declaration of [type] as an upper-case keyword, or null. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)
            ?.uppercase()?.replace('-', '_')

    private fun display(c: IRComponent) = keyword(c, "Display")

    private val ITEM_CONTAINERS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val POSITIONING = setOf("Position", "Top", "Right", "Bottom", "Left", "ZIndex",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd")
}
