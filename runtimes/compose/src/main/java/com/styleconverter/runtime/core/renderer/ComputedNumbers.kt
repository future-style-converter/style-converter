package com.styleconverter.runtime.core.renderer

// ── Wave 61 — a number, an angle or a time written with a math function ──
//
// `opacity: calc(0.25 + 0.25)`, `rotate: calc(var(--a) * 2)`, `order: max(1, 2)`. The converter keeps the text, in the
// property's own expression form or as Generic, and no reader took it. TypedCalc works it out here, once, on the
// composed tree, and the property gets the shape the converter writes for the plain value.
//
// The value is brought into the range of the property (css-values-4 §10.12) and, where a whole number is wanted, to the
// nearest one, halfway up (§10.9.1). A value of another type (`order: calc(1px)`) is no value: the declaration stays
// without a reader, as if it were not there.
//
// Angles, numbers and times INSIDE a longer text (a transform list, a filter, a gradient) are LengthText.plain's.
//
// Twin: Renderer/ComputedNumbers.swift on SwiftUI, same properties, same refusals.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.expressions.TypedCalc
import com.styleconverter.runtime.core.expressions.TypedCalc.Kind
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.CssVariableResolver
import com.styleconverter.runtime.core.variables.CssVariableScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.floor

internal object ComputedNumbers {

    /** [prop] with its value worked out, or null when it takes no number, has no function or cannot be read. */
    fun typed(prop: IRProperty, bases: LengthText.Bases): IRProperty? {
        val data = prop.data as? JsonObject ?: return null
        val type = if (prop.type == "Generic") LengthWire.text(data, "propertyName")?.let(::typeOf) ?: return null else prop.type
        val read = READERS[type] ?: return null
        val text = written(data)?.takeIf { '(' in it } ?: return null
        val said = CssVariableResolver.resolve(text, CssVariableScope(bases.variables)) ?: return null
        read(said.trim())?.let { return IRProperty(type, it) }
        // `tab-size` takes a length too, and a word is for the reader of the property.
        if ('(' in said && LengthText.length(said, bases) == null) PropertyTracker.logOnce("number-math-$type", "[lengths] $type: '$said' is no value of it")
        return null
    }

    /** `flex-grow` is FlexGrow. */
    private fun typeOf(name: String) = name.removePrefix("-webkit-").split('-').joinToString("") { part -> part.replaceFirstChar { it.uppercaseChar() } }

    private fun written(data: JsonObject): String? = LengthWire.text(data, "rawValue") ?: LengthWire.text(data, "expr")
        ?: LengthWire.text(data, "value")?.takeIf { LengthWire.text(data, "type") == "raw" }
        ?: (data["original"] as? JsonObject)?.let { LengthWire.text(it, "expr") }

    // ── One value ──

    private fun valued(text: String, vararg kinds: Kind): Double? = TypedCalc.result(text)?.takeIf { it.kind in kinds }?.let { LengthText.rounded(it.v) }

    private fun number(text: String): Double? = valued(text, Kind.NUMBER)

    /** A number, or a share of 1: `50%` is 0.5. */
    private fun factor(text: String): Double? = number(text) ?: valued(text, Kind.SHARE)?.let { LengthText.rounded(it / 100) }

    private fun whole(text: String): Int? = number(text)?.let { floor(it + 0.5).coerceIn(Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble()).toInt() }

    private fun atLeastZero(text: String): Double? = number(text)?.coerceAtLeast(0.0)

    private fun json(v: Double) = JsonPrimitive(v)

    // ── The shapes of the converter ──

    private const val FLEX = "app.irmodels.properties.layout.flexbox."
    private const val DURATIONS = "app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations"

    private fun flex(name: String): (String) -> JsonElement? = { text ->
        atLeastZero(text)?.let { wire("value" to wire("type" to wire("$FLEX${name}Property.${name}Value.Number"), "value" to json(it)), "normalizedValue" to json(it)) }
    }

    private fun shareOfOne(text: String): JsonElement? = factor(text)?.let { json(it.coerceIn(0.0, 1.0)) }

