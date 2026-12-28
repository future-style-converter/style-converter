package com.styleconverter.runtime.color

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The `background-clip` list matched to the image layers (css-backgrounds-3 §2.1): a longer list is cut, a shorter one
 * starts again. `text` is no box: such a layer is seen in the letters only (css-backgrounds-4).
 * Twin of BackgroundClipConfig.matched and BackgroundClipBox.textImage on SwiftUI.
 */
internal object LayerClips {

    const val TEXT = "text"

    /** One keyword per layer; an element without an image has the one layer `none`. Empty when nothing is declared. */
    fun matched(keywords: List<String>, images: Int): List<String> =
        if (keywords.isEmpty()) keywords else List(maxOf(images, 1)) { keywords[it % keywords.size] }

    /** The topmost image drawn in the letters, as the document has it. */
    fun letterImage(properties: List<IRProperty>): JsonObject? {
        fun list(type: String): List<JsonElement> = properties.firstOrNull { it.type == type }?.data as? JsonArray ?: emptyList()
        val images = list("BackgroundImage")
        val clips = matched(list("BackgroundClip").mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.lowercase() }, images.size)
        return clips.indexOf(TEXT).takeIf { it >= 0 }?.let { images.getOrNull(it) } as? JsonObject
    }
}
