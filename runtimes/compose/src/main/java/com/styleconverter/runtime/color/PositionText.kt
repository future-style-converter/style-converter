package com.styleconverter.runtime.color

// ── Wave 61 — a background position with a share beside a length (repair R2) ──
//
// `background-position: calc(50% + 0.25rem) bottom calc(10% + 4px)`. The percentage counts
// from the free space, the box less the tile (css-backgrounds-3 §2.6), which the painter
// knows: until then the axis is its text. From the far edge the text is taken from 100%.
//
// Twin: StyleEngine/background/PositionText.swift on SwiftUI.

import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PositionText {

    private val FAR = setOf("right", "bottom")
    private val EDGES = FAR + setOf("left", "top")

    /** The text of one axis: a length with `expr`, an edge offset with one, or raw text. Null: no such thing. */
    fun of(axis: JsonElement?): String? {
        val obj = axis as? JsonObject ?: return null
        val type = (obj["type"] as? JsonPrimitive)?.contentOrNull
        if (type == "edge-offset") {
            val text = SideShare.readable(obj["offset"]) ?: return null
            return from((obj["edge"] as? JsonPrimitive)?.contentOrNull.orEmpty(), text)
        }
        if (type == "raw") (obj["value"] as? JsonPrimitive)?.contentOrNull?.let { raw ->
            val edge = raw.trim().substringBefore(' ')
            if (edge.lowercase() in EDGES && ' ' in raw.trim())
                return SideShare.readable(JsonPrimitive(raw.trim().substringAfter(' ').trim()))?.let { from(edge, it) }
        }
        return SideShare.readable(obj)
    }

    private fun from(edge: String, text: String): String = if (edge.lowercase() in FAR) "calc(100% - ($text))" else text
}
