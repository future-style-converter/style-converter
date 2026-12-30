package com.styleconverter.runtime.core.renderer

// ── Wave 61 — a custom property in the place of a length ─────────────────
//
// `gap: var(--g)`, `max-width: var(--measure)`. The converter keeps the text, in whatever
// shape the property has for text; one it has no reader for comes as Generic. Here the
// variable is put in and the value gets the shape it has without one.
//
// The em of a custom property counts from the element that USES it (css-variables-1 §2),
// so the text goes in before the lengths get their pixels.
//
// Only a value that is a length then, or text of lengths that its reader knows. A colour,
// a keyword and a reference to nothing stay for DynamicValueResolver, which knows what
// they come to.
//
// Twin: Renderer/LengthVariables.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.CssVariableResolver
import com.styleconverter.runtime.core.variables.CssVariableScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object LengthVariables {

    fun resolved(prop: IRProperty, bases: LengthText.Bases): IRProperty {
        val filled = prop.data?.let { filled(it, CssVariableScope(bases.variables)) } ?: return prop
        val isGeneric = prop.type == "Generic"
        val name = (filled as? JsonObject)?.let { LengthWire.text(it, "propertyName") }
        val text = (filled as? JsonObject)?.let { LengthWire.text(it, "rawValue") }
        if (isGeneric && (name == null || text == null || name.startsWith('-'))) return prop
        val typed = if (!isGeneric) IRProperty(prop.type, filled)
            else IRProperty(name!!.split('-').joinToString("") { part -> part.replaceFirstChar { it.uppercaseChar() } }, wire("expr" to wire(text!!)))
        WrittenValue.typed(typed, bases, isNew = true)?.let { return IRProperty(typed.type, it) }
        val out = ComputedLengths.withPixels(typed, bases)
        val data = out.data as? JsonObject
        if (data == null || !isLength(data)) return prop
        return if (isGeneric) IRProperty(typed.type, JsonObject(data + ("type" to wire(if ("px" in data) "length" else "expression")))) else out
    }

    /** Does a text in it have `var(`? A colour that is resolved has the author's word beside it. */
    fun holds(data: JsonElement): Boolean = when (data) {
        is JsonPrimitive -> data.isString && "var(" in data.content
        is JsonArray -> data.any(::holds)
        is JsonObject -> "srgb" !in data && data.values.any(::holds)
    }

    /** Null when a reference has no value and no fallback. */
    private fun filled(data: JsonElement, scope: CssVariableScope): JsonElement? = when (data) {
        is JsonPrimitive -> if (holds(data)) CssVariableResolver.resolve(data.content, scope)?.let(::JsonPrimitive) else data
        is JsonArray -> JsonArray(data.map { filled(it, scope) ?: return null })
        is JsonObject -> JsonObject(data.mapValues { filled(it.value, scope) ?: return null })
    }

    /** Pixels, or one math function that only waits for the box it is a share of. */
    private fun isLength(data: JsonObject): Boolean {
        if ("px" in data || "normalizedPixels" in data) return LengthWire.text(data, "original") == null
        val text = LengthWire.text(data, "expr") ?: LengthWire.text(data, "value")?.takeIf { LengthWire.text(data, "type") == "raw" }
        return text != null && LengthText.isOneFunction(text.trim())
    }
}
