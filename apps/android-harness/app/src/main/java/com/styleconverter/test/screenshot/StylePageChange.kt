package com.styleconverter.test.screenshot

import com.styleconverter.runtime.page.StylePageDocument
import com.styleconverter.runtime.page.StylePageAssets
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Wave 60: a page that changes while it is shown. Every size, face or place that a runtime keeps
 * must be given up when the document, the width or the colour scheme is another one. With
 *
 *   --es pageChanges document,width,scheme
 *
 * the page view first shows the same page with other words, widths, colours, one child more here and
 * one less there, at another width and in the other scheme, and then the real one. Its picture must be
 * that of a page that was never anything else.
 */
data class StylePageChange(val document: Boolean = false, val width: Boolean = false, val scheme: Boolean = false) {

    companion object {
        /** Null when nothing is to change. */
        fun of(names: String?): StylePageChange? {
            val asked = names.orEmpty().split(',').map { it.trim() }
            return StylePageChange("document" in asked, "width" in asked, "scheme" in asked)
                .takeIf { it.document || it.width || it.scheme }
        }

        /** The page shown before [json]. */
        fun before(json: String, assets: StylePageAssets): StylePageDocument = StylePageDocument.parse(other(json), assets)

        /** [json] with other words, widths, colours and children; the ids stay, so that a kept answer would be found. */
        internal fun other(json: String): String {
            val document = Json.parseToJsonElement(json) as JsonObject
            val components = document["components"] as? JsonArray ?: return json
            // One child less: the last text of the page is gone, together with the runs that name it.
            val gone = components.filterIsInstance<JsonObject>().lastOrNull { it["slot"] != null && it["text"] != null }?.get("name")
            val changed = components.filterIsInstance<JsonObject>().filter { it["name"] != gone || gone == null }.map { component(it, gone) }
            return JsonObject(document + ("components" to JsonArray(changed))).toString()
        }

        private fun component(c: JsonObject, gone: JsonElement?): JsonObject = JsonObject(c.mapValues { (key, value) ->
            when (key) {
                // One word more, and the others the other way round.
                "text" -> words(value)
                "meta" -> JsonObject((value as JsonObject).mapValues { (name, v) ->
                    if (name == "runs") JsonArray((v as JsonArray).filter { gone == null || (it as? JsonObject)?.get("child") != gone }.map(::run)) else v })
                "properties" -> JsonArray((value as JsonArray).map(::property))
                else -> value
            }
        })

        private fun words(value: JsonElement) =
            JsonPrimitive((value as? JsonPrimitive)?.contentOrNull.orEmpty().split(' ').reversed().joinToString(" ") + " another")

        private fun run(r: JsonElement): JsonElement =
            (r as? JsonObject)?.get("text")?.let { JsonObject(r + ("text" to words(it))) } ?: r

        private fun property(p: JsonElement): JsonElement {
            val type = ((p as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull ?: return p
            val data = p["data"] ?: return p
            return when {
                type in setOf("Width", "FontSize", "PaddingLeft", "Height", "MinHeight") -> JsonObject(p + ("data" to scaled(data)))
                type == "BackgroundColor" || type == "Color" -> JsonObject(p + ("data" to RED))
                else -> p
            }
        }

        private fun scaled(data: JsonElement): JsonElement {
            val px = ((data as? JsonObject)?.get("px") as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull() ?: return data
            return JsonObject(data + ("px" to JsonPrimitive(px * 0.7)))
        }

        private val RED = Json.parseToJsonElement("""{"srgb":{"r":0.8,"g":0.0,"b":0.0},"original":"#c00"}""")
    }
}
