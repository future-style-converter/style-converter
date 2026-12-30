package com.styleconverter.runtime.core.renderer

// Wave 61 — `line-height` with pixels (css-inline-3 §4.2). Its em and ch count from the font of the box, its lh from the
// line of the parent, a per cent in calc() from the font size. calc() can come to a number too, and a number is not a
// length: a box below counts it from its own font.
//
// Twin: Renderer/ComputedLine.swift on SwiftUI.

import com.styleconverter.runtime.core.expressions.TypedCalc
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.CssVariableResolver
import com.styleconverter.runtime.core.variables.CssVariableScope
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object ComputedLine {

    /** [properties] with the line height the box computes; [above] are the parent's bases. The same list without one. */
    fun resolved(properties: List<IRProperty>, bases: LengthText.Bases, above: LengthText.Bases): List<IRProperty> {
        if (properties.none { it.type == "LineHeight" }) return properties
        val own = bases.copy(font = bases.font?.onLineHeight(above.font), holds = false)
        val out = properties.map { p ->
            if (p.type != "LineHeight") return@map p
            val data = p.data as? JsonObject ?: return@map p
            value(data, own).let { if (it === data) p else IRProperty(p.type, it) }
        }
        return if (out.indices.all { out[it] === properties[it] }) properties else out
    }

    /** The shape the converter gives to `line-height: 24px`. */
    fun wire(px: Double): JsonObject = wire("original" to wire("type" to wire("length"), "px" to LengthText.value(px)))

    private fun value(data: JsonObject, bases: LengthText.Bases): JsonElement {
        val written = data["original"] as? JsonObject ?: return data
        if ("px" in data) return data
        val expression = LengthWire.text(written, "expr") ?: return LengthWire.filled(data, bases)
        val text = CssVariableResolver.resolve(expression, CssVariableScope(bases.variables)) ?: return data
        return read(text, bases) ?: data
    }

    /** A line height as CSS text. */
    fun read(text: String, bases: LengthText.Bases): JsonObject? {
        val word = text.trim().lowercase()
        if (word == "normal") return wire("multiplier" to JsonPrimitive(1.2), "original" to wire("normal"))
        WrittenTokens.percent(word)?.let { share ->
            return wire("multiplier" to JsonPrimitive(share / 100), "original" to wire("type" to wire("percentage"), "value" to JsonPrimitive(share)))
        }
        // A math function can come to a number, and to one below 0, which is brought back to it (css-values-4 §10.12).
        val math = if (LengthText.isOneFunction(word)) TypedCalc.result(word)?.takeIf { it.kind == TypedCalc.Kind.NUMBER } else null
        val number = WrittenTokens.number(word) ?: math?.let { LengthText.rounded(it.v).coerceAtLeast(0.0) }
        if (number != null && number >= 0) return wire("multiplier" to JsonPrimitive(number), "original" to wire("type" to wire("number"), "value" to JsonPrimitive(number)))
        return LengthText.evaluated(word, bases, bases.em)?.let { wire(it.coerceAtLeast(0.0)) }
    }
}
