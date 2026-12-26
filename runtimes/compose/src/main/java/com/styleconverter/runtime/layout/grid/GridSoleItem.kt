package com.styleconverter.runtime.layout.grid

// Wave 57 (lane L10, U4) — a grid with ONE in-flow item and a definite height or
// min-height: the row and the column the item really stands in. Twin of SwiftUI
// StyleEngine/layout/grid/GridSoleItem.swift.
//
// Both grid layouts size a row from its content unless the template gives it px.
// css-grid-2 §12.7/§12.8 says more: a lone `1fr` row takes the container's
// height or min-height, and a lone `auto` row is stretched to it. So
// css-contain/contain-inline-size-grid-stretches-auto-rows (min-height 100, an
// item 50 high with `align-self: end`) painted a 100x50 block, because the item
// was moved to the end of a 50 px row, onto the box above it.
//
// And `repeat(auto-fit, minmax(0, 1fr))` (§7.2.3.2) is one column per item here:
// a track of minimum 0 repeats forever, and every column without an item
// collapses. Neither runtime expanded it, so contain-inline-size-grid-auto-fit
// painted nothing at all.
//
// With one item the used sizes are known without a second grid pass, so they are
// written on the wire before rendering: the row as px, or, for the auto-fit
// column, the grid as the plain block it is equal to. One rewrite over the
// composed canvas's roots; whatever cannot be proven keeps its instance.
// NOT modelled: more than one item, and an item whose content height is unknown.
//
// In a vertical writing mode the COLUMN runs down the page, so there the lone
// column takes the height (wave 58, [upright]).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

object GridSoleItem {

