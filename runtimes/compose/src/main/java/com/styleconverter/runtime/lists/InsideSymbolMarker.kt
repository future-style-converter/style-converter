package com.styleconverter.runtime.lists

// Wave 60, round 8 — `list-style-position: inside` with a disc, circle or square before a text (css-lists-3 §3.5): the
// marker is the first inline box of the item, so the first line starts behind it and the background of the item lies
// under both. The text gets the advance of the symbol as `text-indent`; the renderer paints the symbol on the first
// line, at the start of the content box. A counter marker is joined to the text (InsideMarkerText).
// Twin: InsideSymbolMarker.swift on SwiftUI.

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object InsideSymbolMarker {

    /** [item]: the item with its first line moved behind the marker; [at]: the start of its content box. */
    class Plan(val item: IRComponent, val at: DpOffset)

    /** The room a symbol takes at the start of the line, in css px, or null when [marker] is no symbol. */
    fun advance(config: ListStyleConfig?, marker: String, fontSize: Float): Float? {
        if (config == null || ListMarkerSymbol.shapeFor(config.listStyleType, marker) == null) return null
        return ListMarkerSymbolMetrics.of(fontSize).boxWidth(hangsOutside = false) + ListMarkerRow.gapDp.value
    }

    /** [item] with its first line behind a marker of [advance] css px; null when the item is no plain text or an inset is not in px. */
    fun plan(config: ListStyleConfig?, item: IRComponent, advance: Float): Plan? {
        if (config?.listStylePosition != ListStylePosition.INSIDE || item._text.isNullOrBlank()) return null
        if (!item.children.isNullOrEmpty() || !item.runs.isNullOrEmpty() || !item.pseudos.isNullOrEmpty()) return null
        val at = start(item) ?: return null
        val own = item.properties
        val declared = own.lastOrNull { it.type == "TextIndent" }
        val indent = advance + if (declared == null) 0f else ValueExtractors.extractDp(declared.data)?.value ?: return null
        val moved = own.filterNot { it.type == "TextIndent" } + IRProperty("TextIndent",
            JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(indent))))
        return Plan(item.copy(properties = moved, markerText = null), at)
    }

    /** The start of the content box of [item], from its margin box; null when an inset is not in px or is a logical one. */
    fun start(item: IRComponent): DpOffset? {
        val own = item.properties
        fun px(type: String): Float? = own.lastOrNull { it.type == type }?.let { ValueExtractors.extractDp(it.data)?.value ?: return null } ?: 0f
        if (own.any { it.type in LOGICAL || it.type == "Direction" }) return null
        val sides = BorderSideExtractor.extractBorderConfig(own.map { it.type to it.data })
        val left = (px("MarginLeft") ?: return null) + (px("PaddingLeft") ?: return null) + if (sides.start.hasBorder) sides.start.width?.value ?: 0f else 0f
        val top = (px("MarginTop") ?: return null) + (px("PaddingTop") ?: return null) + if (sides.top.hasBorder) sides.top.width?.value ?: 0f else 0f
        return DpOffset(left.dp, top.dp)
    }

    private val LOGICAL = setOf("MarginInlineStart", "MarginBlockStart", "PaddingInlineStart", "PaddingBlockStart")
}
