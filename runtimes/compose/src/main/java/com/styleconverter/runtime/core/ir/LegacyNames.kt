package com.styleconverter.runtime.core.ir

// Wave 60, round 8 — declarations that CSS defines as another name of a newer one are read under the newer name, so
// every rule of the runtime for the newer name holds for them: `word-wrap` is `overflow-wrap` (css-text-3 §5.5),
// `page-break-inside` is `break-inside` (css-break-3 §3.4). `line-break: anywhere` opens a break around every letter,
// whatever `word-break` says (css-text-3 §5.3). `font-variation-settings: "wght" 900` is the weight itself (css-fonts-4:
// it beats `font-weight`); the bundled faces have no axes, so the nearest face is taken. Twin: LegacyNames.swift on SwiftUI.

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

internal object LegacyNames {

    fun current(properties: List<IRProperty>): List<IRProperty> {
        val weight = properties.lastOrNull { it.type == "FontVariationSettings" }?.let { axis(it.data, "wght") }
        if (weight != null) return current(properties.filterNot { it.type == "FontVariationSettings" || it.type == "FontWeight" } +
            IRProperty("FontWeight", JsonPrimitive(weight.toInt())))
        if (properties.none { it.type == "WordWrap" || it.type == "PageBreakInside" || it.type == "LineBreak" }) return properties
        val anywhere = word(properties.lastOrNull { it.type == "LineBreak" }?.data) == "ANYWHERE"
        return properties.mapNotNull { p ->
            when {
                anywhere && (p.type == "OverflowWrap" || p.type == "WordWrap" || p.type == "WordBreak") -> null
                p.type == "WordWrap" -> IRProperty("OverflowWrap", p.data)
                p.type == "PageBreakInside" -> IRProperty("BreakInside", JsonPrimitive(word(p.data) ?: "AUTO"))
                else -> p
            }
        } + if (!anywhere) emptyList() else listOf(
            IRProperty("WordBreak", JsonPrimitive("BREAK_ALL")), IRProperty("OverflowWrap", JsonPrimitive("ANYWHERE")))
    }

    private fun axis(data: JsonElement, name: String): Float? = ((data as? JsonObject)?.get("variations") as? JsonArray)
        ?.lastOrNull { ((it as? JsonObject)?.get("axis") as? JsonPrimitive)?.contentOrNull == name }
        ?.let { ((it as JsonObject)["value"] as? JsonPrimitive)?.floatOrNull }

    private fun word(data: JsonElement?): String? =
        ((data as? JsonObject)?.get("type") ?: data).let { (it as? JsonPrimitive)?.contentOrNull }?.uppercase()?.replace('-', '_')
}