    /** The composed canvas's [roots] with every provable one-item grid resolved, at any depth. */
    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        val out = roots.map(::deep)
        // The same instance when nothing changed, so callers can compare by identity.
        return if (out.indices.all { out[it] === roots[it] }) roots else out
    }

    /** One subtree. A vertical writing mode is inherited and turns the axes round: [upright] owns all below it. */
    private fun deep(c: IRComponent): IRComponent {
        val turned = (keyword(c, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB"
        // Wave 59 (L8 U6): `repeat(auto-fill, …)` in a box as wide as its content.
        val known = if (turned) c else GridFewestRepeat.resolve(c)
        return withKids(known, if (turned) ::deepUpright else ::deep).let { if (turned) upright(it) else resolve(it) }
    }

    /** The same below a vertical box; a box that turns back to horizontal is left alone, as before. */
    private fun deepUpright(c: IRComponent): IRComponent =
        if (keyword(c, "WritingMode") == "HORIZONTAL_TB") c else upright(withKids(c, ::deepUpright))

    /** [c] with [f] over its children; the same instance when none of them changed. */
    private fun withKids(c: IRComponent, f: (IRComponent) -> IRComponent): IRComponent {
        val kids = c.children ?: return c
        val done = kids.map(f)
        return if (done.indices.all { done[it] === kids[it] }) c else c.copy(children = done)
    }

    /**
     * Wave 58 (L6) — a one-column grid in a VERTICAL mode with a definite height:
     * the column's size is a height, a lone `auto` or `fr` column takes all of it
     * (css-grid-2 §12.7, §12.8), and `justify-self: normal` stretches the item to
     * its column. The orange frame of css-writing-modes/
     * img-intrinsic-size-contribution-001 stayed 100 px high in a 148 px column.
     * A min-height, because content that is higher makes the column higher.
     */
    private fun upright(grid: IRComponent): IRComponent {
        if (keyword(grid, "Display") != "GRID" || !plain(grid) || grid.properties.any { it.type in GRID_BAILS }) return grid
        val item = grid.children.orEmpty().singleOrNull { !isOutOfFlow(it) } ?: return grid
        if (item.properties.any { it.type in ITEM_BAILS && it.type != "WritingMode" || it.type.startsWith("Margin") && !isZero(it.data) }) return grid
        // §11.1: an image keeps its own size; a declared height is the used one,
        // and a declared width would change its meaning with `box-sizing` below.
        if (SIZES.any { value(item, it) != null } || item._tag in REPLACED) return grid
        if (keyword(grid, "JustifyContent") !in STRETCHY || !isOneFlexibleTrack(grid, "GridTemplateColumns")) return grid
        val align = keyword(item, "JustifySelf").takeIf { it != "AUTO" } ?: keyword(grid, "JustifyItems")
        if (align !in STRETCHY) return grid
        val height = definiteHeight(grid) ?: return grid
        if ((bands(item) ?: return grid) >= height) return grid
        // The column holds the item's BORDER box; with no width of its own only the height reads this.
        val filled = item.copy(properties = item.properties +
            IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")) + IRProperty("MinHeight", px(height)))
        return grid.copy(children = grid.children?.map { if (it === item) filled else it })
    }

    private fun isZero(data: JsonElement): Boolean = ValueExtractors.extractDp(data)?.value == 0f

    private val SIZES = listOf("Height", "Width", "MinWidth", "MaxWidth")

    private val REPLACED = setOf("img", "embed", "object", "video", "canvas", "iframe", "svg")

    /** [grid] with its one row (or its one auto-fit column) written out, or the same instance. */
    fun resolve(grid: IRComponent): IRComponent {
        if (keyword(grid, "Display") != "GRID" || !plain(grid)) return grid
        if (grid.properties.any { it.type in GRID_BAILS }) return grid
        val item = grid.children.orEmpty().singleOrNull { !isOutOfFlow(it) } ?: return grid
        if (!plain(item) || item.properties.any { it.type in ITEM_BAILS || it.type.startsWith("Margin") }) return grid
        // §12.7/§12.8 hand out the height only when `align-content` lets the row stretch.
        if (keyword(grid, "AlignContent") !in STRETCHY || !isOneFlexibleRow(grid)) return grid
        val height = definiteHeight(grid) ?: return grid
        val own = outerHeight(item) ?: return grid
        if (own >= height) return grid                                  // nothing left to hand out
        val align = keyword(item, "AlignSelf").takeIf { it != "AUTO" } ?: keyword(grid, "AlignItems")
        val stretches = align in STRETCHY && value(item, "Height") == null
        if (isAutoFitColumn(grid)) return if (stretches) asBlock(grid, item, height) else grid
        // A start-aligned item stands at the row's top however high the row is.
        if (!stretches && align !in END_SIDE) return grid
        val row = IRProperty("GridTemplateRows", JsonArray(listOf(JsonObject(mapOf("px" to JsonPrimitive(height))))))
        return grid.copy(
            properties = grid.properties.filterNot { it.type == "GridTemplateRows" } + row,
            children = grid.children?.map { if (it === item) withRealEnd(it) else it })
    }

    /**
     * The one auto-fit column is as wide as the grid and its row as high: a block
     * box with a block child of that height. The Grid* wires go with the display.
     */
    private fun asBlock(grid: IRComponent, item: IRComponent, height: Double): IRComponent {
        // The width must be free to stretch too, and an out-of-flow box takes its place from the grid.
        if (grid.children?.size != 1 || value(item, "Width") != null) return grid
        if (keyword(item, "JustifySelf") !in STRETCHY + "AUTO" || keyword(grid, "JustifyItems") !in STRETCHY) return grid
        val filled = item.copy(properties = item.properties +
            IRProperty("Height", px(height - (bands(item) ?: return grid))))         // content-box, as declared sizes are here
        return grid.copy(
            properties = grid.properties.filterNot { it.type.startsWith("Grid") }
                .map { if (it.type == "Display") IRProperty("Display", JsonPrimitive("BLOCK")) else it },
            children = listOf(filled))
    }

    /** css-align-3 §4.2: a `last baseline` item alone in its row falls back to `safe end`. */
    private fun withRealEnd(item: IRComponent): IRComponent =
        if (keyword(item, "AlignSelf") != "LAST_BASELINE") item
        else item.copy(properties = item.properties.map {
            if (it.type == "AlignSelf") IRProperty("AlignSelf", JsonPrimitive("END")) else it })

    /** Is the explicit row list absent, `auto`, or one `fr` of at least 1 (§12.7.1: less takes less)? */
    private fun isOneFlexibleRow(grid: IRComponent): Boolean = isOneFlexibleTrack(grid, "GridTemplateRows")

    private fun isOneFlexibleTrack(grid: IRComponent, template: String): Boolean {
        val rows = value(grid, template) ?: return true
        if (rows is JsonPrimitive) return rows.contentOrNull?.lowercase() in setOf("auto", "none")
        val fr = ((rows as? JsonArray)?.singleOrNull() as? JsonObject)?.get("fr") as? JsonPrimitive
        return (fr?.doubleOrNull ?: 0.0) >= 1.0
    }

    /** Is the column list exactly `repeat(auto-fit, minmax(0, <n>fr))`, n at least 1? */
    private fun isAutoFitColumn(grid: IRComponent): Boolean {
        val expr = ((value(grid, "GridTemplateColumns") as? JsonObject)?.get("expr") as? JsonPrimitive)?.contentOrNull
        val fr = AUTO_FIT.matchEntire(expr?.trim()?.lowercase() ?: return false)?.groupValues?.get(1)
        return (fr?.toDoubleOrNull() ?: 0.0) >= 1.0
    }

    /** The larger of px `height` and `min-height`; null when either is something else (a max may cut both). */
    private fun definiteHeight(grid: IRComponent): Double? {
        val wires = listOf("Height", "MinHeight").mapNotNull { value(grid, it) }
        val known = wires.mapNotNull { ValueExtractors.extractDp(it)?.value?.toDouble() }
        return known.maxOrNull()?.takeIf { known.size == wires.size && it > 0.0 }
    }

    /** The item's border-box height, or null when its content decides it. */
    private fun outerHeight(item: IRComponent): Double? {
        val bands = bands(item) ?: return null
        val declared = value(item, "Height")
        if (declared != null) return ValueExtractors.extractDp(declared)?.let { it.value + bands }
        return bands.takeIf { item._text.isNullOrEmpty() && item.children.isNullOrEmpty() }   // an empty box
    }

    /** Vertical padding and border of [c], null when one of them is not px. */
    private fun bands(c: IRComponent): Double? = BANDS.filter { value(c, it) != null }
        .map { ValueExtractors.extractDp(value(c, it))?.value?.toDouble() ?: return null }.sum()

    /** No own text, runs, generated boxes or live state. */
    private fun plain(c: IRComponent): Boolean = c._text.isNullOrBlank() && c.runs.isNullOrEmpty() &&
        c.pseudos == null && c.selectors.isEmpty() && c.media.isEmpty()

    /** css-grid-2 §9: an absolutely positioned child is no grid item. */
    private fun isOutOfFlow(c: IRComponent): Boolean = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    /** The LAST [type] wire (the cascade's winner). */
    private fun value(c: IRComponent, type: String): JsonElement? =
        c.properties.lastOrNull { it.type == type }?.data

    /** Its SHOUTY keyword, null when absent. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(value(c, type))?.uppercase()?.replace('-', '_')

    /** One pixel length in the converter's own shape. */
    private fun px(v: Double): JsonElement =
        JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(v)))

    private val AUTO_FIT = Regex("""repeat\(\s*auto-fit\s*,\s*minmax\(\s*0(?:px)?\s*,\s*([0-9.]+)fr\s*\)\s*\)""")
    private val STRETCHY = setOf(null, "NORMAL", "STRETCH")
    /** Alignments that read the row's far edge; the baseline one only through [withRealEnd]. */
    private val END_SIDE = setOf("END", "FLEX_END", "CENTER", "LAST_BASELINE")
    private val BANDS = listOf("PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth")
    /** Wires that add tracks, or change what the height means: no sum here covers them. */
    private val GRID_BAILS = setOf("GridTemplateAreas", "GridAutoRows", "GridAutoColumns", "GridAutoFlow",
        "MaxHeight", "BlockSize", "MinBlockSize", "MaxBlockSize", "BoxSizing", "AspectRatio", "Direction")
    /** Wires that place the item elsewhere or size it from the row. */
    private val ITEM_BAILS = setOf("GridRowStart", "GridRowEnd", "GridColumnStart", "GridColumnEnd", "GridArea",
        "GridRow", "GridColumn", "MinHeight", "MaxHeight", "BlockSize", "InlineSize", "BoxSizing", "AspectRatio",
        "WritingMode", "Float", "Display")
}
