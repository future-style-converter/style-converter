package com.styleconverter.runtime.content

// Wave 60, round 3. The pictures a generated box has behind it: a shade over a photo
// (`linear-gradient(to right, rgba(0,0,0,.6), transparent)`) and an icon
// (`url(…) center / contain no-repeat`). One layer; the wire forms are those the converter
// writes for `background-image` and its kin (css-backgrounds-3 §2.10, css-images-3 §3.1).
// null for everything else: the caller tries a plain colour, then logs.
// Twin: StyleEngine/content/PseudoBackground.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object PseudoBackground {

    private val DIRECTIONS = mapOf("to top" to 0.0, "to right" to 90.0, "to bottom" to 180.0, "to left" to 270.0)

    fun typed(raw: String, color: (String) -> JsonElement?): List<IRProperty>? {
        val value = raw.trim()
        if (value.startsWith("linear-gradient(", ignoreCase = true) && value.endsWith(")"))
            return gradient(value.substringAfter('(').dropLast(1), color)?.let { listOf(image(it)) }
        if (value.startsWith("url(", ignoreCase = true)) return picture(value)
        return null
    }

    private fun image(layer: JsonObject) = IRProperty("BackgroundImage", JsonArray(listOf(layer)))

    private fun picture(value: String): List<IRProperty>? {
        val end = value.indexOf(')').takeIf { it > 0 } ?: return null
        val url = value.substring(4, end).trim().trim('"', '\'')
        val words = value.substring(end + 1).lowercase().replace("/", " / ").split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.any { it !in setOf("no-repeat", "center", "/", "contain", "cover") }) return null
        return listOfNotNull(image(JsonObject(mapOf("url" to JsonPrimitive(url)))),
            if ("no-repeat" in words) IRProperty("BackgroundRepeat", JsonArray(listOf(JsonPrimitive("no-repeat")))) else null,
            if ("center" in words) IRProperty("BackgroundPosition", JsonArray(listOf(JsonObject(mapOf("type" to JsonPrimitive("center")))))) else null,
            words.firstOrNull { it == "contain" || it == "cover" }?.let { IRProperty("BackgroundSize", JsonArray(listOf(JsonPrimitive(it)))) })
    }

    private fun gradient(inside: String, color: (String) -> JsonElement?): JsonObject? {
        val parts = Regex("[^,(]*(\\([^)]*\\))?[^,(]*").findAll(inside).map { it.value.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val first = parts.firstOrNull()?.lowercase() ?: return null
        val angle = DIRECTIONS[first] ?: first.takeIf { it.endsWith("deg") }?.dropLast(3)?.toDoubleOrNull()
        if (angle != null) parts.removeAt(0)
        val stops = parts.map { part ->
            val words = PseudoDeclarations.parts(part)
            val at = words.getOrNull(1)?.takeIf { it.endsWith("%") }?.dropLast(1)?.toDoubleOrNull()
            if (words.isEmpty() || words.size > 2 || words.size == 2 && at == null) return null
            JsonObject(mapOf("color" to (color(words[0]) ?: return null), "position" to (at?.let(::JsonPrimitive) ?: JsonNull)))
        }
        if (stops.size < 2) return null
        return JsonObject(mapOf("type" to JsonPrimitive("linear-gradient"),
            "angle" to JsonObject(mapOf("deg" to JsonPrimitive(angle ?: 180.0))), "stops" to JsonArray(stops)))
    }
}
