package com.styleconverter.runtime.effects.mask

// Wave 60, round 8 — gradient masks as layers (css-masking-1 §4): mask-size, mask-position, mask-repeat, mask-origin and
// mask-clip mean for a mask image what their background twins mean for a background image, so the layers are read and
// painted by the background code; only the wire shapes differ. The painted layers are the ground, the box goes over
// them with source-in: what no layer covers is gone. `mask-composite` joins a layer to the ones below it (§4.6).
// A luminance mask and a mask image from a file keep the older painter (MaskApplier).
// Twin: MaskLayers.swift on SwiftUI.

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.color.BackgroundImageConfig
import com.styleconverter.runtime.color.ColorApplier
import com.styleconverter.runtime.color.ColorConfig
import com.styleconverter.runtime.color.ColorExtractor
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal object MaskLayers {

    /** The mask of a box as background layers, or null when the older painter draws it (or there is none). */
    fun of(properties: List<Pair<String, JsonElement?>>): ColorConfig? {
        if (properties.none { it.first == "MaskImage" }) return null
        val said = properties.toMap()
        if (word(said["MaskMode"]) == "luminance") return null
        val read = properties.filterNot { it.first.startsWith("Background") || it.first == "Opacity" }.mapNotNull { (type, data) ->
            when (type) {
                "MaskImage" -> "BackgroundImage" to data
                "MaskSize" -> "BackgroundSize" to each(data, ::size)
                "MaskPosition" -> "BackgroundPosition" to each(data, ::place)
                // css-masking-1 has `mask-position` only, and Chrome reads no more.
                "MaskPositionX", "MaskPositionY" -> null
                "MaskRepeat" -> "BackgroundRepeat" to each(data, ::keyword)
                "MaskClip" -> "BackgroundClip" to JsonArray(listOf(JsonPrimitive(word(data) ?: "border-box")))
                "MaskOrigin", "MaskMode", "MaskComposite", "MaskType" -> null
                else -> type to data
            }
        } + ("BackgroundOrigin" to each(said["MaskOrigin"] ?: JsonPrimitive("border-box"), ::keyword)) +
            ("BackgroundBlendMode" to JsonArray(emptyList()))
        val config = ColorExtractor.extractColorConfig(read)
        val images = config.backgroundImages
        if (images.isEmpty() || images.any { it !is BackgroundImageConfig.LinearGradient &&
                it !is BackgroundImageConfig.RadialGradient && it !is BackgroundImageConfig.ConicGradient }) return null
        return config.copy(backgroundColor = null, opacity = null, suppressBackgroundImage = false,
            // The lowest layer has nothing below it to join.
            backgroundBlendModes = images.indices.map { i -> if (i == images.lastIndex) BlendMode.SrcOver else operator(said["MaskComposite"], i) })
    }

    private fun operator(data: JsonElement?, index: Int): BlendMode {
        val list = (data as? JsonArray)?.takeIf { it.isNotEmpty() } ?: listOf(data)
        return when (word(list[index % list.size])) {
            "subtract" -> BlendMode.SrcOut
            "intersect" -> BlendMode.SrcIn
            "exclude" -> BlendMode.Xor
            else -> BlendMode.SrcOver
        }
    }

    /** [content] cut by the layers of [mask]; [modifier] ends at the border box. */
    fun applied(modifier: Modifier, mask: ColorConfig): Modifier =
        ColorApplier.applyColors(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            mask, BorderRadiusConfig.NONE, cutImages = true)
            .drawWithContent {
                drawIntoCanvas { canvas ->
                    // Large enough for content that hangs out of the box: there is no mask there, so it goes.
                    canvas.saveLayer(Rect(-size.width, -size.height, 2 * size.width, 2 * size.height), Paint().apply { blendMode = BlendMode.SrcIn })
                    drawContent()
                    canvas.restore()
                }
            }

    private fun each(data: JsonElement?, one: (JsonElement) -> JsonElement): JsonElement? = when (data) {
        null -> null
        is JsonArray -> JsonArray(data.map(one))
        else -> JsonArray(listOf(one(data)))
    }

    /** `NO_REPEAT`, `{"type": "….NoRepeat"}` or `no-repeat`, as `no-repeat`. */
    private fun word(data: JsonElement?): String? {
        val raw = when (data) {
            is JsonPrimitive -> data.contentOrNull
            is JsonObject -> (data["type"] as? JsonPrimitive)?.contentOrNull?.substringAfterLast('.')
                ?.replace(Regex("(?<=[a-z])(?=[A-Z])"), "-")
            else -> null
        }
        return raw?.lowercase()?.replace('_', '-')
    }

    private fun keyword(data: JsonElement): JsonElement =
        if ((data as? JsonObject)?.containsKey("x") == true) data else JsonObject(mapOf("type" to JsonPrimitive(word(data) ?: "repeat")))

    private fun place(data: JsonElement): JsonElement {
        val o = data as? JsonObject ?: return data
        return if ("x" in o && "type" !in o) JsonObject(o.mapValues { percent(it.value) } + ("type" to JsonPrimitive("two-value"))) else o
    }

    /** `{"type":"length","original":{"v":100,"u":"PERCENT"}}`, as the background writes a percentage. */
    private fun percent(axis: JsonElement): JsonElement {
        val said = (axis as? JsonObject)?.get("original") as? JsonObject ?: return axis
        val share = said["v"]?.takeIf { word(said["u"]) == "percent" } ?: return axis
        return JsonObject(mapOf("type" to JsonPrimitive("percentage"), "percentage" to share))
    }

    private fun size(data: JsonElement): JsonElement {
        val o = data as? JsonObject ?: return data
        fun side(name: String): JsonElement? = (o[name] as? JsonObject)?.let {
            when (it["type"]?.jsonPrimitive?.contentOrNull) { "percentage" -> it["percentage"] ?: it["value"]; "auto" -> null; else -> it } }
        return if ("width" in o || "height" in o) JsonObject(listOfNotNull(side("width")?.let { "w" to it }, side("height")?.let { "h" to it }).toMap()) else o
    }
}
