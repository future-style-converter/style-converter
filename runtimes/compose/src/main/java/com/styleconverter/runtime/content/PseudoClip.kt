package com.styleconverter.runtime.content

// `clip-path` on a `::before` / `::after` (css-masking-1 §5.1): the author's text in the form ClipPathExtractor
// reads on an element. A shape that is not known here is dropped and logged by PseudoDeclarations.
//
// Twin: StyleEngine/content/PseudoClip.swift on SwiftUI.

import com.styleconverter.runtime.core.renderer.WrittenTokens
import com.styleconverter.runtime.core.renderer.wire
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal object PseudoClip {

    private val EDGES = mapOf("left" to "0%", "top" to "0%", "center" to "50%", "right" to "100%", "bottom" to "100%")

    fun shape(raw: String): JsonObject? {
        val (name, inside) = WrittenTokens.functions(raw.trim())?.singleOrNull() ?: return null
        return when (name) {
            "polygon" -> polygon(WrittenTokens.split(inside, comma = true))
            "inset" -> inset(WrittenTokens.split(inside))
            "circle", "ellipse" -> round(name, WrittenTokens.split(inside.lowercase()))
            else -> null
        }
    }

    // em and rem get their pixels with those of the other lengths (ComputedLengths).
    private fun length(text: String): JsonObject? = WrittenTokens.lengthOrShare(text) ?: PseudoDeclarations.length(text) as? JsonObject

    private fun polygon(parts: List<String>): JsonObject? {
        val points = if (parts.firstOrNull()?.lowercase() == "nonzero") parts.drop(1) else parts
        if (points.size < 3) return null
        return wire("type" to wire("polygon"), "points" to JsonArray(points.map { point ->
            val (x, y) = WrittenTokens.split(point).takeIf { it.size == 2 }?.map { length(it) ?: return null } ?: return null
            wire("x" to x, "y" to y)
        }))
    }

    /** `inset(10% 0 round 4px)`: the sides fill in as those of `margin`; one radius. */
    private fun inset(parts: List<String>): JsonObject? {
        val at = parts.indexOfFirst { it.lowercase() == "round" }.let { if (it < 0) parts.size else it }
        val sides = parts.take(at).map { length(it) ?: return null }
        if (sides.size !in 1..4) return null
        val right = sides.getOrElse(1) { sides[0] }
        val out = linkedMapOf<String, JsonElement>("type" to wire("inset"), "t" to sides[0], "r" to right,
            "b" to sides.getOrElse(2) { sides[0] }, "l" to sides.getOrElse(3) { right })
        if (at < parts.size) out["round"] = parts.drop(at + 1).singleOrNull()?.let(::length) ?: return null
        return JsonObject(out)
    }

    /** `circle(40% at 50% 0)`, `ellipse(50% 30px)`: without a radius `closest-side`, without a place the middle. */
    private fun round(name: String, parts: List<String>): JsonObject? {
        val at = parts.indexOf("at").let { if (it < 0) parts.size else it }
        val radii = parts.take(at).map { if (it == "closest-side" || it == "farthest-side") wire(it) else length(it) ?: return null }
        val names = if (name == "circle") listOf("r") else listOf("rx", "ry")
        if (radii.isNotEmpty() && radii.size != names.size) return null
        val out = linkedMapOf<String, JsonElement>("type" to wire(name)) + names.zip(radii)
        return if (at == parts.size) JsonObject(out) else JsonObject(out + ("pos" to (place(parts.drop(at + 1)) ?: return null)))
    }

    private fun place(parts: List<String>): JsonObject? {
        if (parts.size !in 1..2) return null
        val two = if (parts.size == 2) parts else if (parts[0] in setOf("top", "bottom")) listOf("center", parts[0]) else listOf(parts[0], "center")
        // `top left`: words may name the axes in either order.
        val (x, y) = if (two[0] in setOf("top", "bottom") || two[1] in setOf("left", "right")) two.reversed() else two
        return wire("x" to (length(EDGES[x] ?: x) ?: return null), "y" to (length(EDGES[y] ?: y) ?: return null))
    }
}
