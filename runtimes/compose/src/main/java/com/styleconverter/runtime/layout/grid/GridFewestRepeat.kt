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
 * A px `min-width` of the box that is wider than that is the width the grid then has
 * to fill, and a definite width holds as many repetitions as fit. Any other minimum
 * or maximum of the box is not known here, and the grid is left alone.
 *
 * One rewrite: the tracks, and the width they stand in. A px maximum and a minimum of
 * more than one repetition of the grid itself are left alone too. Twin: SwiftUI
 * GridFewestRepeat.swift.
 */
internal object GridFewestRepeat {

    /** [box] with its only child, such a grid, written out, or the same instance. */
    fun resolve(box: IRComponent): IRComponent {
        if (keyword(box, "Width") !in CONTENT_WIDTHS || !box._text.isNullOrEmpty()) return box
        val grid = box.children?.singleOrNull() ?: return box
        return box.copy(children = listOf(written(grid, leastWidth(box) ?: return box) ?: return box))
    }

    /** The content width the box has at least: 0 without a `min-width`, null when it is not known here. */
    private fun leastWidth(box: IRComponent): Float? {
        if (box.properties.any { it.type in BOX_BAILS }) return null
        if (data(box, "MinWidth") == null) return 0f
        // A border-box minimum holds the padding and the border as well.
        if (keyword(box, "BoxSizing") == "BORDER_BOX" &&
            box.properties.any { it.type.startsWith("Padding") || it.type.startsWith("Border") }) return null
        return px(box, "MinWidth")
    }

    /** [grid] with its tracks and its width in px, [least] being the narrowest its box can be. */
    private fun written(grid: IRComponent, least: Float): IRComponent? {
        if (keyword(grid, "Display") != "GRID" || grid.selectors.isNotEmpty() || grid.media.isNotEmpty()) return null
        if (grid.properties.any { it.type in BAILS || it.type.startsWith("Border") }) return null
        val repeat = (data(grid, "GridTemplateColumns") as? JsonArray)?.singleOrNull() as? JsonObject ?: return null
        if ((repeat["repeat"] as? JsonPrimitive)?.contentOrNull != "auto-fill") return null
        val tracks = repeat["tracks"] as? JsonArray ?: return null
        val sizes = tracks.map { ((it as? JsonObject)?.get("px") as? JsonPrimitive)?.floatOrNull ?: return null }
        if (sizes.isEmpty()) return null
        val gap = px(grid, "ColumnGap") ?: 0f
        val content = sizes.sum() + gap * (sizes.size - 1)
        // Padding belongs to a border-box width and stands outside a content-box one.
        val padding = (px(grid, "PaddingLeft") ?: 0f) + (px(grid, "PaddingRight") ?: 0f)
        val inside = if (keyword(grid, "BoxSizing") == "BORDER_BOX") padding else 0f
        // More room than one repetition: the box is as wide as its minimum, and the grid fills it.
        val fills = least > content + padding
        val room = least - padding
        val width = (if (fills) room else content) + inside
        if (data(grid, "MinWidth") != null && (px(grid, "MinWidth") ?: return null) > width) return null
        val limit = data(grid, "MaxWidth")
        if (limit != null && (fills || !liftsNothing(limit))) return null
        // The largest number of repetitions that does not overflow; tracks of 0 px have
        // none, and a gap in another unit (a percentage) is not known here.
        val knownGap = data(grid, "ColumnGap") == null || px(grid, "ColumnGap") != null || keyword(grid, "ColumnGap") == "NORMAL"
        if (fills && (content + gap <= 0f || !knownGap)) return null
        val times = if (fills) ((room + gap) / (content + gap)).toInt().coerceAtLeast(1) else 1
        val columns = JsonArray(List(times) { tracks }.flatten())
        val kept = grid.properties.filterNot { it.type in setOf("GridTemplateColumns", "MaxWidth") }
        return grid.copy(properties = kept + IRProperty("GridTemplateColumns", columns) +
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

    /** Limits of the box that are not read here. */
    private val BOX_BAILS = setOf("InlineSize", "MinInlineSize", "MaxWidth", "MaxInlineSize")

    /** Another width, another axis, or a place outside the flow. */
    private val BAILS = setOf("Width", "InlineSize", "MinInlineSize", "MaxInlineSize", "WritingMode", "AspectRatio",
        "Position", "Float", "MarginLeft", "MarginRight", "MarginInlineStart", "MarginInlineEnd",
        "PaddingInlineStart", "PaddingInlineEnd", "Gap", "JustifySelf")
}
