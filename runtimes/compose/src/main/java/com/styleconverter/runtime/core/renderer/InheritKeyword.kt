package com.styleconverter.runtime.core.renderer

// Wave 60, round 5 — `inherit` and `unset` on an inherited property (css-cascade-4 §7.3).
// The declaration carries no value of its own: it must not stand in the way of the parent's.
// The wire writes the keyword as `{"original":"inherit"}`, `{"original":{"keyword":"inherit"}}`
// or `["inherit"]`. Twin: InheritedText.takesInherited on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object InheritKeyword {

    private val WORDS = setOf("inherit", "unset")

    /** Does [p] ask for the parent's value of an inherited property? */
    fun takes(p: IRProperty): Boolean = p.type in ComponentRenderer.INHERITED_PROPERTY_TYPES && word(p.data)?.lowercase() in WORDS

    private fun word(data: JsonElement?): String? = when (data) {
        is JsonObject -> if (data["srgb"] != null || data["px"] != null) null else when (val original = data["original"]) {
            is JsonObject -> text(original["keyword"])
            else -> text(original)
        }
        is JsonArray -> data.singleOrNull()?.let(::text)
        is JsonPrimitive -> text(data)
        else -> null
    }

    private fun text(e: JsonElement?): String? = (e as? JsonPrimitive)?.contentOrNull
}
