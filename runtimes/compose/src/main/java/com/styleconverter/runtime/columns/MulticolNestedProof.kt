// Wave 58 lane L3 (U3-nested-rows-compose): what MulticolNestedRows can PROVE
// from the document — where a box stands in its strip and how high it is.
// Line by line the private half of MulticolNestedRows.swift; a place that is
// not proven gets no entry and the container keeps its old picture.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal object MulticolNestedProof {

    /** Border and padding above and below the content, and the top border alone. */
    class Bands(val top: Double, val bottom: Double, val borderTop: Double)

    /** Properties that make the height or the place of a box unknown here. */
    private val REFUSED = setOf(
        "Float", "MinHeight", "MaxHeight", "BlockSize", "AspectRatio", "Transform", "WritingMode")

    /** The border-box height of [box] when px values prove it, or null. */
    fun flowHeightPx(box: IRComponent): Double? {
        // Only a plain block stacks at a known place (CSS 2.1 §8.3.1, §9.5).
        if (!isPlainBlock(box) || !marginsAreZero(box)) return null
        val band = bandsPx(box) ?: return null
        if (declares(box, "Height")) {
            val height = px(box, "Height") ?: return null
            // A first child's top margin leaves through a zero top band and
            // moves this box (§8.3.1): its place is not proven then.
            if (leadingMarginEscapes(box)) return null
            // css-sizing-3 §3: a border-box height already holds the bands.
            return if (keyword(box, "BoxSizing") == "BORDER_BOX") height else height + band.top + band.bottom
        }
        // Auto height: the in-flow children stacked; text needs a layout.
        if (!box._text.isNullOrEmpty()) return null
        var sum = band.top + band.bottom
        for (child in box.children.orEmpty()) {
            if (isOutOfFlow(child)) continue
            sum += flowHeightPx(child) ?: return null
        }
        return sum
    }

    /** A block box of the document alone: no other display, no generated box, nothing refused. */
    fun isPlainBlock(box: IRComponent): Boolean {
        val display = keyword(box, "Display")
        if ((display != null && display != "BLOCK") || box.pseudos != null) return false
        return box.properties.none { it.type in REFUSED }
    }

    /** True when a top margin inside [box] may collapse through its top edge, or that cannot be told. */
    private fun leadingMarginEscapes(box: IRComponent): Boolean {
        // A multicol container is a formatting context of its own: margins stay inside.
        if (isMulticol(box)) return false
        val band = bandsPx(box) ?: return true
        if (band.top > 0) return false
        val first = box.children.orEmpty().firstOrNull { !isOutOfFlow(it) } ?: return false
        // A float is not in the flow and what follows may get clearance: not told here.
        if (declares(first, "Float") || !marginsAreZero(first)) return true
        return leadingMarginEscapes(first)
    }

    /** Records the inner containers under [box], whose border box starts at [topPx] of the outer strip. */
    fun walk(box: IRComponent, topPx: Double, columnHeightPx: Double, found: MutableMap<String, MulticolNestedRows.Cuts>) {
        // The children stack from the content top only in a plain block
        // without text of its own (a line box would come first).
        if (!isPlainBlock(box) || !box._text.isNullOrEmpty()) return
        val band = bandsPx(box) ?: return
        // A relative box moved by `top` paints away from its flow place.
        if (keyword(box, "Position") == "RELATIVE" && declares(box, "Top") && px(box, "Top") != 0.0) return
        var stack = topPx + band.top
        for (child in box.children.orEmpty()) {
            var childTop = stack
            if (isOutOfFlow(child)) {
                // `fixed` follows the viewport, not the strip.
                if (keyword(child, "Position") != "ABSOLUTE") continue
                val top = px(child, "Top")
                if (top != null && isPositioned(box)) {
                    // CSS 2.1 §10.6.4: `top` counts from the padding edge.
                    childTop = topPx + band.borderTop + top
                } else if (declares(child, "Top") || declares(child, "Bottom")) {
                    // Placed by a box further up, or from the bottom edge.
                    continue
                }
                // Else its static place: where the flow stands now.
            }
            if (isMulticol(child)) {
                record(child, childTop, columnHeightPx, found)
            } else if (marginsAreZero(child)) {
                // A vertical margin moves everything inside: nothing in there is proven.
                walk(child, childTop, columnHeightPx, found)
            }
            if (!isOutOfFlow(child)) {
                // Without this height nothing below has a proven place.
                stack += flowHeightPx(child) ?: return
            }
        }
    }

    /** Adds [inner] when an outer edge falls inside its content box. */
    private fun record(inner: IRComponent, topPx: Double, columnHeightPx: Double, found: MutableMap<String, MulticolNestedRows.Cuts>) {
        if (!isPlainBlock(inner) || !marginsAreZero(inner) || keyword(inner, "BoxSizing") == "BORDER_BOX") return
        val band = bandsPx(inner) ?: return
        val height = px(inner, "Height") ?: return
        val intoColumn = (topPx + band.top).rem(columnHeightPx)
        val firstRow = columnHeightPx - intoColumn
        // It fits in what is left of its outer column: not cut, no rows.
        if (firstRow >= height) return
        found[inner.id] = MulticolNestedRows.Cuts(firstRow, columnHeightPx)
    }

    /** USED border widths (a side without a style is 0, CSS 2.1 §8.5.3) plus px paddings; null when not told. */
    private fun bandsPx(box: IRComponent): Bands? {
        // The logical spellings are not resolved here: such a box is refused
        // (stricter than the Swift twin for borders, which it resolves).
        if (declaresLogical(box, "Padding") || declaresLogical(box, "Border")) return null
        val top = pxOrZero(box, "PaddingTop") ?: return null
        val bottom = pxOrZero(box, "PaddingBottom") ?: return null
        val borderTop = borderPx(box, "Top") ?: return null
        val borderBottom = borderPx(box, "Bottom") ?: return null
        return Bands(borderTop + top, borderBottom + bottom, borderTop)
    }

    /** The used width of one border side: 0 without a visible style; null for a width that is not px. */
    private fun borderPx(box: IRComponent, side: String): Double? {
        val style = keyword(box, "Border${side}Style")
        if (style == null || style == "NONE" || style == "HIDDEN") return 0.0
        // CSS 2.1 §8.5.1: the initial width `medium` is 3px.
        return if (declares(box, "Border${side}Width")) px(box, "Border${side}Width") else 3.0
    }

    /** No vertical margin (absent or 0px); a logical margin is refused. */
    fun marginsAreZero(box: IRComponent): Boolean {
        if (declaresLogical(box, "Margin")) return false
        return pxOrZero(box, "MarginTop") == 0.0 && pxOrZero(box, "MarginBottom") == 0.0
    }

    /** Any flow-relative spelling of [family]: MarginBlockStart, PaddingInlineEnd, BorderBlockEndWidth. */
    private fun declaresLogical(box: IRComponent, family: String): Boolean =
        box.properties.any { it.type.startsWith(family + "Block") || it.type.startsWith(family + "Inline") }

    /** css-multicol-1 §2: a count or a width that is not `auto`. */
    fun isMulticol(box: IRComponent): Boolean = box.properties.any { property ->
        val named = property.type == "ColumnCount" || property.type == "ColumnWidth"
        named && (property.data as? JsonPrimitive)?.contentOrNull?.uppercase() != "AUTO"
    }

    private fun isOutOfFlow(box: IRComponent): Boolean = keyword(box, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun isPositioned(box: IRComponent): Boolean = keyword(box, "Position") !in setOf(null, "STATIC")

    /** The upper-case keyword of the last declaration, or null. */
    fun keyword(box: IRComponent, type: String): String? =
        (box.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)
            ?.takeIf { it.isString }?.content?.uppercase()?.replace('-', '_')

    fun declares(box: IRComponent, type: String): Boolean = box.properties.any { it.type == type }

    /** The px of the last declaration, or null (absent, or another unit). */
    fun px(box: IRComponent, type: String): Double? =
        ((box.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull

    /** 0 when absent (the CSS initial value), null when not a px value. */
    private fun pxOrZero(box: IRComponent, type: String): Double? = if (declares(box, type)) px(box, type) else 0.0
}
