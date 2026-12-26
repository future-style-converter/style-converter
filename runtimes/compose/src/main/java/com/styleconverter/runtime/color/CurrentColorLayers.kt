package com.styleconverter.runtime.color

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * `currentcolor` inside a LIST value (css-color-4 §6.4): the colour of a
 * shadow layer, of `drop-shadow()` and of a gradient stop is the element's
 * own `color`. Their extractors read one value at a time and cannot see the
 * element, so an unresolved keyword became a grey or black shadow.
 *
 * The keyword is replaced before any extractor runs, on the MERGED list (own
 * `color`, else the inherited one — the rule BorderSideExtractor and
 * CurrentColorBackground use). Children must inherit the keyword itself
 * (§6.4: it computes to `currentcolor`), so the inheritance channel is built
 * from the list before this pass. Twin of iOS CurrentColorLayers.swift.
 */
internal object CurrentColorLayers {

    private val TYPES = setOf("BoxShadow", "TextShadow", "Filter", "BackdropFilter", "BackgroundImage")

    /** [properties] with the keyword resolved; the same instance without one. */
    fun resolve(properties: List<IRProperty>): List<IRProperty> {
        if (properties.none { it.type in TYPES && holdsKeyword(it.data) }) return properties
        // No readable colour on the whole chain: the extractors' own fallback
        // ink applies (it depends on the capture mode, unknown here).
        val ink = properties.lastOrNull { it.type == "Color" }?.data
        if ((ink as? JsonObject)?.get("srgb") !is JsonObject) return properties
        return properties.map { if (it.type in TYPES) it.copy(data = substitute(it.data, ink)) else it }
    }

    /** `{"original": "currentColor"}`: the wire form of the keyword. */
    private fun isKeyword(v: JsonElement): Boolean =
        v is JsonObject && v["srgb"] == null &&
            (v["original"] as? JsonPrimitive)?.contentOrNull.equals("currentColor", ignoreCase = true)

    private fun holdsKeyword(v: JsonElement): Boolean = isKeyword(v) || when (v) {
        is JsonObject -> v.values.any(::holdsKeyword)
        is JsonArray -> v.any(::holdsKeyword)
        else -> false
    }

    private fun substitute(v: JsonElement, ink: JsonElement): JsonElement = when {
        isKeyword(v) -> ink
        v is JsonObject -> JsonObject(v.mapValues { substitute(it.value, ink) })
        v is JsonArray -> JsonArray(v.map { substitute(it, ink) })
        else -> v
    }
}
