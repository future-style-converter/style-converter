package com.styleconverter.runtime.images

// Wave 60, round 8 — `object-view-box` (css-images-5): a rectangle of the picture stands for the whole picture;
// its size is the natural size and `object-fit` works on it. `inset()`, `rect()` and `xywh()` name the same rectangle.
// And `image-rendering: pixelated | crisp-edges` (css-images-3): an enlarged picture keeps its hard pixels.
// Twin: ObjectViewBox.swift on SwiftUI.

import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntRect
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlin.math.roundToInt

internal object ObjectViewBox {

    /** The rectangle in pixels of a picture of [width] by [height], or null without a declaration and for an empty one. */
    fun of(properties: List<Pair<String, JsonElement?>>, width: Int, height: Int): IntRect? {
        val said = properties.lastOrNull { it.first == "ObjectViewBox" }?.second as? JsonObject ?: return null
        fun at(name: String, room: Int): Float = px(said[name], room) ?: 0f
        val (l, t, r, b) = when ((said["type"] as? JsonPrimitive)?.contentOrNull) {
            "inset" -> listOf(at("left", width), at("top", height), width - at("right", width), height - at("bottom", height))
            "rect" -> listOf(at("left", width), at("top", height), px(said["right"], width) ?: width.toFloat(), px(said["bottom"], height) ?: height.toFloat())
            "xywh" -> listOf(at("x", width), at("y", height), at("x", width) + at("width", width), at("y", height) + at("height", height))
            else -> return null
        }
        val box = IntRect(l.roundToInt().coerceIn(0, width), t.roundToInt().coerceIn(0, height),
            r.roundToInt().coerceIn(0, width), b.roundToInt().coerceIn(0, height))
        // An empty rectangle is no rectangle (§4.2).
        return box.takeIf { it.width > 0 && it.height > 0 }
    }

    /** A length, or a share of [room], in the three spellings of the wire. */
    private fun px(data: JsonElement?, room: Int): Float? {
        ValueExtractors.extractDp(data)?.let { return it.value }
        val o = data as? JsonObject ?: return null
        val share = (o["percentage"] ?: o["value"].takeIf { (o["type"] as? JsonPrimitive)?.contentOrNull == "percentage" }
            ?: (o["original"] as? JsonObject)?.takeIf { (it["u"] as? JsonPrimitive)?.contentOrNull == "PERCENT" }?.get("v")) as? JsonPrimitive
        return share?.floatOrNull?.let { it / 100f * room }
    }

    /** [picture] cut to the rectangle: it has the natural size and the ratio of the rectangle. */
    fun cut(picture: DocumentImageRegistry.DecodedImage, box: IntRect): DocumentImageRegistry.DecodedImage {
        val part = android.graphics.Bitmap.createBitmap(picture.bitmap.asAndroidBitmap(), box.left, box.top, box.width, box.height)
        return DocumentImageRegistry.DecodedImage(part.asImageBitmap(), box.width, box.height)
    }

    fun quality(properties: List<Pair<String, JsonElement?>>): FilterQuality =
        when (ValueExtractors.extractKeyword(properties.lastOrNull { it.first == "ImageRendering" }?.second)?.uppercase()?.replace('-', '_')) {
            "PIXELATED", "CRISP_EDGES" -> FilterQuality.None
            else -> FilterQuality.Low // the default of Compose
        }
}
