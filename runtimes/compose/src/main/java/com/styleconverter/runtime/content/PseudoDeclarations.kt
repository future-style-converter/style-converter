package com.styleconverter.runtime.content

// ── Wave 60, round 3 — the declarations of a generated box, typed ────────
//
// `pseudos.before.properties` holds the author's text ("0 6px", "1px solid #888"), and
// the runtime has no CSS parser. Here each declaration that ordinary pages put on
// `::before` / `::after` becomes the wire form the ordinary extractors read, shorthands
// included, so the box can be drawn like any other element.
//
// css-syntax-3 §2.2: a declaration that is not understood is dropped ALONE; the box, its
// text and its other declarations stay. The drop is logged under
// `PseudoDeclaration::<name>`, the same key on both natives.
//
// Twin: StyleEngine/content/PseudoDeclarations.swift on SwiftUI.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRLog
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.CssVariableResolver
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PseudoDeclarations {

    private val SIDES = listOf("Top", "Right", "Bottom", "Left")
    private val CORNERS = listOf("BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius")
    private val STYLES = setOf("none", "hidden", "solid", "dashed", "dotted", "double", "groove", "ridge", "inset", "outset")
    private val WIDTHS = mapOf("thin" to 1.0, "medium" to 3.0, "thick" to 5.0)

    /** Read elsewhere, or without effect on what is drawn. */
    private val SKIPPED = setOf(
        "content", "display", "float", "counter-increment", "counter-reset", "counter-set", "cursor", "pointer-events", "clear",
        "transition", "animation", "will-change", "user-select", "speak", "speak-as",
        "overflow-wrap", "word-break", "-webkit-font-smoothing", "-moz-osx-font-smoothing")

    /** Keyword properties: CSS name to wire type. */
    private val KEYWORDS = mapOf(
        "text-align" to "TextAlign", "text-transform" to "TextTransform", "white-space" to "WhiteSpace",
        "visibility" to "Visibility", "position" to "Position", "align-self" to "AlignSelf",
        "align-items" to "AlignItems", "justify-content" to "JustifyContent",
        "justify-items" to "JustifyItems", "align-content" to "AlignContent", "flex-direction" to "FlexDirection")

    private val INSETS = setOf("top", "right", "bottom", "left")

    /** Lengths that become one property of the same name. */
    private val LENGTHS = mapOf(
        "width" to "Width", "height" to "Height", "min-width" to "MinWidth", "min-height" to "MinHeight",
        "max-width" to "MaxWidth", "max-height" to "MaxHeight", "top" to "Top", "right" to "Right",
        "bottom" to "Bottom", "left" to "Left")

    /** Everything of [declarations] that is understood, in the wire's order. */
    fun typed(declarations: JsonObject, role: String, all: JsonObject = declarations): List<IRProperty> = declarations.flatMap { (key, value) ->
        val name = key.trim().lowercase()
        if (name in SKIPPED) return@flatMap emptyList()
        val raw = (value as? JsonPrimitive)?.contentOrNull?.replace("!important", "")?.trim()
        raw?.let { one(name, it, all) } ?: emptyList<IRProperty>().also {
            PropertyTracker.markUnhandled("PseudoDeclaration::$name")
            IRLog.warn("PseudoDeclarations", "::$role '$name: ${raw?.take(80)}' is not understood, it is dropped alone")
        }
    }

    /** One declaration, or null when it is not understood. */
    fun one(name: String, raw: String, all: JsonObject): List<IRProperty>? {
        val value = raw.lowercase()
        LENGTHS[name]?.let { type ->
            return if (value == "auto" || value == "none") emptyList()
                else length(value)?.let { listOf(IRProperty(type, if (name in INSETS) edge(it) else sized(it))) }
        }
        KEYWORDS[name]?.let { return keyword(it, value) }
        return when (name) {
            "color", "font-size", "font-family" -> when (val c = PseudoStyledDeclarations.convert(name, raw)) {
                is PseudoStyledDeclarations.Conversion.Typed -> listOf(c.property)
                PseudoStyledDeclarations.Conversion.Inert -> emptyList()
                else -> if (name == "color") color(raw)?.let { listOf(IRProperty("Color", it)) } else null
            }
            "background", "background-color", "background-image" -> PseudoBackground.typed(raw, ::color) ?: color(raw)?.let { listOf(IRProperty("BackgroundColor", it)) }
                ?: if (value == "none" || value == "transparent") emptyList() else null
            "margin", "padding" -> sides(value)?.let { four ->
                SIDES.mapIndexed { i, side -> IRProperty(if (name == "margin") "Margin$side" else "Padding$side", four[i]) } }
            "margin-top", "margin-right", "margin-bottom", "margin-left",
            "padding-top", "padding-right", "padding-bottom", "padding-left" ->
                if (value == "auto") listOf(IRProperty(camel(name), JsonPrimitive("auto"))) else length(value)?.let { listOf(IRProperty(camel(name), edge(it))) }
            "border" -> border(raw)?.let { b -> SIDES.flatMap { b(it) } }
            "border-top", "border-right", "border-bottom", "border-left" -> border(raw)?.invoke(camel(name).removePrefix("Border"))
            "border-top-color", "border-right-color", "border-bottom-color", "border-left-color" ->
                color(raw)?.let { listOf(IRProperty(camel(name), it)) }
            "border-top-width", "border-right-width", "border-bottom-width", "border-left-width" ->
                (length(value) ?: WIDTHS[value]?.let(::px))?.let { listOf(IRProperty(camel(name), it)) }
            "border-top-style", "border-right-style", "border-bottom-style", "border-left-style" ->
                if (value in STYLES) listOf(IRProperty(camel(name), JsonPrimitive(value.uppercase()))) else null
            // One to four of them, as with the widths (css-backgrounds-3 §3.1): an arrow is `#222 transparent transparent`.
            "border-color" -> four(parts(raw).map { color(it) ?: return null })?.let { c -> SIDES.mapIndexed { i, s -> IRProperty("Border${s}Color", c[i]) } }
            "border-width" -> sides(value)?.let { four -> SIDES.mapIndexed { i, s -> IRProperty("Border${s}Width", four[i]) } }
            "border-style" -> four(parts(value).map { w -> w.takeIf { it in STYLES } ?: return null })?.let { w -> SIDES.mapIndexed { i, s -> IRProperty("Border${s}Style", JsonPrimitive(w[i].uppercase())) } }
            "vertical-align" -> length(value)?.let { listOf(IRProperty("VerticalAlign", sized(it))) }
                ?: word(value)?.let { listOf(IRProperty("VerticalAlign", JsonObject(mapOf("type" to JsonPrimitive("keyword"), "value" to it)))) }
            "letter-spacing" -> if (value == "normal") emptyList() else length(value)?.let { listOf(IRProperty("LetterSpacing", it)) }
            "font-style" -> if (value in setOf("normal", "italic", "oblique")) listOf(IRProperty("FontStyle", JsonPrimitive(value))) else null
            "font-weight" -> (value.toIntOrNull() ?: mapOf("normal" to 400, "bold" to 700, "bolder" to 700, "lighter" to 300)[value])
                ?.let { listOf(IRProperty("FontWeight", JsonPrimitive(it))) }
            "line-height" -> value.toDoubleOrNull()?.let { listOf(IRProperty("LineHeight", JsonObject(mapOf("multiplier" to JsonPrimitive(it))))) }
                ?: if (value == "normal") listOf(IRProperty("LineHeight", JsonObject(mapOf("multiplier" to JsonPrimitive(1.2), "original" to JsonPrimitive("normal")))))
                else PseudoBoxStyle.typed(name, raw, all)
            "clip-path", "-webkit-clip-path" -> if (value == "none") emptyList() else PseudoClip.shape(raw)?.let { listOf(IRProperty("ClipPath", it)) }
            "opacity" -> value.toDoubleOrNull()?.let { listOf(IRProperty("Opacity", JsonObject(mapOf("alpha" to JsonPrimitive(it))))) }
            "text-decoration", "text-decoration-line" -> if (value == "none") emptyList()
                else if (value == "underline" || value == "line-through" || value == "overline")
                    listOf(IRProperty("TextDecorationLine", JsonArray(listOf(JsonPrimitive(value.uppercase().replace('-', '_')))))) else null
            // css-align-3 §6.3, §5.4: the block axis first, one word for both.
            "place-items", "place-content" -> value.split(Regex("\\s+")).mapNotNull(::word).takeIf { it.size in 1..2 }?.let { w ->
                val kind = camel(name).removePrefix("Place")
                listOf(IRProperty("Align$kind", w[0]), IRProperty("Justify$kind", w.last())) }
            "border-radius" -> corner(value)?.let { r -> CORNERS.map { IRProperty(it, r) } }
            "box-shadow" -> shadow(raw)?.let(::listOf)
            "transform" -> functions(value)?.let(::listOf) ?: ownShift(value, all)?.let(::listOf) ?: PseudoBoxStyle.typed(name, raw, all)
            "flex" -> value.toDoubleOrNull()?.let { listOf(grow(it), IRProperty("FlexBasis", px(0.0))) }
            "order" -> value.toIntOrNull()?.let { listOf(IRProperty("Order", JsonPrimitive(it))) }
            "flex-grow" -> value.toDoubleOrNull()?.let { listOf(grow(it)) }
            else -> PseudoBoxStyle.typed(name, raw, all)
        }
    }

    /** One radius for all corners; a percentage stays one, the corner reader takes it. */
    private fun corner(value: String): JsonElement? {
        val percent = value.takeIf { it.endsWith("%") }?.dropLast(1)?.toDoubleOrNull() ?: return length(value)
        return JsonObject(mapOf("original" to JsonObject(mapOf("v" to JsonPrimitive(percent), "u" to JsonPrimitive("PERCENT")))))
    }

    /** One shadow: two to four lengths and a colour (css-backgrounds-3 §6.1); no `inset`, no list. */
    private fun shadow(raw: String): IRProperty? {
        val parts = parts(raw)
        val ink = parts.mapNotNull(::color).singleOrNull() ?: return null
        val lengths = parts.mapNotNull { length(it.lowercase()) }
        if (lengths.size !in 2..4 || lengths.size + 1 != parts.size) return null
        val names = listOf("x", "y", "blur", "spread")
        return IRProperty("BoxShadow", JsonArray(listOf(JsonObject(
            names.zip(lengths).toMap() + (if (lengths.size < 3) mapOf("blur" to px(0.0)) else emptyMap()) + ("c" to ink)))))
    }

    /** `rotate(45deg)`, the drawn arrow; the shifts are read by PseudoBoxStyle. */
    private fun functions(value: String): IRProperty? {
        val deg = Regex("rotate\\((-?[0-9.]+)deg\\)").matchEntire(value)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        val turn = JsonObject(mapOf("fn" to JsonPrimitive("rotate"), "a" to JsonObject(mapOf("deg" to JsonPrimitive(deg)))))
        return IRProperty("Transform", JsonObject(mapOf("type" to JsonPrimitive("functions"), "list" to JsonArray(listOf(turn)))))
    }

    /** `translate(-50%, -50%)` counts from the box itself, whose size stands beside it (css-transforms-1 §8). */
    private fun ownShift(value: String, all: JsonObject): IRProperty? {
        val name = value.substringBefore('(')
        val parts = value.substringAfter('(').removeSuffix(")").split(',').map { it.trim() }
        if (name !in setOf("translate", "translatex", "translatey") || parts.none { it.endsWith("%") }) return null
        fun px(part: String, side: String): Double? {
            val share = part.takeIf { it.endsWith("%") }?.dropLast(1)?.toDoubleOrNull()
                ?: return (length(part) as? JsonObject)?.get("px")?.let { (it as JsonPrimitive).content.toDouble() }
            val size = (all[side] as? JsonPrimitive)?.contentOrNull?.trim()?.removeSuffix("px")?.toDoubleOrNull() ?: return null
            return size * share / 100
        }
        val x = if (name == "translatey") 0.0 else px(parts[0], "width") ?: return null
        val y = if (name == "translatex") 0.0 else (parts.getOrNull(if (name == "translatey") 0 else 1) ?: "0").let { px(it, "height") } ?: return null
        return IRProperty("Translate", JsonObject(mapOf("type" to JsonPrimitive("2d"), "x" to px(x), "y" to px(y))))
    }

    /** The parts of a value; blanks inside `rgba(0, 0, 0, .2)` do not part them. */
    internal fun parts(raw: String): List<String> = Regex("[^\\s(]+(\\([^)]*\\))?").findAll(raw).map { it.value }.toList()

    private fun camel(name: String) = name.split('-').joinToString("") { it.replaceFirstChar(Char::uppercase) }

    private fun px(v: Double): JsonElement = JsonObject(mapOf("px" to JsonPrimitive(v)))

    private fun word(value: String): JsonElement? =
        value.takeIf { v -> v.isNotEmpty() && v.all { it in 'a'..'z' || it == '-' } }?.let { JsonPrimitive(it.uppercase().replace('-', '_')) }

    private fun keyword(type: String, value: String): List<IRProperty>? = word(value)?.let { listOf(IRProperty(type, it)) }

    private fun grow(v: Double) = IRProperty("FlexGrow",
        JsonObject(mapOf("value" to JsonObject(mapOf("value" to JsonPrimitive(v))), "normalizedValue" to JsonPrimitive(v))))

    /** `Width` and its kin carry a type beside the value. */
    private fun sized(length: JsonElement): JsonElement {
        val o = length as JsonObject
        return if ("type" in o) o else JsonObject(mapOf("type" to JsonPrimitive("length")) + o)
    }

    /** Insets, margins and paddings: the wire writes a percentage as the bare number. */
    private fun edge(length: JsonElement): JsonElement =
        (length as JsonObject).let { if (it["type"] == JsonPrimitive("percentage")) it.getValue("value") else it }

    /** px and the other absolute units, em and rem (ComputedLengths gives those their pixels), %. */
    fun length(value: String): JsonElement? {
        val v = value.trim()
        if (v == "0") return px(0.0)
        val number = v.takeWhile { it.isDigit() || it == '.' || it == '-' || it == '+' }
        val n = number.toDoubleOrNull() ?: return null
        return when (val unit = v.substring(number.length)) {
            "px" -> px(n)
            "pt" -> px(n * 4 / 3)
            "em", "rem" -> JsonObject(mapOf("original" to JsonObject(mapOf("v" to JsonPrimitive(n), "u" to JsonPrimitive(unit.uppercase())))))
            "%" -> JsonObject(mapOf("type" to JsonPrimitive("percentage"), "value" to JsonPrimitive(n)))
            else -> null
        }
    }

    /** One to four lengths as top, right, bottom, left (CSS 2.1 §8.3). */
    private fun sides(value: String): List<JsonElement>? {
        return four(value.split(Regex("\\s+")))?.map { if (it == "auto") JsonPrimitive("auto") else edge(length(it) ?: return null) }
    }

    private fun <T> four(parts: List<T>): List<T>? {
        if (parts.size !in 1..4) return null
        val right = parts.getOrElse(1) { parts[0] }
        return listOf(parts[0], right, parts.getOrElse(2) { parts[0] }, parts.getOrElse(3) { right })
    }

    /** `1px solid #888` in any order, as the longhands of one side (css-backgrounds-3 §3.4). */
    private fun border(raw: String): ((String) -> List<IRProperty>)? {
        var width: JsonElement = px(3.0)
        var style: String? = null
        var ink: JsonElement? = null
        for (part in parts(raw)) {
            val low = part.lowercase()
            val w = length(low) ?: WIDTHS[low]?.let(::px)
            when {
                w != null -> width = w
                low in STYLES -> style = low.uppercase()
                else -> ink = color(part) ?: return null
            }
        }
        val s = style ?: "NONE"
        return { side ->
            listOf(IRProperty("Border${side}Width", if (s == "NONE") px(0.0) else width), IRProperty("Border${side}Style", JsonPrimitive(s))) +
                listOfNotNull(ink?.let { IRProperty("Border${side}Color", it) })
        }
    }

    private fun color(raw: String): JsonElement? {
        val t = raw.trim()
        val c = ValueExtractors.parseCssColorLiteral(t) ?: CssVariableResolver.parseColorValue(t)
            ?: return if (t.lowercase() == "transparent") rgba(0f, 0f, 0f, 0f, t) else null
        return rgba(c.red, c.green, c.blue, c.alpha, t)
    }

    private fun rgba(r: Float, g: Float, b: Float, a: Float, written: String): JsonElement = JsonObject(mapOf(
        "srgb" to JsonObject(mapOf("r" to JsonPrimitive(r.toDouble()), "g" to JsonPrimitive(g.toDouble()),
            "b" to JsonPrimitive(b.toDouble()), "a" to JsonPrimitive(a.toDouble()))),
        "original" to JsonPrimitive(written)))
}
