package com.styleconverter.runtime.lists

// Wave 60, round 8 — `list-style-image` (css-lists-3 §3.3): the marker is the picture, in its natural size. It stands
// on the baseline of the first line as an inline picture does, so a picture higher than the ascent makes the line
// taller and the text goes down with it. Chrome leaves 7 px between an outside picture and the item.
// Twin: ListMarkerPicture.swift on SwiftUI.

import androidx.compose.ui.graphics.ImageBitmap
import com.styleconverter.runtime.core.images.SyncImageDecode
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object ListMarkerPicture {

    /** Chromium's `kCMarkerPaddingPx`. */
    const val GAP = 7

    /** The declared url: of the item, else of its list (`list-style-image` inherits). `none` is no url. */
    fun url(item: IRComponent, list: List<Pair<String, JsonElement?>>): String? {
        val said = item.properties.lastOrNull { it.type == "ListStyleImage" }?.data ?: list.lastOrNull { it.first == "ListStyleImage" }?.second
        return ((said as? JsonObject)?.get("url") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    }

    /** The picture, or null when it cannot be read: the marker of `list-style-type` stands then (§3.3). */
    fun load(url: String): ImageBitmap? = if (url.startsWith("data:")) SyncImageDecode.decodeDataUri(url)
        else com.styleconverter.runtime.images.DocumentImageRegistry.resolve(url)?.bitmap

    /** How far a picture of [height] px pushes the first baseline down, which stands [baseline] px under the line's top. */
    fun drop(height: Float, baseline: Float): Float = (height - baseline).coerceAtLeast(0f)

    /** [item] with its text [drop] px further down. A declared height keeps its end: the text hangs out of it. */
    fun lowered(item: IRComponent, drop: Float): IRComponent {
        if (drop <= 0f) return item
        fun px(type: String) = item.properties.lastOrNull { it.type == type }?.let { ValueExtractors.extractDp(it.data)?.value }
        val top = (px("PaddingTop") ?: 0f) + drop
        val kept = item.properties.filterNot { it.type == "PaddingTop" || (it.type == "Height" && px("Height") != null) }
        val height = px("Height")?.let { listOf(length("Height", (it - drop).coerceAtLeast(0f))) }.orEmpty()
        return item.copy(properties = kept + length("PaddingTop", top) + height)
    }

    private fun length(type: String, px: Float) =
        IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(px))))
}
