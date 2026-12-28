package com.styleconverter.runtime.layout

// Wave 60 (floats, step S4). The empty generated box behind the floats of a container
// (`::after { content: ""; clear: both }`): a host of FloatFlowLayout holds its floats
// without it (CSS 2.1 §10.6.7). Twin: FloatClearfix in FloatFlowHost.swift on SwiftUI.

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object FloatClearfix {

    /** [pseudos] without that box; null when nothing is left. */
    fun dropped(pseudos: JsonObject?): JsonObject? =
        pseudos?.filterValues { !isClearfix(it) }?.takeIf { it.isNotEmpty() }?.let(::JsonObject)

    /** Does one of [pseudos] clear, so that the box ends below its floats? */
    fun clears(pseudos: JsonObject?): Boolean = pseudos.orEmpty().any { (side, entry) -> side == "after" && isClearfix(entry) &&
        ((entry as? JsonObject)?.let { it["properties"] as? JsonObject ?: it }?.containsKey("clear") == true) }

    /** All that `::before { content: ""; display: table }` declares; it only keeps margins inside. */
    private val EMPTY_TABLE = setOf("content", "display", "clear")

    private fun isClearfix(entry: JsonElement): Boolean {
        val raw = entry as? JsonObject ?: return false
        val rules = raw["properties"] as? JsonObject ?: raw
        fun word(key: String) = (rules[key] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase().orEmpty()
        val content = word("content").trim('"', '\'', ' ')
        // `content: "."` with no height, the form older pages use.
        val hidden = word("visibility") == "hidden" && word("height") in setOf("0", "0px")
        if (content.isEmpty() && word("display") == "table" && rules.keys.all { it in EMPTY_TABLE }) return true
        return word("clear") in setOf("both", "left", "right") && word("display") in setOf("block", "table") && (content.isEmpty() || hidden)
    }
}