    private val READERS: Map<String, (String) -> JsonElement?> = mapOf(
        "Opacity" to { t -> factor(t)?.let { wire("alpha" to json(it.coerceIn(0.0, 1.0)), "original" to wire("type" to wire("number"), "value" to json(it))) } },
        "FillOpacity" to ::shareOfOne, "StrokeOpacity" to ::shareOfOne,
        "FlexGrow" to flex("FlexGrow"), "FlexShrink" to flex("FlexShrink"),
        "Order" to { t -> whole(t)?.let(::JsonPrimitive) },
        "ZIndex" to { t -> whole(t)?.let(::JsonPrimitive)?.let { wire("value" to it, "original" to wire("type" to wire("integer"), "value" to it)) } },
        // The converter writes 900 for anything above it.
        "FontWeight" to { t -> whole(t)?.let { JsonPrimitive(it.coerceIn(1, 900)) } },
        "ColumnCount" to { t -> whole(t)?.let { json(it.coerceAtLeast(1).toDouble()) } },
        "LineClamp" to { t -> whole(t)?.let { wire("type" to wire("lines"), "count" to json(it.coerceAtLeast(1).toDouble())) } },
        "TabSize" to { t -> atLeastZero(t)?.let { wire("type" to wire("number"), "value" to json(it)) } },
        "AspectRatio" to ::ratio, "Rotate" to ::rotate, "Scale" to ::scale,
        "AnimationIterationCount" to { t -> each(t) { part -> if (part.lowercase() == "infinite") wire("infinite") else atLeastZero(part)?.let(::json) } },
        "AnimationDuration" to { t -> times(t, from = 0.0)?.let { wire("type" to wire(DURATIONS), "durations" to it) } },
        "AnimationDelay" to { t -> times(t) }, "TransitionDuration" to { t -> times(t, from = 0.0) }, "TransitionDelay" to { t -> times(t) })

    /** Every part between commas read, or none. */
    private fun each(text: String, read: (String) -> JsonElement?): JsonArray? =
        JsonArray(WrittenTokens.split(text, comma = true).map { read(it) ?: return null }).takeIf { it.isNotEmpty() }

    private fun times(text: String, from: Double? = null): JsonArray? =
        each(text) { part -> valued(part, Kind.TIME)?.let { wire("ms" to json(if (from == null) it else it.coerceAtLeast(from))) } }

    /** css-sizing-4 §5.1: `<number>`, or two with a slash, and `auto` before or behind it. A ratio with 0 in it is none. */
    private fun ratio(text: String): JsonElement? {
        val parts = WrittenTokens.split(text)
        val given = parts.filter { it.lowercase() != "auto" }.joinToString(" ")
        val sides = WrittenTokens.split(given) { it == '/' }.map { number(it)?.takeIf { v -> v > 0 } ?: return null }
        val auto = if (parts.any { it.lowercase() == "auto" }) mapOf("auto" to JsonPrimitive(true)) else emptyMap()
        return when (sides.size) {
            1 -> wire("ratio" to JsonObject(auto + ("value" to json(sides[0]))), "normalizedRatio" to json(sides[0]))
            2 -> wire("ratio" to JsonObject(auto + mapOf("w" to json(sides[0]), "h" to json(sides[1]))), "normalizedRatio" to json(sides[0] / sides[1]))
            else -> null
        }
    }

    private val AXES = mapOf("x" to listOf(1.0, 0.0, 0.0), "y" to listOf(0.0, 1.0, 0.0), "z" to listOf(0.0, 0.0, 1.0))

    /** css-transforms-2 §5.1: an angle, before or behind it the axis by name or by three numbers. */
    private fun rotate(text: String): JsonElement? {
        val parts = WrittenTokens.split(text)
        val turn = parts.mapNotNull { valued(it, Kind.ANGLE) }.singleOrNull() ?: return null
        val rest = parts.filter { valued(it, Kind.ANGLE) == null }
        if (rest.isEmpty()) return wire("type" to wire("angle"), "deg" to json(turn))
        val axis = if (rest.size == 1) AXES[rest[0].lowercase()] ?: return null else rest.map { number(it) ?: return null }
        if (axis.size != 3) return null
        return wire("type" to wire("axis-angle"), "x" to json(axis[0]), "y" to json(axis[1]), "z" to json(axis[2]), "angle" to wire("deg" to json(turn)))
    }

    /** css-transforms-2 §5. */
    private fun scale(text: String): JsonElement? {
        val by = WrittenTokens.split(text).map { json(factor(it) ?: return null) }
        return when (by.size) {
            1 -> wire("type" to wire("uniform"), "value" to by[0])
            2 -> wire("type" to wire("2d"), "x" to by[0], "y" to by[1])
            3 -> wire("type" to wire("3d"), "x" to by[0], "y" to by[1], "z" to by[2])
            else -> null
        }
    }
}
