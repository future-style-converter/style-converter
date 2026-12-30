package com.styleconverter.runtime.core.renderer

// ── Wave 61 — the wire shapes of a length, whatever property holds it ────
//
// (schema/spec/02-values.md). Each becomes what the converter writes for the same length
// in px, so no reader has to know the others:
//
//     { "original": { "v": 2, "u": "EM" } }            → { "px": 40 }
//     { "type": "length", "original": {…} }            → { "type": "length", "px": 40 }
//     { "expr": "calc(1em + 2px)" }                    → { "px": 22 }
//     { "type": "expression", "expr": "calc(…)" }      → { "type": "length", "px": 22 }
//     { "type": "raw", "value": "calc(…)" }            → { "type": "length", "px": 22 }
//     { "px": 0, "original": { …em… } }  (letter-spacing) → the px of both levels
//     { "px": 3, "original": "calc(…)" } (border widths)  → { "px": 22 }
//
// Text that is more than one length is rewritten by LengthText.
//
// Twin: Renderer/LengthWire.swift on SwiftUI.

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal object LengthWire {

    /** Fields that hold an address or a name, never a length. */
    private val NAMES = setOf("url", "src", "href", "name", "type", "u", "propertyName")

    /** Fields of `cross-fade()` and `image()` that hold pictures: a bare text there is an address. */
    private val PICTURES = setOf("image", "srcs")

    /** Types whose text is shown or names something: `text-overflow: "2em"`, an emphasis mark, a language. */
    private fun isSpoken(type: String?) = type in setOf("custom", "string", "language-tag") || type?.endsWith(".CustomString") == true

    /** Where the text of an expression stands. */
    private val TEXTS = listOf("expr", "value", "raw")

    /** [value] in pixels; the same object when nothing changes. */
    fun filled(value: JsonElement, bases: LengthText.Bases): JsonElement = when (value) {
        is JsonPrimitive -> if (!value.isString) value else LengthText.inPixels(value.content, bases).let { if (it === value.content) value else JsonPrimitive(it) }
        is JsonArray -> {
            val items = value.map { filled(it, bases) }
            if (items.indices.all { items[it] === value[it] }) value else JsonArray(items)
        }
        is JsonObject -> fields(value, bases)
    }

    /** A picture, a list of them, or the outline of a clip: a bare text is an address (`"img/2em.png"`), unless it is a function. */
    fun filledBesideAddresses(value: JsonElement, bases: LengthText.Bases): JsonElement = when (value) {
        is JsonPrimitive -> if (value.isString && WrittenTokens.functions(value.content) == null) value else filled(value, bases)
        is JsonArray -> {
            val items = value.map { filledBesideAddresses(it, bases) }
            if (items.indices.all { items[it] === value[it] }) value else JsonArray(items)
        }
        is JsonObject -> fields(value, bases)
    }

    private fun fields(value: JsonObject, bases: LengthText.Bases): JsonObject {
        // A colour: its text is the author's.
        if ("srgb" in value || isSpoken(text(value, "type"))) return value
        if ("px" !in value && "normalizedPixels" !in value) {
            val written = value["original"] as? JsonObject
            val v = written?.let { number(it, "v") }
            val unit = written?.let { text(it, "u") }
            if (v != null && unit != null) {
                val px = bases.pixels(v, unit) ?: return value
                // The written unit goes: several readers take a length with one for "not known".
                return JsonObject(value - "original" + ("px" to LengthText.value(px)))
            }
            val type = text(value, "type")
            val isText = type == "expression" || type == "raw"
            for (key in TEXTS) {
                // `value` is a number or a word but for an expression.
                if (key == "value" && !isText) continue
                val px = text(value, key)?.let { LengthText.length(it, bases) } ?: continue
                // Another type says what the length is for (`circle`, `auto-length`) and stays.
                return JsonObject((if (isText) value + ("type" to JsonPrimitive("length")) else value) - key + ("px" to LengthText.value(px)))
            }
        }
        val out = value.mapValues { (key, field) ->
            if (key in NAMES) field else if (key in PICTURES) filledBesideAddresses(field, bases) else filled(field, bases)
        }
        return lifted(value, out, bases) ?: if (out.all { it.value === value[it.key] }) value else JsonObject(out)
    }

    /** Pixels that stood beside a relative length were a guess: they follow it. Null when there are none. */
    private fun lifted(value: JsonObject, out: Map<String, JsonElement>, bases: LengthText.Bases): JsonObject? {
        if ("px" !in value) return null
        text(value, "original")?.let { written ->
            val px = LengthText.length(written, bases) ?: return null
            return JsonObject(out - "original" + ("px" to LengthText.value(px)))
        }
        val before = value["original"] as? JsonObject ?: return null
        val after = out["original"] as? JsonObject ?: return null
        val px = after["px"]?.takeIf { "px" !in before } ?: return null
        return JsonObject((if ("type" in after) out else out - "original") + ("px" to px))
    }

    fun text(o: JsonObject, key: String): String? = (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    fun number(o: JsonObject, key: String): Double? = (o[key] as? JsonPrimitive)?.doubleOrNull
}
