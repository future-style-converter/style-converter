package com.styleconverter.runtime.core.renderer

// ── Wave 60 — em and rem lengths get their pixels once ───────────────────
// (margin-in-em-or-rem-stops-collapse, radius-in-rem-lost, image-size-in-rem-ignored)
//
// The converter sends `1.5rem` and `2em` without pixels, because only a runtime knows
// the font size they count from: `{ "original": { "v": 1.5, "u": "REM" } }`. Each
// reader had to know that; the margin planner, the corner reader, the picture sizes,
// the grid tracks and `flex-basis` did not, and gave up or dropped the value. Here
// every such length gets its pixels ONCE, on the composed tree, before anything else
// reads it (css-values-4 §6.1.1). It becomes the shape the converter writes for `24px`.
//
// `em` counts from the element's own computed font size. Where the size cannot be
// known here, `em` keeps its wire shape and its old readers: a tag whose size comes
// from the browser's sheet (that sheet is switched on by the page, not by the
// document), a size in var() or calc(), a size that a selector or a media query may
// change. `rem` counts from the root's 16px, as everywhere in the runtime.
//
// Twin: Renderer/ComputedLengths.swift on SwiftUI, same types, same refusals.

import com.styleconverter.runtime.typography.UAElementFontRule
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.spacing.UaBlockMarginFontBasis
import com.styleconverter.runtime.typography.MonospaceUAFontSize
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal object ComputedLengths {

    /** The initial font size, and the root's (the page never re-declares it). */
    private const val ROOT_PX = 16f

    /** Box lengths whose `em` is one of the element's own font size. */
    private val TYPES = setOf(
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "MarginBlockStart", "MarginBlockEnd", "MarginInlineStart", "MarginInlineEnd",
        "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft",
        "PaddingBlockStart", "PaddingBlockEnd", "PaddingInlineStart", "PaddingInlineEnd",
        "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight",
        "InlineSize", "BlockSize", "MinInlineSize", "MinBlockSize", "MaxInlineSize", "MaxBlockSize",
        "BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius",
        "BorderStartStartRadius", "BorderStartEndRadius", "BorderEndStartRadius", "BorderEndEndRadius",
        "RowGap", "ColumnGap", "FlexBasis", "GridTemplateColumns", "GridTemplateRows", "GridAutoColumns", "GridAutoRows",
    )

    private val HEADINGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")

    /** Other tags whose font size the browser's sheet sets when the author does not. */
    private val SHEET_SIZED = setOf(
        "small", "big", "sub", "sup",
        "pre", "code", "kbd", "samp", "tt", "button", "input", "select", "textarea",
    )

    /** [root] and everything below it with pixels on those lengths. */
    fun resolved(root: IRComponent): IRComponent = walk(root, ROOT_PX, null)

    private fun walk(box: IRComponent, inherited: Float?, container: Float?): IRComponent {
        val own = fontPx(box, inherited)
        val changed = box.properties.map { withPixels(stepped(it, inherited), own, container) }
        val kids = box.children?.map { walk(it, own, containerPx(box) ?: container) }
        // Most boxes have no such length: hand the same object on.
        val sameKids = kids == null || kids.indices.all { kids[it] === box.children!![it] }
        val sameProps = changed.indices.all { changed[it] === box.properties[it] }
        return if (sameKids && sameProps) box
            else box.copy(properties = if (sameProps) box.properties else changed, children = if (sameKids) box.children else kids)
    }

    /** The width that `cqw` and `cqi` count from below [box] (css-contain-3, container relative lengths), when it is written in px; else null. */
    private fun containerPx(box: IRComponent): Float? {
        fun word(type: String) = (box.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()?.replace('-', '_')
        if (word("ContainerType") !in setOf("INLINE_SIZE", "SIZE")) return null
        fun px(type: String) = (box.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.let { number(it, "px") }?.toFloat()
        val width = px("Width") ?: px("InlineSize") ?: return null
        if (word("BoxSizing") != "BORDER_BOX") return width
        return (width - FRAME.sumOf { (px(it) ?: 0f).toDouble() }.toFloat()).coerceAtLeast(0f)
    }

    private val FRAME = listOf("PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth")

    /** The computed font size of [box], or null when it is not known here. */
    fun fontPx(box: IRComponent, inherited: Float?): Float? {
        if ((box.selectors.flatMap { it.properties } + box.media.flatMap { it.properties }).any { it.type == "FontSize" }) return null
        val declared = box.properties.lastOrNull { it.type == "FontSize" }
        if (declared != null && InheritKeyword.takes(declared)) return inherited
        if (declared == null) {
            // `font-family: monospace` alone steps the size too (MonospaceUAFontSize).
            // A heading's size is known when the sheet gives it (UAElementFontRule): `margin: .5em 0` pairs then.
            val tag = box._tag?.lowercase()
            if (tag in HEADINGS && MonospaceUAFontSize.resolveSp(box.properties) == null)
                return inherited?.let { it * (UAElementFontRule.sizeMultiplier(tag) ?: 1.0).toFloat() }
            if (tag in SHEET_SIZED || MonospaceUAFontSize.resolveSp(box.properties) != null) return null
            return inherited
        }
        // A share of the parent's size needs that size; an absolute one does not.
        return UaBlockMarginFontBasis.ownFontSizePx(listOf(declared), inherited ?: Float.NaN)?.takeIf { it.isFinite() }
    }

    /** [prop] with pixels wherever its value holds an em or rem without them. */
    private fun withPixels(prop: IRProperty, emPx: Float?, container: Float?): IRProperty {
        // `font-size: 1.2rem` nests one level deeper and wants its pixels on top, like
        // `24px`; the unit stays readable (it counts as an absolute size).
        if (prop.type == "FontSize") return withRemSize(prop)
        if (prop.type !in TYPES) return prop
        val data = prop.data ?: return prop
        val out = filled(data, emPx, container)
        if (out === data) return prop
        // A basis carries its pixels under another name on the wire (ItemPlacementExtractor.flexBasisPx).
        if (prop.type == "FlexBasis") ((out as? JsonObject)?.get("px"))?.let {
            return IRProperty(prop.type, JsonObject(mapOf("normalizedPixels" to it)))
        }
        return IRProperty(prop.type, out)
    }

    /** `font-size: larger` with the pixels of the size around the element (css-fonts-4 §2.5): the tag's own size is no base. */
    private fun stepped(prop: IRProperty, inherited: Float?): IRProperty {
        if (prop.type != "FontSize" || inherited == null) return prop
        val size = prop.data as? JsonObject ?: return prop
        val written = size["original"] as? JsonObject ?: return prop
        if (size.containsKey("px") || text(written, "type") != "relative") return prop
        val px = when (text(written, "keyword")?.lowercase()) { "larger" -> inherited * 1.2; "smaller" -> inherited / 1.2; else -> return prop }
        return IRProperty(prop.type, JsonObject(size + ("px" to JsonPrimitive(px))))
    }

    private fun withRemSize(prop: IRProperty): IRProperty {
        val size = prop.data as? JsonObject ?: return prop
        val outer = size["original"] as? JsonObject ?: return prop
        val written = outer["original"] as? JsonObject ?: return prop
        if (size.containsKey("px") || text(outer, "type") != "length" || text(written, "u")?.uppercase() != "REM") return prop
        val v = number(written, "v") ?: return prop
        return IRProperty(prop.type, JsonObject(size + ("px" to JsonPrimitive(v * ROOT_PX))))
    }

    /** Grid tracks are lists of objects, corners may be pairs: walk the value. */
    private fun filled(value: JsonElement, emPx: Float?, container: Float?): JsonElement = when (value) {
        is JsonArray -> {
            val items = value.map { filled(it, emPx, container) }
            if (items.indices.all { items[it] === value[it] }) value else JsonArray(items)
        }
        is JsonObject -> {
            val written = value["original"] as? JsonObject
            val v = written?.let { number(it, "v") }
            val base = when (written?.let { text(it, "u") }?.uppercase()) {
                "REM" -> ROOT_PX
                "EM" -> emPx
                "CQW", "CQI" -> container?.div(100f)
                else -> null
            }
            when {
                // The written unit goes: several readers take a length with one for "not known".
                !value.containsKey("px") && v != null && base != null -> JsonObject(value - "original" + ("px" to JsonPrimitive(v * base)))
                !value.containsKey("px") && v != null -> value
                else -> {
                    val fields = value.mapValues { filled(it.value, emPx, container) }
                    if (fields.all { it.value === value[it.key] }) value else JsonObject(fields)
                }
            }
        }
        else -> value
    }

    private fun text(o: JsonObject, key: String) = (o[key] as? JsonPrimitive)?.contentOrNull
    private fun number(o: JsonObject, key: String) = (o[key] as? JsonPrimitive)?.doubleOrNull
}
