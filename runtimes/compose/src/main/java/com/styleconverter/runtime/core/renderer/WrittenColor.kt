package com.styleconverter.runtime.core.renderer

// ── Wave 61 — the colour functions of css-color-4 and color-mix() ────────
//
// For WrittenTokens: `0 calc(1em + 2px) 4px oklch(0.5 0.1 120)` is text to the converter,
// so its colour comes here. The arithmetic is GradientColorMath's.
//
// Twin: Renderer/WrittenColor.swift on SwiftUI.

import com.styleconverter.runtime.color.GradientColorMath
import com.styleconverter.runtime.color.GradientInterpolation
import com.styleconverter.runtime.color.GradientInterpolation.Space
import com.styleconverter.runtime.core.renderer.WrittenTokens as Tokens
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object WrittenColor {

    /** @param full what 100% of each part is; @param hue which part is an angle. */
    private class Parts(val space: Space, val full: List<Double>, val hue: Int? = null)

    /** css-color-4 §8 and §9. */
    private val SPACES = mapOf(
        "hsl" to Parts(Space.HSL, listOf(1.0, 100.0, 100.0), 0), "hsla" to Parts(Space.HSL, listOf(1.0, 100.0, 100.0), 0),
        "hwb" to Parts(Space.HWB, listOf(1.0, 100.0, 100.0), 0),
        "lab" to Parts(Space.LAB, listOf(100.0, 125.0, 125.0)), "lch" to Parts(Space.LCH, listOf(100.0, 150.0, 1.0), 2),
        "oklab" to Parts(Space.OKLAB, listOf(1.0, 0.4, 0.4)), "oklch" to Parts(Space.OKLCH, listOf(1.0, 0.4, 1.0), 2))

    /** The colour in the shape of the wire, null when it is none of these. */
    fun value(text: String): JsonObject? {
        val (name, inside) = Tokens.functions(text.lowercase())?.first() ?: return null
        if (name == "color-mix") return mix(inside)
        val halves = inside.split('/')
        val parts = Tokens.split(halves[0]) { it == ',' || it.isWhitespace() }.toMutableList()
        val read = if (name == "color") {
            val space = GradientInterpolation.parse("in " + (parts.removeFirstOrNull() ?: return null)).space
            if (space == Space.LEGACY) return null
            Parts(space, listOf(1.0, 1.0, 1.0))
        } else SPACES[name] ?: return null
        if (halves.size > 2) return null
        val alpha = when {
            halves.size == 2 -> part(halves[1].trim(), 1.0) ?: return null
            parts.size == 4 -> part(parts.removeAt(3), 1.0) ?: return null
            else -> 1.0
        }.coerceIn(0.0, 1.0)
        if (parts.size != 3) return null
        val v = parts.mapIndexed { i, one ->
            (if (i == read.hue) Tokens.number(one) ?: Tokens.degrees(one) else part(one, read.full[i])) ?: return null
        }
        val c = GradientColorMath.toSrgb(GradientColorMath.Triple3(v[0], v[1], v[2]), read.space)
        val srgb = mapOf("r" to JsonPrimitive(c.c0), "g" to JsonPrimitive(c.c1), "b" to JsonPrimitive(c.c2))
        return wire("srgb" to JsonObject(if (alpha == 1.0) srgb else srgb + ("a" to JsonPrimitive(alpha))), "original" to wire(text))
    }

    private fun part(text: String, full: Double): Double? =
        if (text == "none") 0.0 else Tokens.percent(text)?.let { it / 100 * full } ?: Tokens.number(text)

    /** `color-mix(in srgb, red 30%, blue)` stays a mix on the wire: its readers know currentColor. */
    private fun mix(inside: String): JsonObject? {
        val parts = Tokens.split(inside, comma = true)
        val space = parts.firstOrNull()?.let { Tokens.split(it) }
        if (parts.size != 3 || space?.size != 2 || space[0] != "in") return null
        val out = linkedMapOf<String, JsonElement>("type" to wire("color-mix"), "colorSpace" to wire(space[1]))
        for (i in 1..2) {
            val (shares, words) = Tokens.split(parts[i]).partition { Tokens.percent(it) != null }
            if (words.size != 1 || shares.size > 1) return null
            shares.firstOrNull()?.let { out["percent$i"] = JsonPrimitive(Tokens.percent(it)) }
            out["color$i"] = wire(words[0])
        }
        return wire("original" to JsonObject(out))
    }
}
