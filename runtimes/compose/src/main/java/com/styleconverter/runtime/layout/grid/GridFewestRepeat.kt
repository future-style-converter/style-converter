package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/**
 * `repeat(auto-fill, <px tracks>)` in a box that takes its width from its content.
 *
 * css-grid-2 §7.2.3.2: without a definite width or maximum the tracks repeat the
 * fewest times that reach the minimum width, and at least once. So the width a
 * `fit-content` box gets from such a grid is known before layout: one repetition,
 * when that covers the grid's `min-width`. Both grid layouts read the repeat only
 * where a width is given, so the grid of css-values/calc-size/calc-size-grid-repeat
 * was as wide as its `min-width`.
 *
 * One rewrite: the tracks once, and the width they make. A px maximum and a minimum
 * of more than one repetition are left alone. Twin: SwiftUI GridFewestRepeat.swift.
 */
internal object GridFewestRepeat {

    /** [box] with its only child, such a grid, written out, or the same instance. */
    fun resolve(box: IRComponent): IRComponent {
        if (keyword(box, "Width") !in CONTENT_WIDTHS || !box._text.isNullOrEmpty()) return box
        val grid = box.children?.singleOrNull() ?: return box
        return box.copy(children = listOf(once(grid) ?: return box))
    }

    private fun once(grid: IRComponent): IRComponent? {
        if (keyword(grid, "Display") != "GRID" || grid.selectors.isNotEmpty() || grid.media.isNotEmpty()) return null
        if (grid.properties.any { it.type in BAILS || it.type.startsWith("Border") }) return null
        val repeat = (data(grid, "GridTemplateColumns") as? JsonArray)?.singleOrNull() as? JsonObject ?: return null
        if ((repeat["repeat"] as? JsonPrimitive)?.contentOrNull != "auto-fill") return null
        val tracks = repeat["tracks"] as? JsonArray ?: return null
        val sizes = tracks.map { ((it as? JsonObject)?.get("px") as? JsonPrimitive)?.floatOrNull ?: return null }
        if (sizes.isEmpty()) return null
        val gap = if (sizes.size == 1) 0f else px(grid, "ColumnGap") ?: 0f
        val content = sizes.sum() + gap * (sizes.size - 1)
        // Padding belongs to a border-box width and stands outside a content-box one.
        val padding = (px(grid, "PaddingLeft") ?: 0f) + (px(grid, "PaddingRight") ?: 0f)
        val width = if (keyword(grid, "BoxSizing") == "BORDER_BOX") content + padding else content
        if (data(grid, "MinWidth") != null && (px(grid, "MinWidth") ?: return null) > width) return null
        if (!liftsNothing(data(grid, "MaxWidth"))) return null
        val kept = grid.properties.filterNot { it.type in setOf("GridTemplateColumns", "MaxWidth") }
        return grid.copy(properties = kept + IRProperty("GridTemplateColumns", tracks) +
            IRProperty("Width", JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(width)))))
    }

    /**
     * No maximum, or a calc-size() of a content width that is at least this width:
     * it cannot be resolved while the content width is measured, and then does not bind.
     */
    private fun liftsNothing(max: JsonElement?): Boolean {
        val o = max as? JsonObject ?: return max == null
        fun number(key: String) = (o[key] as? JsonPrimitive)?.floatOrNull
        return (o["type"] as? JsonPrimitive)?.contentOrNull == "calc-size" &&
            (o["basis"] as? JsonPrimitive)?.contentOrNull in setOf("min-content", "max-content", "fit-content") &&
            (number("factor") ?: 0f) >= 1f && (number("offsetPx") ?: -1f) >= 0f
    }

    private fun data(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data

    private fun px(c: IRComponent, type: String): Float? =
        ((data(c, type) as? JsonObject)?.get("px") as? JsonPrimitive)?.floatOrNull

    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(data(c, type))?.uppercase()?.replace('-', '_')

    private val CONTENT_WIDTHS = setOf("FIT_CONTENT", "MIN_CONTENT", "MAX_CONTENT")

    /** Another width, another axis, or a place outside the flow. */
    private val BAILS = setOf("Width", "InlineSize", "MinInlineSize", "MaxInlineSize", "WritingMode", "AspectRatio",
        "Position", "Float", "MarginLeft", "MarginRight", "MarginInlineStart", "MarginInlineEnd",
        "PaddingInlineStart", "PaddingInlineEnd", "Gap", "JustifySelf")
}
