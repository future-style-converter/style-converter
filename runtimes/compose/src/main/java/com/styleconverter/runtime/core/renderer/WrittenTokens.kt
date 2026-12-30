package com.styleconverter.runtime.core.renderer

// ── Wave 61 — the parts of a CSS text whose lengths are pixels by now ────
//
// In the shapes the converter gives them (schema/spec/02-values.md). Whatever is not
// known here is null, and WrittenValue leaves the whole value alone.
//
// Twin: Renderer/WrittenTokens.swift on SwiftUI.

import com.styleconverter.runtime.core.expressions.TypedCalc
import com.styleconverter.runtime.core.variables.CssVariableResolver
import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/** An object of the wire, its fields in the order given. */
internal fun wire(vararg fields: Pair<String, JsonElement>) = JsonObject(mapOf(*fields))
internal fun wire(text: String) = JsonPrimitive(text)

internal object WrittenTokens {

    /** [text] at its blanks, or at its commas; brackets and quotes stay whole. */
    fun split(text: String, comma: Boolean = false): List<String> = split(text) { if (comma) it == ',' else it.isWhitespace() }

    fun split(text: String, isEnd: (Char) -> Boolean): List<String> {
        val parts = mutableListOf<String>()
        val part = StringBuilder()
        var depth = 0
        var quote: Char? = null
        for (c in text) {
            when {
                quote != null -> if (c == quote) quote = null
                c == '"' || c == '\'' -> quote = c
                c == '(' -> depth++
                c == ')' -> depth--
                depth == 0 && isEnd(c) -> { parts += part.toString(); part.clear(); continue }
            }
            part.append(c)
        }
        parts += part.toString()
        return parts.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** `blur(2px) opacity(0.5)` as names and arguments; null when anything else stands between. */
    fun functions(text: String): List<Pair<String, String>>? = split(text).map {
        if ('(' !in it || !it.endsWith(')')) return null
        it.substringBefore('(').lowercase() to it.substringAfter('(').dropLast(1)
    }.takeIf { it.isNotEmpty() }

    fun number(text: String): Double? = text.trim().takeIf { t -> t.isNotEmpty() && (t.last().isDigit() || t.last() == '.') }?.toDoubleOrNull()?.takeIf { it.isFinite() }

    fun percent(text: String): Double? = if (text.endsWith('%')) number(text.dropLast(1)) else null

    private val PAGE = listOf("vw", "vh", "vmin", "vmax", "ch", "ex")

    /** `{ "px": N }`; a share or a size of the page as the converter writes it. */
    fun length(text: String): JsonObject? {
        percent(text)?.let { return relative(it, "PERCENT") }
        pixels(text)?.let { return wire("px" to LengthText.value(it)) }
        val lower = text.lowercase()
        val unit = PAGE.firstOrNull { lower.endsWith(it) } ?: return null
        return number(lower.dropLast(unit.length))?.let { relative(it, unit.uppercase()) }
    }

    /** A length, or `calc(50% + 10px)` as it stands, for a reader that knows the size (TranslatePercent). */
    fun lengthOrShare(text: String): JsonObject? = length(text) ?: wire("expr" to wire(text)).takeIf { SideShare.readable(it) != null }

    private fun relative(v: Double, unit: String) = wire("original" to wire("v" to JsonPrimitive(v), "u" to wire(unit)))

    /** A number without a unit is no length, but for 0. */
    fun pixels(text: String): Double? = number(text)?.let { return if (it == 0.0) 0.0 else null }
        ?: if ('(' in text) null else TypedCalc.px(text, TypedCalc.Bases())

    /** `{ "type": "length", "px": N }`, as a value among keywords. */
    fun typedLength(text: String): JsonObject? = length(text)?.let { JsonObject(mapOf("type" to wire("length")) + it) }

    private val TURNS = listOf("deg" to 1.0, "grad" to 0.9, "rad" to 180 / Math.PI, "turn" to 360.0)

    fun degrees(text: String): Double? {
        val lower = text.lowercase()
        val (unit, degrees) = TURNS.firstOrNull { lower.endsWith(it.first) } ?: return number(lower)?.takeIf { it == 0.0 }
        return number(lower.dropLast(unit.length))?.times(degrees)
    }

    fun angle(text: String): JsonObject? = degrees(text)?.let { wire("deg" to JsonPrimitive(it)) }

    fun color(text: String): JsonObject? {
        val lower = text.lowercase()
        if (lower == "currentcolor") return wire("original" to wire("currentColor"))
        val c = when {
            lower.startsWith("rgb") || lower.startsWith("hsl") -> function(lower) ?: return WrittenColor.value(text)
            '(' in lower -> return WrittenColor.value(text)
            else -> CssVariableResolver.parseColorValue(lower)?.let { listOf(eighth(it.red), eighth(it.green), eighth(it.blue), eighth(it.alpha)) }
        } ?: return null
        val srgb = mapOf("r" to JsonPrimitive(c[0]), "g" to JsonPrimitive(c[1]), "b" to JsonPrimitive(c[2]))
        return wire("srgb" to JsonObject(if (c[3] == 1.0) srgb else srgb + ("a" to JsonPrimitive(c[3]))), "original" to wire(text))
    }

    /** Compose keeps the bytes of a hex colour as floats. */
    private fun eighth(v: Float) = (v * 255).roundToInt() / 255.0

    /** `rgb(R, G, B, A)`, `rgb(R G B / A)` (css-color-4 §5.1) and `hsl()` (§7.1). */
    private fun function(text: String): List<Double>? {
        val parts = text.substringAfter('(', "").removeSuffix(")").split(' ', ',', '/').filter { it.isNotEmpty() }
        if (parts.size !in 3..4) return null
        val alpha = if (parts.size < 4) 1.0 else percent(parts[3])?.div(100) ?: number(parts[3]) ?: return null
        if (text.startsWith("rgb")) return parts.take(3).map { percent(it)?.div(100) ?: number(it)?.div(255) ?: return null } + alpha
        val hue = number(parts[0].removeSuffix("deg")) ?: return null
        val (saturation, light) = parts.subList(1, 3).map { ((number(it.removeSuffix("%")) ?: return null) / 100).coerceIn(0.0, 1.0) }
        val reach = saturation * minOf(light, 1 - light)
        return listOf(0, 8, 4).map { n ->
            val k = (n + hue / 30).mod(12.0)
            light - reach * maxOf(-1.0, minOf(k - 3, 9 - k, 1.0))
        } + alpha
    }

    /** The four sides of `1px 2px 3px` (css-backgrounds-3 §3.3). */
    fun sides(parts: List<String>): Map<String, JsonElement>? {
        if (parts.size !in 1..4) return null
        val right = parts.getOrElse(1) { parts[0] }
        return mapOf("top" to wire(parts[0]), "right" to wire(right),
            "bottom" to wire(parts.getOrElse(2) { parts[0] }), "left" to wire(parts.getOrElse(3) { right }))
    }
}
