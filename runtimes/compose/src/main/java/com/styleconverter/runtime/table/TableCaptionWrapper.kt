package com.styleconverter.runtime.table

// Wave 57 (lane L11, U3) — the table WRAPPER box of CSS 2.1 §17.4.
//
// A `<table>` with a caption generates two boxes: a wrapper block that holds
// the caption(s) and the table GRID box. Overflow clip, border, background,
// size and border-spacing belong to the grid; position, float and margins to
// the wrapper. This runtime drew one box, so the clip and the spacing band
// covered the caption too: CSS2/css21-errata/s-11-1-1b-001 kept a red strip at
// the caption's height that the grid's `overflow: hidden` should have cut, and
// (iOS) css-tables/caption-relative-positioning stood 2 px inside a band that
// a table without rows does not have.
//
// A pure rewrite: every table without a caption comes back as the same
// instance. Not modelled: the wrapper is as wide as its container, not as the
// grid, so a caption's own text is not centred over a narrower table.
// Twin of the iOS TableCaptionWrapper.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object TableCaptionWrapper {

    /** What the id of the box with the rows has behind that of the table. */
    const val GRID = "#grid"

    /** §17.4: what the author writes on the table but the WRAPPER uses. */
    private val WRAPPER_TYPES = setOf(
        "Position", "Float", "Clear", "Top", "Right", "Bottom", "Left", "ZIndex",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "MarginBlockStart", "MarginBlockEnd", "MarginInlineStart", "MarginInlineEnd",
    )

    /** Inherited, but read by the grid itself: these stay where the author put them. */
    private val GRID_INHERITED = setOf("BorderCollapse", "BorderSpacing", "CaptionSide", "EmptyCells")

    /** Declarations that give a grid without rows a box of its own after all. */
    private val GRID_BOX = Regex("^(Height|MinHeight|BlockSize|Padding.*|Border(Top|Right|Bottom|Left).*)$")

    /** The box's css-tables-3 §2.1 role, the HTML tag included. */
    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

    /** Out of flow (§9.3): such a child stays with the grid, wherever it stands. */
    private fun isOutOfFlow(c: IRComponent): Boolean =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Position" }?.data)
            ?.uppercase() in setOf("ABSOLUTE", "FIXED")

    /** Does [caption] stand below the grid? `caption-side` inherits from the table. */
    private fun isBottom(caption: IRComponent, table: IRComponent): Boolean {
        val data = (caption.properties + table.properties).firstOrNull { it.type == "CaptionSide" }?.data
        // The wire spells it {"type":"bottom"}; a bare keyword is accepted too.
        val word = ((data as? JsonObject)?.get("type") as? JsonPrimitive)?.content
            ?: ValueExtractors.extractKeyword(data)
        return word?.uppercase()?.replace('-', '_') in setOf("BOTTOM", "BLOCK_END")
    }

    /** [table] as wrapper + caption(s) + grid, or the same instance. */
    fun resolve(table: IRComponent): IRComponent {
        val children = table.children ?: return table                   // the cheap test first
        if (children.none { role(it) == TableBoxTree.Role.CAPTION } ||
            role(table) != TableBoxTree.Role.TABLE) return table
        // A state or media rule could move a margin or the clip at run time, and the
        // split below is static: such a table keeps its one box.
        if (table.selectors.isNotEmpty() || table.media.isNotEmpty()) return table
        val captions = children.filter { role(it) == TableBoxTree.Role.CAPTION && !isOutOfFlow(it) }
        if (captions.isEmpty()) return table
        val rest = children.filter { c -> captions.none { it === c } }
        // Inherited values go to the wrapper: the caption inherits them from the
        // table, and an em font size must not be applied twice.
        var (outer, inner) = table.properties.partition {
            it.type in WRAPPER_TYPES ||
                (it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES && it.type !in GRID_INHERITED)
        }
        // Wave 60: the wrapper is as wide as the grid (§17.4). A `<table>` counts its
        // border into its width, so the same declaration makes both boxes equal; a
        // percentage is the wrapper's, of which the grid takes all.
        val width = inner.lastOrNull { it.type == "Width" }
        val isShare = TableSpanGrid.percentage(width) != null
        if (width != null && table._tag?.lowercase() == "table" && (isShare || ValueExtractors.extractDp(width.data) != null)) {
            outer = outer + width + IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX"))
            if (isShare) inner = inner.map { if (it.type == "Width") IRProperty("Width", TableCellContent.FULL) else it }
        }
        // Without a width it is the grid that says it; the caption breaks its text inside (CaptionWidth).
        else if (width == null) outer = outer + IRProperty("Width", JsonPrimitive("max-content"))
        val grid = table.copy(id = table.id + GRID, name = table.name + GRID,
            properties = inner, children = rest)
        // No rows and no declared box: the grid is 0 high and has no spacing band.
        val gridShows = rest.isNotEmpty() || inner.any { GRID_BOX.matches(it.type) }
        val (below, above) = captions.partition { isBottom(it, table) }
        return IRComponent(
            // The parent keyed its margin plan by this id, so the outer box keeps it.
            id = table.id, name = table.name,
            // §17.4: the wrapper establishes a block formatting context.
            properties = outer + IRProperty("Display", JsonPrimitive("FLOW_ROOT")),
            children = above + (if (gridShows) listOf(grid) else emptyList()) + below,
            lang = table.lang, slot = table.slot, variables = table.variables,
        )
    }
}
