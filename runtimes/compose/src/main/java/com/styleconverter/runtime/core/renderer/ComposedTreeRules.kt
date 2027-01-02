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
//      an item with children, a transform or round corners is rewritten (an
//      inline box is not transformable and is painted line by line, by tag or
//      by declaration: InlineNotTransformable);
//      any other leaf draws the same either way.
//      (display-contents-flex-001: "0" stood beside its "S", not under it.)
//  T3  Two or more cells directly in a table share one anonymous row
//      (CSS 2.1 §17.2.1 rule 2), also when their rows are `contents`.
//      (display-contents-tr-001: "PA" stood above "SS".)
//  T4  An inline box that declares nothing else and holds only inline-blocks
//      adds nothing to its line, so they stand in its place (CSS 2.1 §9.2.2).
//      The runtimes give every element a block of its own and stacked them
//      (css-cascade/all-prop-002, two inline boxes of 50 px each).
//  T5  An item of a wrapping column keeps the height it had in the container's
//      width when its line turns out wider, and is as wide as the line when it
//      stretches (ColumnWrapItemSize).
//  T6  `z-index` says nothing on a box without a `position` that is no item
//      either (CSS 2.2 §9.9.1). Compose orders by it all the same: a plain
//      block with `z-index: 9` covered the sticky header. (Wave 63.)
//  T7  Ordinary boxes directly in a table share one anonymous cell (OwnCell).
//
// Every untouched component keeps its instance: render keys and captures of
// the rest of the corpus do not move. Twin: Renderer/ComposedTreeRules.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.flexbox.ColumnWrapItemSize
import com.styleconverter.runtime.table.OwnCell
import com.styleconverter.runtime.table.TableBodyForest
import com.styleconverter.runtime.table.TableBoxTree
import com.styleconverter.runtime.transforms.InlineNotTransformable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object ComposedTreeRules {

    /** The boxes of a document; those beside a flex or grid body are its items. */
    fun applied(roots: List<IRComponent>): List<IRComponent> {
        val areItems = roots.any { it.role == "body-root" && display(it) in ITEM_CONTAINERS }
        return roots.map { walk(if (areItems) it else withoutIdleLevel(it), isItem = false) }
    }

    fun applied(root: IRComponent): IRComponent = applied(listOf(root)).single()

    /** T6. A state, a media block or an animation could place the box. */
    private fun withoutIdleLevel(c: IRComponent): IRComponent =
        if (c.properties.none { it.type == "ZIndex" } || (keyword(c, "Position") ?: "STATIC") != "STATIC" ||
            c.selectors.isNotEmpty() || c.media.isNotEmpty() || c.properties.any { it.type.startsWith("Animation") }) c
        else c.copy(properties = c.properties.filterNot { it.type == "ZIndex" })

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
        if (isItem) out = InlineNotTransformable.blockifiedItem(out)
        val children = out.children ?: return out
        // A contents wrapper hands its own role on: its children are the items.
        val kidsAreItems = if (contents) isItem else display(out) in ITEM_CONTAINERS
        val walked = children.flatMap { child ->
            walk(if (kidsAreItems) child else withoutIdleLevel(child), kidsAreItems).let { if (kidsAreItems || out.runs != null) listOf(it) else opened(it) }     // T4
        }
        if (walked.size != children.size || walked.indices.any { walked[it] !== children[it] }) out = out.copy(children = walked)
        return withSharedRow(OwnCell.applied(ColumnWrapItemSize.resolved(out)))                // T3, T7, T5
    }

    /** The inline-blocks of a bare inline box, or the box itself. */
    private fun opened(box: IRComponent): List<IRComponent> {
        val atoms = box.children.orEmpty()
        val bare = display(box) == "INLINE" && box.properties.all { it.type == "Display" || it.type == "All" } &&
            box._text.isNullOrBlank() && box.role == null && box.pseudos == null && box.selectors.isEmpty() && box.media.isEmpty() &&
            box.variables.isNullOrEmpty()                      // its custom properties are for the children
        return if (bare && atoms.isNotEmpty() && atoms.all { display(it) == "INLINE_BLOCK" }) atoms else listOf(box)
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
            children = flow, role = TableBodyForest.ANONYMOUS_ROLE, isMade = true,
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
