package com.styleconverter.runtime.spacing

// Wave 60, round 9: the block margins of the browser's own sheet (HTML §15.3) hold for a flex and a grid item too, and no
// margin of an item collapses (css-flexbox-1 §3): a paragraph in a flex column keeps 1em above and 1em below, beside the
// `gap`. The block flow works these margins out itself (UaBlockChildMargins); items get them written into their
// declarations here, once, after em lengths have their pixels. A declared edge stays as it is.
//
// Twin: StyleEngine/spacing/UAItemMargins.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComputedLengths
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object UAItemMargins {

    private val CONTAINERS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val LISTS = setOf("ul", "ol", "dl", "menu", "dir")

    fun applied(root: IRComponent): IRComponent = walk(root, 16f, isItem = false, vertical = false, inList = false)

    private fun walk(box: IRComponent, above: Float?, isItem: Boolean, vertical: Boolean, inList: Boolean): IRComponent {
        val turned = word(box, "WritingMode")?.let { it != "HORIZONTAL_TB" } ?: vertical
        val size = ComputedLengths.fontPx(box, above)
        val list = box._tag?.lowercase() in LISTS
        val missing = if (isItem && !turned && !(list && inList) && word(box, "Position") !in setOf("ABSOLUTE", "FIXED")) missing(box, size) else emptyList()
        // The children of a box with columns too: the columns read the margins from the tree (MulticolLinesDown).
        val holds = word(box, "Display") in CONTAINERS || box.properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" }
        val kids = box.children?.map { walk(it, size, holds, turned, inList || list) }
        val same = kids == null || kids.indices.all { kids[it] === box.children!![it] }
        return if (same && missing.isEmpty()) box else box.copy(properties = missing + box.properties, children = if (same) box.children else kids)
    }

    private fun missing(box: IRComponent, size: Float?): List<IRProperty> {
        // Without a known size of its own letters: the sheet's sizes over 16px.
        val (top, bottom) = uaVerticalBlockMargins(box._tag, size)
        val said = box.properties.mapTo(HashSet()) { it.type }
        fun px(type: String, v: Float) = IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(v.toDouble()))))
        return listOfNotNull(
            px("MarginTop", top).takeIf { top != 0f && !declaresUaChildTop(said) },
            px("MarginBottom", bottom).takeIf { bottom != 0f && !declaresUaChildBottom(said) })
    }

    private fun word(c: IRComponent, type: String) =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}
