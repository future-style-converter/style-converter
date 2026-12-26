package com.styleconverter.runtime.core.ir

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Wave 58 — one bold and / or slanted range of a component's text (`meta.textStyles`,
 * schema/spec/04-metadata-fields.md): a `<strong>`, `<em>`, … that the producer folded into the
 * sentence around it. Twin: IRTextStyle.swift.
 *
 * @property start first UTF-16 offset in the text.
 * @property end offset after the last one.
 * @property bolder css-fonts-4 §2.2.1 `bolder`, counted from the component's own weight.
 * @property italic css-fonts-4 §2.4 `italic`.
 */
@Serializable
data class IRTextStyle(
    val start: Int,
    val end: Int,
    val bolder: Boolean = false,
    val italic: Boolean = false,
) {
    companion object {
        private val KEYS = setOf("start", "end", "fontWeight", "fontStyle")

        /** The strict reader: null when the key is absent, an exception for a shape no producer may write. */
        fun decode(el: JsonElement?, ownerId: String): List<IRTextStyle>? {
            if (el == null) return null
            val where = "component '$ownerId': meta.textStyles"
            val entries = requireNotNull(el as? JsonArray) { "$where must be an array" }
            require(entries.isNotEmpty()) { "$where present but empty (schema: minItems 1)" }
            return entries.map { entry ->
                val o = requireNotNull(entry as? JsonObject) { "$where entries must be objects" }
                val extra = o.keys - KEYS
                require(extra.isEmpty()) { "$where entry has unknown key(s) $extra" }
                val start = (o["start"] as? JsonPrimitive)?.intOrNull
                val end = (o["end"] as? JsonPrimitive)?.intOrNull
                require(start != null && end != null && start >= 0 && end > start) {
                    "$where entry needs text offsets 'start' < 'end'"
                }
                // The one value each key can have today; another one is a newer producer's.
                val weight = (o["fontWeight"] as? JsonPrimitive)?.contentOrNull
                val slant = (o["fontStyle"] as? JsonPrimitive)?.contentOrNull
                require(weight == null || weight == "bolder") { "$where 'fontWeight' must be 'bolder'" }
                require(slant == null || slant == "italic") { "$where 'fontStyle' must be 'italic'" }
                IRTextStyle(start, end, bolder = weight != null, italic = slant != null)
            }
        }
    }
}
