package com.styleconverter.runtime.core.renderer

// ── Wave 61 — a value that came as text gets its type back ───────────────
//
// Some properties come as the author's text as soon as ONE of their lengths is a math
// function: `box-shadow: 0 calc(1em + 2px) 4px red`, `transform: translate(calc(2em -
// 4px), 0)`. No reader takes that text. With the lengths in px it is the text the
// converter knows, so it gets the shape the converter gives to it (its parser and
// serializer for each property are the source).
//
// Only text that ComputedLengths has just changed, and only when nothing is left that the
// layout must find out: the same declaration in px has no other shape then.
//
// Twin: Renderer/WrittenValue.swift on SwiftUI, same properties, same refusals.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.WrittenTokens as Tokens
import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object WrittenValue {

    /** The typed value of [prop], or null when it has one or cannot be read.
     *  @param isNew the text was made here (LengthVariables), so it counts also when its lengths were pixels already. */
    fun typed(prop: IRProperty, bases: LengthText.Bases, isNew: Boolean = false): JsonElement? {
        val read = READERS[prop.type] ?: return null
        val text = written(prop.data) ?: return null
        val inPixels = fromFarEdge(LengthText.inPixels(text, bases), prop.type)
        // `translateX(calc(50% + 10px))` is ready as it stands: TranslatePercent knows the size at draw time.
        // A stop of a gradient may be such a sum too; without one the text is the converter's to read, and it could not.
        val withShare = !LATER.containsMatchIn(inPixels) &&
            if (prop.type == "BackgroundImage") UNFINISHED.containsMatchIn(inPixels) else prop.type in SHARING && '%' in inPixels
        if (!withShare && (!isNew && inPixels === text || UNFINISHED.containsMatchIn(inPixels))) return null
        read(inPixels)?.let { return it }
        if (isNew) return null
        PropertyTracker.logOnce("written-value-${prop.type}", "[lengths] ${prop.type}: no reader for '$inPixels'")
        return null
    }

    /** What has a typed form with a share inside: the reader finds the size it counts from. */
    private val SHARING = setOf("Transform", "GridTemplateColumns", "GridTemplateRows", "GridAutoColumns", "GridAutoRows")

    /** `calc(100% - 10px)` is `right 10px`, or `bottom 10px`: the converter reads it that way too. */
    private fun fromFarEdge(text: String, type: String): String {
        val edge = when (type) { "BackgroundPositionX" -> "right"; "BackgroundPositionY" -> "bottom"; else -> return text }
        val (sign, length) = FAR_EDGE.matchEntire(text)?.destructured ?: return text
        return if (sign == "-") "$edge $length" else "$edge -$length"
    }

    private val FAR_EDGE = Regex("\\s*calc\\(\\s*100%\\s+([+-])\\s+([0-9.]+px)\\s*\\)\\s*", RegexOption.IGNORE_CASE)

    /** `minmax(` holds a `max(` that is none. */
    private val UNFINISHED = Regex("(?<![a-z-])(${(LengthText.MATH + listOf("var", "env")).joinToString("|")})\\(", RegexOption.IGNORE_CASE)

    private val LATER = Regex("(?<![a-z-])(var|env)\\(", RegexOption.IGNORE_CASE)

    private fun written(data: JsonElement?): String? = when (data) {
        // `background-image` packs its layers in one text, a position repeats it for both axes.
        is JsonArray -> (data.singleOrNull() as? JsonObject)?.let { LengthWire.text(it, "raw") }
        is JsonPrimitive -> data.content.takeIf { data.isString }
        is JsonObject -> LengthWire.text(data, "expr") ?: LengthWire.text(data, "raw")
            // `animation-range` leaves both edges in the first.
            ?: LengthWire.text(data, "start")?.takeIf { data["end"] is JsonNull } ?: run {
            val holder = data["x"] as? JsonObject ?: data["width"] as? JsonObject ?: data
            LengthWire.text(holder, "value")?.takeIf { LengthWire.text(holder, "type") == "raw" }
        }
        null -> null
    }

    private val READERS: Map<String, (String) -> JsonElement?> = mapOf(
        "Filter" to ::filters, "BackdropFilter" to ::filters, "Transform" to ::transform, "BoxShadow" to ::shadows, "TextShadow" to ::shadows,
        "BackgroundImage" to WrittenImages::layers,
        "GridTemplateColumns" to ::tracks, "GridTemplateRows" to ::tracks, "GridAutoColumns" to ::tracks, "GridAutoRows" to ::tracks,
        "BackgroundSize" to ::backgroundSize, "Translate" to ::translate, "BorderSpacing" to ::spacing, "LetterSpacing" to ::letters, "WordSpacing" to ::letters,
        "BorderTopLeftRadius" to ::radius, "BorderTopRightRadius" to ::radius, "BorderBottomLeftRadius" to ::radius, "BorderBottomRightRadius" to ::radius,
        "ObjectPosition" to ::objectPosition, "TransformOrigin" to ::transformOrigin, "OffsetAnchor" to ::anchor, "OffsetPosition" to ::anchor,
        "BackgroundPositionX" to ::edgeOffset, "BackgroundPositionY" to ::edgeOffset, "MaskSize" to ::maskSize,
        "MaskBorderWidth" to ::borderSides, "MaskBorderOutset" to ::borderSides, "BorderEndEndRadius" to ::radius,
        "StrokeDasharray" to ::dashes, "ShapeOutside" to { wire("type" to wire("basic-shape"), "shape" to wire(it)) },
        "AnimationRangeStart" to ::rangeEdge, "AnimationRangeEnd" to ::rangeEdge, "AnimationRange" to ::range)

    /** Every item read, or none. */
    private fun <T> List<T>.allOrNull(read: (T) -> JsonElement?): JsonArray? = JsonArray(map { read(it) ?: return null })

    // ── Lists of functions ──

    private fun filters(text: String): JsonElement? = Tokens.functions(text)?.allOrNull { (name, inside) ->
        when (name) {
            "blur" -> Tokens.length(inside)?.let { mapOf("r" to it) }
            "hue-rotate" -> Tokens.angle(inside)?.let { mapOf("a" to it) }
            "drop-shadow" -> shadow(inside, blur = "r")
            "brightness", "contrast", "grayscale", "invert", "opacity", "saturate", "sepia" ->
                (Tokens.percent(inside) ?: Tokens.number(inside)?.times(100))?.let { mapOf("v" to JsonPrimitive(it)) }
            else -> null
        }?.let { JsonObject(mapOf("fn" to wire(name)) + it) }
    }

    private fun transform(text: String): JsonElement? = Tokens.functions(text)
        ?.allOrNull { (name, inside) -> WrittenTransform.function(name, Tokens.split(inside, comma = true)) }
        ?.let { wire("type" to wire("functions"), "list" to it) }

    // ── Shadows ──

    private fun shadows(text: String): JsonElement? = Tokens.split(text, comma = true).allOrNull { layer -> shadow(layer, blur = "blur")?.let(::JsonObject) }

    private fun shadow(text: String, blur: String): Map<String, JsonElement>? {
        val lengths = mutableListOf<JsonElement>()
        val out = linkedMapOf<String, JsonElement>()
        for (part in Tokens.split(text)) {
            val length = Tokens.length(part)
            if (part.lowercase() == "inset") out["inset"] = JsonPrimitive(true)
            else if (length != null) lengths += length
            else out["c"] = Tokens.color(part) ?: return null
        }
        if (lengths.size !in 2..4) return null
        listOf("x", "y", blur, "spread").zip(lengths).forEach { (key, length) -> out[key] = length }
        return out
    }

    // ── Tracks ──

    /** css-grid-1 §7.2. Names and a repeat as often as it fits stay text, as they do in px. */
    private fun tracks(text: String): JsonElement? =
        if ('[' in text || "auto-fi" in text.lowercase()) wire("expr" to wire(text)) else Tokens.split(text).allOrNull(::track)

    private fun track(part: String): JsonElement? = sized(part) ?: SideShare.readable(wire(part))?.let { wire("expr" to wire(it)) }

    /** As the converter writes it, or null: a share beside a length has no form of its own there and stays `expr`. */
    private fun sized(part: String): JsonElement? {
        Tokens.percent(part)?.let { return JsonPrimitive(it) }
        Tokens.length(part)?.let { return it }
        val lower = part.lowercase()
        if (lower == "auto" || lower == "min-content" || lower == "max-content") return wire(lower)
        if (lower.endsWith("fr")) return Tokens.number(lower.dropLast(2))?.let { wire("fr" to JsonPrimitive(it)) }
        val (name, inside) = Tokens.functions(part)?.first() ?: return null
        val parts = Tokens.split(inside, comma = true)
        return when {
            name == "fit-content" && parts.size == 1 -> track(parts[0])?.let { wire("fit" to it) }
            name == "minmax" && parts.size == 2 -> wire("min" to (track(parts[0]) ?: return null), "max" to (track(parts[1]) ?: return null))
            name == "repeat" && parts.size == 2 -> {
                val times = parts[0].toIntOrNull() ?: return null
                (tracks(parts[1]) as? JsonArray)?.let { wire("repeat" to JsonPrimitive(times), "tracks" to it) }
            }
            else -> null
        }
    }

    // ── Positions and pairs ──

    private val ACROSS = setOf("left", "right")
    private val DOWN = setOf("top", "bottom")
    private val PLACES = ACROSS + DOWN + "center"

    /** One or two components; with more an edge has what is off it (css-values-4 §9). */
    private fun objectPosition(text: String): JsonElement? {
        val parts = ArrayDeque(Tokens.split(text.lowercase()))
        if (parts.size <= 2) return pair(parts)
        val out = linkedMapOf<String, JsonElement>()
        while (parts.isNotEmpty()) {
            val word = parts.removeFirst().takeIf { it in PLACES } ?: return null
            val axis = if (word in ACROSS) "x" else if (word in DOWN) "y" else if ("x" !in out) "x" else "y"
            val off = parts.firstOrNull()?.let(Tokens::length)
            if (off != null) parts.removeFirst()
            out[axis] = if (off == null) wire("type" to wire("keyword"), "value" to wire(word.uppercase()))
                else wire("type" to wire("keyword-offset"), "keyword" to wire(word.uppercase()), "offset" to off)
        }
        return if (out.size == 2) JsonObject(out) else null
    }

    private fun transformOrigin(text: String): JsonElement? {
        val parts = Tokens.split(text.lowercase())
        if (parts.size > 3) return null
        val pair = pair(parts.take(2)) ?: return null
        return if (parts.size < 3) pair else JsonObject(pair + ("z" to (Tokens.length(parts[2]) ?: return null)))
    }

    private fun pair(parts: List<String>): JsonObject? {
        if (parts.size !in 1..2) return null
        fun component(part: String): JsonElement? =
            if (part in PLACES) wire("type" to wire("keyword"), "value" to wire(part.uppercase()))
            else Tokens.percent(part)?.let { wire("type" to wire("percentage"), "percentage" to JsonPrimitive(it)) } ?: Tokens.typedLength(part)
        return wire("x" to (component(parts[0]) ?: return null), "y" to (component(parts.getOrElse(1) { "center" }) ?: return null))
    }

    /** The offset properties name their words as types, and one value counts for both axes. */
    private fun anchor(text: String): JsonElement? {
        val parts = Tokens.split(text.lowercase())
        if (parts.size !in 1..2) return null
        fun component(part: String): JsonElement? =
            if (part in PLACES) wire("type" to wire(part))
            else Tokens.percent(part)?.let { wire("type" to wire("percentage"), "value" to JsonPrimitive(it)) } ?: Tokens.typedLength(part)
        return wire("type" to wire("position"), "x" to (component(parts[0]) ?: return null), "y" to (component(parts.last()) ?: return null))
    }

    /** `right 10px` of one axis, or a length alone. */
    private fun edgeOffset(text: String): JsonElement? {
        val parts = Tokens.split(text.lowercase())
        if (parts.size == 1) return Tokens.typedLength(text)
        if (parts.size != 2 || parts[0] !in ACROSS + DOWN) return null
        return Tokens.length(parts[1])?.let { wire("type" to wire("edge-offset"), "edge" to wire(parts[0].uppercase()), "offset" to it) }
    }

    private fun maskSize(text: String): JsonElement? {
        val sizes = Tokens.split(text.lowercase()).allOrNull { if (it == "auto") wire("type" to wire("auto")) else Tokens.typedLength(it) }
        return sizes?.takeIf { it.size in 1..2 }?.let { wire("width" to it.first(), "height" to it.last()) }
    }

    /** css-backgrounds-3 §2.9: `auto` is the side that is not there. */
    private fun backgroundSize(text: String): JsonElement? = Tokens.split(text.lowercase(), comma = true).allOrNull(::sizeOfLayer)

    private fun sizeOfLayer(layer: String): JsonElement? {
        val parts = Tokens.split(layer)
        if (parts.size == 1 && parts[0] in setOf("cover", "contain", "auto")) return wire(parts[0])
        if (parts.size !in 1..2) return null
        return JsonObject(listOf("w", "h").zip(parts).filter { it.second != "auto" }.associate { (key, part) ->
            key to (Tokens.percent(part)?.let { JsonPrimitive(it) } ?: Tokens.length(part) ?: return null)
        })
    }

    private fun translate(text: String): JsonElement? {
        val parts = Tokens.split(text)
        if (parts.size == 1 && Tokens.percent(text) == null) return Tokens.length(text)?.let { wire("type" to wire("length"), "length" to it) }
        return if (parts.size == 2) pair(parts)?.let { JsonObject(it + ("type" to wire("2d"))) } else null
    }

    private fun spacing(text: String): JsonElement? {
        val parts = Tokens.split(text).allOrNull(Tokens::length) ?: return null
        return when (parts.size) {
            1 -> JsonObject(parts[0] as JsonObject + ("type" to wire("single")))
            2 -> wire("type" to wire("two-values"), "horizontal" to parts[0], "vertical" to parts[1])
            else -> null
        }
    }

    /** Between letters or words: the pixels stand twice. */
    private fun letters(text: String): JsonElement? = Tokens.pixels(text)?.let { LengthText.value(it) }?.let { wire("px" to it, "original" to wire("type" to wire("length"), "px" to it)) }

    private fun borderSides(text: String): JsonElement? {
        val parts = Tokens.split(text)
        if (parts.size == 1) return Tokens.typedLength(text)
        return Tokens.sides(parts)?.let { JsonObject(mapOf("type" to wire("multi")) + it) }
    }

    private fun radius(text: String): JsonElement? {
        val parts = Tokens.split(text).allOrNull(Tokens::length) ?: return null
        return when (parts.size) {
            1 -> parts[0]
            2 -> wire("horizontal" to parts[0], "vertical" to parts[1])
            else -> null
        }
    }

    private const val DASH_VALUE = "app.irmodels.properties.svg.StrokeDasharrayProperty.DasharrayValue."

    /** Numbers and shares among the lengths have no typed form: the text with its pixels. */
    private fun dashes(text: String): JsonElement =
        Tokens.split(text.replace(',', ' ')).allOrNull { part -> Tokens.pixels(part)?.let { wire("px" to LengthText.value(it)) } }
            ?.let { wire("type" to wire(DASH_VALUE + "Lengths"), "list" to it) }
            ?: wire("type" to wire(DASH_VALUE + "Mixed"), "raw" to wire(text))

    private fun rangeEdge(text: String): JsonElement = Tokens.percent(text)?.let { JsonPrimitive(it) } ?: Tokens.length(text) ?: wire(text)

    private fun range(text: String): JsonElement? {
        val parts = Tokens.split(text)
        return when (parts.size) {
            1 -> wire("start" to rangeEdge(parts[0]), "end" to JsonNull)
            2 -> wire("start" to rangeEdge(parts[0]), "end" to rangeEdge(parts[1]))
            4 -> wire("start" to wire("${parts[0]} ${parts[1]}"), "end" to wire("${parts[2]} ${parts[3]}"))
            else -> null
        }
    }
}
