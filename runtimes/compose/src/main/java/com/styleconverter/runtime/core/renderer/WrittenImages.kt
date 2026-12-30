package com.styleconverter.runtime.core.renderer

// ── Wave 61 — the layers of `background-image` for WrittenValue ──────────
//
// Gradients whose lengths are pixels by now (css-images-3 §3), beside pictures and
// `none`, in the shape of the converter's BackgroundImagePropertyParser. A stop that mixes a share and a
// length stays `{"expr":…}`: GradientStopResolver knows the line. Around a circle a share and an angle are
// the same thing, so a conic stop is a share at once.
//
// Refused: an interpolation space and colours of css-color-4 that mix in another one;
// their stops need the converter's colour arithmetic.
//
// Twin: Renderer/WrittenImages.swift on SwiftUI.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.renderer.WrittenTokens as Tokens
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

internal object WrittenImages {

    fun layers(text: String): JsonElement? = JsonArray(Tokens.split(text, comma = true).map { layer(it) ?: return null })

    private fun layer(text: String): JsonElement? {
        if (text.lowercase() == "none") return wire("none")
        val (name, inside) = Tokens.functions(text)?.first() ?: return null
        if (name == "url") {
            val address = inside.trim('"', '\'', ' ')
            return if (address.startsWith("data:", ignoreCase = true)) wire("url" to wire(address), "data" to JsonPrimitive(true)) else wire(address)
        }
        val parts = Tokens.split(inside.lowercase(), comma = true)
        val first = parts.firstOrNull() ?: return null
        if (!name.endsWith("-gradient") || "in" in Tokens.split(first)) return null
        val fields = linkedMapOf<String, JsonElement>("type" to wire(name))
        var radius: Double? = null
        // The first part is a colour stop, or it says where the gradient goes.
        val hasStart = Tokens.color(Tokens.split(first)[0]) == null
        if (hasStart) when (name.removePrefix("repeating-")) {
            "linear-gradient" -> fields["angle"] = wire("deg" to JsonPrimitive(Tokens.degrees(first) ?: towards(first) ?: return null))
            "radial-gradient" -> radius = radial(first, fields) ?: return null
            "conic-gradient" -> if (!conic(first, fields)) return null
            else -> return null
        }
        // The converter loses the place of a stop at a bare angle, so without math the list is as it is in px.
        val turns = "conic" in name && LengthText.MATH.any { "$it(" in inside }
        val stops = parts.drop(if (hasStart) 1 else 0).flatMap { stop(it, turns) ?: return null }.ifEmpty { return null }
        fields["stops"] = JsonArray((radius?.takeIf { it > 0 }?.let { onRadius(stops, it) } ?: stops).map(::JsonObject))
        return JsonObject(fields)
    }

    private val SIDES = mapOf(setOf("top") to 0.0, setOf("top", "right") to 45.0, setOf("right") to 90.0, setOf("bottom", "right") to 135.0,
        setOf("bottom") to 180.0, setOf("bottom", "left") to 225.0, setOf("left") to 270.0, setOf("top", "left") to 315.0)

    private fun towards(text: String): Double? = Tokens.split(text).let { if (it.first() == "to") SIDES[it.drop(1).toSet()] else null }

    // ── Where the gradient starts ──

    /** The radius when the circle has one, else 0; null when [text] cannot be read. */
    private fun radial(text: String, fields: MutableMap<String, JsonElement>): Double? {
        val sizes = mutableListOf<Double>()
        val words = Tokens.split(text)
        val at = words.indexOf("at").let { if (it < 0) words.size else it }
        for (word in words.take(at)) when {
            word == "circle" || word == "ellipse" -> fields["shape"] = wire(word)
            word.startsWith("closest-") || word.startsWith("farthest-") -> fields["size"] = wire(word)
            else -> sizes += Tokens.pixels(word) ?: return null
        }
        if (at < words.size) fields["pos"] = position(words.drop(at + 1)) ?: return null
        // An ellipse with two radii has no form on the wire: the default size is drawn, as in px.
        val radius = sizes.firstOrNull()?.takeIf { it > 0 && sizes.last() == it } ?: return 0.0
        fields["shape"] = wire("circle")
        return radius
    }

