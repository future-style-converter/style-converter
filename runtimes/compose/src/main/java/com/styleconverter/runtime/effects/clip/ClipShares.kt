package com.styleconverter.runtime.effects.clip

// ── Wave 61 — a basic shape whose lengths wait for the box (repair R2) ────
//
// `inset(calc(10% + 2px))`, `circle(min(50%, 2em) at calc(50% - 8px) 50%)`: every length of
// a shape may be a share and a length together (css-shapes-1 §3.1), and its pixels are known
// with the reference box, when the outline is made. The wire of such a shape is kept, each of
// its lengths gets the pixels of this box, and the readers of the plain px shapes take over.
//
// Percentages of xywh() and rect() wait here as well: those two shapes hold pixels only.
//
// Twin: StyleEngine/effects/clip/ClipShares.swift on SwiftUI.

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.hypot
import kotlin.math.sqrt

internal object ClipShares {

    /** Does [shape] hold a length the px readers cannot take before the box is known? */
    fun waits(shape: JsonObject): Boolean =
        any(shape) { it["expr"] != null } || (typeOf(shape) in PX_ONLY && any(shape) { ClipPathExtractor.percentFraction(it) != null })

    /** False when a length of [shape] can never be read (`calc(1px * 1px)`): the shape is then no value. */
    fun readable(shape: JsonObject): Boolean = !any(shape) { it["expr"] != null && SideShare.readable(it) == null }

    /** [shape] with the pixels of a reference box of [width] x [height] CSS px. */
    fun settled(shape: JsonObject, width: Float, height: Float): JsonObject {
        val round = shape["round"] as? JsonObject
        // One radius with a share is no circle in a box that is no square (css-backgrounds-3 §4.1).
        val oval = round != null && (round["expr"] != null || ClipPathExtractor.percentFraction(round) != null)
        val out = LinkedHashMap<String, JsonElement>()
        val circle = typeOf(shape) == "circle"
        val diagonal = hypot(width, height) / sqrt(2f)      // css-shapes-1 §3.1
        for ((key, value) in shape) {
            if (oval && key == "round") continue
            out[key] = when (key) {
                "t", "b", "top", "bottom", "y" -> px(value, height)
                "l", "left", "right", "x" -> px(value, width)
                // A side of inset() and rect(), or the radius of circle().
                "r" -> if (circle) px(value, diagonal, size = true) else px(value, width)
                "w", "rx" -> px(value, width, size = true)
                "h", "ry" -> px(value, height, size = true)
                "pos" -> point(value, width, height)
                "points" -> JsonArray((value as? JsonArray).orEmpty().map { point(it, width, height) })
                "roundCorners" -> (value as? JsonObject)?.let { corners(it["h"], it["v"] ?: it["h"], width, height) } ?: value
                else -> value
            }
        }
        // `circle(calc(50% - 4px))` without `at` has its radius beside its type.
        if (circle && shape["expr"] != null) { out -= "expr"; out["r"] = px(JsonObject(mapOf("expr" to shape.getValue("expr"))), diagonal, size = true) }
        if (oval) JsonArray(List(4) { round!! }).let { out["roundCorners"] = corners(it, it, width, height) }
        return JsonObject(out)
    }

    /** The outline of a shape that [waits], made anew for every box. */
    fun shape(wire: JsonObject, ref: ClipPathApplier.ClipRefBox): Shape = object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
            val box = ref.frame(size, density, layoutDirection).rect
            val settled = settled(wire, box.width / density.density, box.height / density.density)
            val shape = ClipPathExtractor.shapeOf(settled) ?: ClipShape.ReferenceBox
            return ClipPathApplier.outlineOf(shape, ref).createOutline(size, layoutDirection, density)
        }
    }

    private fun point(value: JsonElement, width: Float, height: Float): JsonElement {
        val at = value as? JsonObject ?: return value
        return JsonObject(at + listOfNotNull(at["x"]?.let { "x" to px(it, width) }, at["y"]?.let { "y" to px(it, height) }))
    }

    private fun corners(h: JsonElement?, v: JsonElement?, width: Float, height: Float): JsonObject {
        fun axis(radii: JsonElement?, side: Float) = JsonArray((radii as? JsonArray).orEmpty().map { px(it, side, size = true) })
        return JsonObject(mapOf("h" to axis(h, width), "v" to axis(v, height)))
    }

    /** What is a word, a number or already pixels stays. A [size] below zero is zero (css-values-4 §10.12). */
    private fun px(value: JsonElement, side: Float, size: Boolean = false): JsonElement {
        val obj = value as? JsonObject ?: return value
        val found = SideShare.readable(obj)?.let { LengthShare.px(it, side) }
            ?: ClipPathExtractor.percentFraction(obj)?.times(side) ?: return value
        return JsonObject(mapOf("px" to JsonPrimitive((if (size) found.coerceAtLeast(0f) else found).toDouble())))
    }

    private val PX_ONLY = setOf("xywh", "rect")
    private fun typeOf(shape: JsonObject) = (shape["type"] as? JsonPrimitive)?.contentOrNull?.lowercase()

    private fun any(value: JsonElement?, test: (JsonObject) -> Boolean): Boolean = when (value) {
        is JsonObject -> test(value) || value.values.any { any(it, test) }
        is JsonArray -> value.any { any(it, test) }
        else -> false
    }
}
