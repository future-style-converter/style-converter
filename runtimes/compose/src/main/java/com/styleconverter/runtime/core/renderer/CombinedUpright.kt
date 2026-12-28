package com.styleconverter.runtime.core.renderer

// Wave 60, round 8 (lane android): css-writing-modes-4 §9.1 `text-combine-upright: all` — a few letters of a vertical
// line, the day of a date, stand side by side in the square of one ideograph. The square is one box of the line
// (VerticalBoxLine): 1em long, its letters pressed together when they are wider. The ideographs around it stand upright.
// Twin: Renderer/CombinedUpright.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.ChUnitMetrics
import com.styleconverter.runtime.typography.TypographyExtractor
import com.styleconverter.runtime.typography.inline.ClampReads
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object CombinedUpright {

    private const val TYPE = "TextCombineUpright"

    /** A member of a line whose text is one square. */
    fun isMember(c: IRComponent): Boolean = c.children.isNullOrEmpty() && !c._text.isNullOrBlank() &&
        c._text.trim().length <= 4 && c.pseudos == null &&
        c.properties.lastOrNull { it.type == TYPE }?.data.let { data -> // {"type":"all"} on the wire
            ((data as? JsonObject)?.get("type") as? JsonPrimitive)?.content ?: ValueExtractors.extractKeyword(data) }?.lowercase() == "all"

    /** [c] as a box of the line; [line]: the properties of the paragraph around it. */
    fun square(c: IRComponent, line: List<IRProperty>): IRComponent {
        val used = line.filter { l -> c.properties.none { it.type == l.type } } + c.properties
        val em = ClampReads.fontPx(used, 16f) ?: 16f
        val family = TypographyExtractor.extractTypographyConfig(used.map { it.type to it.data }).fontFamily
        val digit = runCatching { ChUnitMetrics.measure(family, em) }.getOrNull() ?: (em / 2)
        fun word(type: String, value: String) = IRProperty(type, JsonPrimitive(value))
        fun length(type: String, px: Float) = IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(px))))
        val press = press(c._text.orEmpty().trim().length, digit, em)
        val narrow = if (press == 1f) emptyList() else listOf(IRProperty("Transform", JsonObject(mapOf("type" to JsonPrimitive("functions"),
            "list" to JsonArray(listOf(JsonObject(mapOf("fn" to JsonPrimitive("scale"), "x" to JsonPrimitive(press), "y" to JsonPrimitive(1)))))))))
        return c.copy(_text = c._text?.trim(), runs = null, properties = c.properties.filter { it.type != TYPE && it.type != "Display" } +
            listOf(word("Display", "INLINE_BLOCK"), word("WritingMode", "HORIZONTAL_TB"), word("WhiteSpace", "NOWRAP"),
                length("LineHeight", em), length("Height", em)) + narrow)
    }

    /** How much [letters] of a [digit]'s width are pressed to fit the square of [em]; 1 when they do. */
    fun press(letters: Int, digit: Float, em: Float): Float = (em / (letters * digit)).coerceAtMost(1f)
}
