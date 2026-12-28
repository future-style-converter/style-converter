package com.styleconverter.runtime.content

// ── Wave 60 (U13, generated-box-with-radius-refused) ─────────────────────
//
// What a `::before` box of an ordinary page declares besides its size, place and
// ground: the number in a circle of a recipe (`border-radius: 50%; text-align: center;
// line-height: 28px; font-weight: 700`), the knob of a switch (`box-shadow`,
// `transform: translateX(20px)`). The bucket holds the author's text, not typed values;
// each is written here in the wire form that the ordinary extractors read.
// PseudoGeneratedBox refused the whole box for one of them.
//
// null for a property that is not in the table or a value it cannot read: the bridge
// refuses then, and names it.
//
// Twin: StyleEngine/content/PseudoBoxStyle.swift on SwiftUI, same table.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.CssVariableResolver
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PseudoBoxStyle {

    private val CORNERS = listOf("BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius")

    fun typed(name: String, raw: String, declarations: JsonObject): List<IRProperty>? {
        val value = raw.trim().lowercase()
        return when (name) {
            "box-sizing" -> if (value !in setOf("border-box", "content-box")) null
                else listOf(IRProperty("BoxSizing", JsonPrimitive(value.uppercase().replace('-', '_'))))
            "color" -> (PseudoStyledDeclarations.convert(name, raw) as? PseudoStyledDeclarations.Conversion.Typed)?.let { listOf(it.property) }
            "border-radius" -> radius(value, declarations)?.let { r -> CORNERS.map { IRProperty(it, px(r)) } }
            "font-weight" -> (value.toIntOrNull() ?: mapOf("normal" to 400, "bold" to 700)[value])
                ?.let { listOf(IRProperty("FontWeight", JsonPrimitive(it))) }
            "text-align" -> if (value !in setOf("left", "right", "center", "start", "end")) null
                else listOf(IRProperty("TextAlign", JsonPrimitive(value.uppercase())))
            "line-height" -> pixels(value)?.takeIf { value != "0" }?.let { h ->
                listOf(IRProperty("LineHeight", JsonObject(mapOf("original" to
                    JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(h)))))))
            }
            "box-shadow" -> shadow(raw)?.let(::listOf)
            "transform" -> shift(value)?.let(::listOf)
            else -> null
        }
    }

    private fun px(v: Double): JsonElement = JsonObject(mapOf("px" to JsonPrimitive(v)))

    /** `28px`, or a bare 0. */
    private fun pixels(value: String): Double? =
        if (value == "0") 0.0 else if (value.endsWith("px")) value.dropLast(2).toDoubleOrNull() else null

    /** One radius for all corners. A percentage needs both sides in px, and equal: else the corner is an ellipse. */
    private fun radius(value: String, declarations: JsonObject): Double? {
        pixels(value)?.let { return it }
        val percent = value.takeIf { it.endsWith("%") }?.dropLast(1)?.toDoubleOrNull() ?: return null
        fun side(name: String) = (declarations[name] as? JsonPrimitive)?.contentOrNull?.trim()?.let(::pixels)
        val width = side("width") ?: return null
        return if (width == side("height")) width * percent / 100 else null
    }

    /** `0 2px 5px rgba(…)`: two offsets, a blur, a colour; no `inset`, no list, no spread. */
    private fun shadow(raw: String): IRProperty? {
        val parts = raw.trim().split(Regex("\\s+"), limit = 4)
        if (parts.size != 4) return null
        val (x, y, blur) = parts.take(3).map { pixels(it) ?: return null }
        val c = ValueExtractors.parseCssColorLiteral(parts[3]) ?: CssVariableResolver.parseColorValue(parts[3]) ?: return null
        val color = JsonObject(mapOf("srgb" to JsonObject(mapOf("r" to JsonPrimitive(c.red.toDouble()),
            "g" to JsonPrimitive(c.green.toDouble()), "b" to JsonPrimitive(c.blue.toDouble()), "a" to JsonPrimitive(c.alpha.toDouble())))))
        return IRProperty("BoxShadow", JsonArray(listOf(JsonObject(mapOf("x" to px(x), "y" to px(y), "blur" to px(blur), "c" to color)))))
    }

    /** `translate(…px)`, `translateX(…px)`, `translateY(…px)`: one function, as the property `translate`. */
    private fun shift(value: String): IRProperty? {
        if (!value.endsWith(")")) return null
        val inside = value.substringAfter('(').dropLast(1).split(',').map { pixels(it.trim()) ?: return null }
        val (x, y) = when (value.substringBefore('(') to inside.size) {
            "translatex" to 1, "translate" to 1 -> inside[0] to 0.0
            "translatey" to 1 -> 0.0 to inside[0]
            "translate" to 2 -> inside[0] to inside[1]
            else -> return null
        }
        return IRProperty("Translate", JsonObject(mapOf("type" to JsonPrimitive("2d"), "x" to px(x), "y" to px(y))))
    }
}