    private fun conic(text: String, fields: MutableMap<String, JsonElement>): Boolean {
        var words = Tokens.split(text)
        if (words.first() == "from" && words.size > 1) {
            fields["angle"] = Tokens.angle(words[1]) ?: return false
            words = words.drop(2)
        }
        if (words.firstOrNull() != "at") return words.isEmpty()
        fields["pos"] = position(words.drop(1)) ?: return false
        return true
    }

    private val SHARES = mapOf("left" to 0.0, "top" to 0.0, "center" to 50.0, "right" to 100.0, "bottom" to 100.0)

    /** Shares are bare numbers here, words are shares. */
    private fun position(words: List<String>): JsonElement? {
        if (words.size !in 1..2) return null
        val pair = if (words.size == 1) words + "center" else words
        val turned = pair[0] in setOf("top", "bottom") || pair[1] in setOf("left", "right")
        fun place(word: String): JsonElement? =
            (SHARES[word] ?: Tokens.percent(word) ?: if (word == "0") 0.0 else null)?.let { JsonPrimitive(it) } ?: Tokens.length(word)
        val (x, y) = if (turned) pair.reversed() else pair
        return wire("x" to (place(x) ?: return null), "y" to (place(y) ?: return null))
    }

    // ── Stops ──

    /** `red 10px 20px` is two stops of one colour (css-images-4 §3.5.1). */
    private fun stop(text: String, turns: Boolean): List<Map<String, JsonElement>>? {
        val parts = Tokens.split(text)
        if (parts.size !in 1..3) return null
        if (parts.size == 1 && Tokens.color(text) == null && (Tokens.percent(text) != null || Tokens.lengthOrShare(text) != null)) {
            PropertyTracker.logOnce("gradient-hint", "[gradient] the colour hint '$text' (css-images-4 §3.5.3) is not drawn; the colours mix evenly")
            return emptyList()
        }
        val color = "color" to (Tokens.color(parts[0]) ?: return null)
        if (parts.size == 1) return listOf(mapOf(color, "position" to JsonNull))
        return parts.drop(1).map { part ->
            val share = if (part == "0") 0.0 else Tokens.percent(part) ?: if (turns) turn(part) else null
            if (share != null) return@map mapOf(color, "position" to JsonPrimitive(share))
            // A number is no place, and `calc(5)` is `5` by now.
            val length = Tokens.lengthOrShare(part)
                ?: if ('(' in part || part.toDoubleOrNull() != null) return null else return@map mapOf(color, "position" to JsonNull)
            mapOf(color, "position" to JsonNull, "positionLength" to length)
        }
    }

    private val ANGLE = Regex("([0-9]*\\.?[0-9]+)(deg|grad|rad|turn)")

    /** `90deg` and `calc(25% + 10deg)` in percent of a turn. */
    private fun turn(text: String): Double? = LengthShare.px(ANGLE.replace(text) {
        (Tokens.degrees(it.value)!! / 3.6).toBigDecimal().toPlainString() + "%"
    }, 100f)?.toDouble()

    /** Of a circle with a radius the stops are lengths (the converter's RadialRadius). */
    private fun onRadius(stops: List<Map<String, JsonElement>>, radius: Double) = stops.mapIndexed { i, stop ->
        SideShare.readable(stop["positionLength"])?.let { text ->
            val px = LengthShare.px(text, radius.toFloat()) ?: return@mapIndexed stop
            return@mapIndexed stop + ("positionLength" to wire("px" to LengthText.value(px.toDouble())))
        }
        val share = (stop["position"] as? JsonPrimitive)?.doubleOrNull ?: when {
            "positionLength" in stop -> null
            i == 0 -> 0.0
            i == stops.lastIndex -> 100.0
            else -> null
        } ?: return@mapIndexed stop
        stop + mapOf("position" to JsonNull, "positionLength" to wire("px" to LengthText.value(share * radius / 100)))
    }
}
