package com.styleconverter.runtime.widgets

// Wave 58 (lane L6) — a drop-down with `appearance: none`.
//
// css-ui-4 §7: `none` takes the native look away, not the element's nature: a
// drop-down still shows ONE option, the selected one, in the browser's own 1 px
// frame, and it is as long as its longest option. UAWidgetsResolve steps aside
// for `none`, and the options were then drawn as plain inline text:
// css-writing-modes/forms/select-appearance-none-vertical-* read "Option 1Option
// 2…Option 5" without a frame.
//
// The other options leave the tree; their length is read from the table the
// painted controls use (UAControlFontMetrics), because the browser sets a control
// in its own face. The declarations are those Chrome computes for such a <select>;
// what the author declares wins, but an own font or size is not modelled.
//
// SwiftUI twin: StyleEngine/widgets/DevolvedSelect.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRAttrs
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.math.ceil

object DevolvedSelect {

    /** [select] as the framed box with one visible option, or the same instance. */
    fun resolve(select: IRComponent): IRComponent {
        if (select._tag?.lowercase() != "select") return select
        if (UAWidgetsResolve.appearanceIsNative(select.properties)) return select
        if (isList(select.attrs)) {
            PropertyTracker.markUnhandled("Appearance:none on a select that shows several rows")
            return select
        }
        val options = select.children.orEmpty()
        // Groups and anything unknown keep their old rendering; so does a box already rewritten.
        if (options.isEmpty() || options.any { it._tag?.lowercase() != "option" || it.declares("Display") }) return select
        if (hasOwnFontOrSize(select)) {
            PropertyTracker.markUnhandled("Appearance:none on a select with its own font or size")
            return select
        }
        val shown = options.firstOrNull { it.attrs?.selected == true } ?: options.first()
        val longest = options.maxOf { UAControlFontMetrics.advance(it._text.orEmpty().trim(), UAControlFontMetrics.CONTROL_FONT_PX) }
        val mode = ValueExtractors.extractKeyword(select.properties.lastOrNull { it.type == "WritingMode" }?.data)
        val vertical = mode != null && !mode.uppercase().startsWith("HORIZONTAL")
        // Whole px, as Chrome sizes a control: 51 x 15 for "Option 4".
        val along = length(ceil(longest).toDouble())
        val sizes = listOf(
            IRProperty("BoxSizing", JsonPrimitive("CONTENT_BOX")),
            IRProperty(if (vertical) "Height" else "Width", along),
            IRProperty(if (vertical) "Width" else "Height", length(LINE_PX)))
        return select.copy(
            properties = UA.filterNot { select.declares(it.type) } + sizes + select.properties,
            children = listOf(shown.copy(properties = shown.properties + BLOCK)),
        )
    }

    internal fun hasOwnFontOrSize(select: IRComponent): Boolean = select.properties.any { it.type in UNMODELLED }

    /** HTML §4.10.7: with `multiple`, or a display size above 1, the element is a list box, which shows several rows. */
    internal fun isList(attrs: IRAttrs?): Boolean =
        attrs?.multiple == true || (attrs?.size?.let(::displaySize) ?: 1) > 1

    /** HTML §2.3.4.2 on `size`: leading spaces, a sign, digits, and whatever follows; null when it is no number. */
    private fun displaySize(size: String): Int? =
        Regex("^[ \\t\\n\\u000C\\r]*\\+?([0-9]+)").find(size)?.let { it.groupValues[1].toIntOrNull() ?: Int.MAX_VALUE }

    internal fun IRComponent.declares(type: String) = properties.any { it.type == type }

    internal fun length(px: Double): JsonElement = buildJsonObject { put("type", "length"); put("px", px) }

    internal fun gray(c: Double): JsonElement = buildJsonObject {
        putJsonObject("srgb") { put("r", c); put("g", c); put("b", c) }
    }

    /** The control face's line: ascent 12 and descent 3 at 13.3333 px. */
    internal const val LINE_PX = 15.0

    private val UNMODELLED = setOf("FontSize", "FontFamily", "LineHeight", "BoxSizing", "Width", "Height",
        "InlineSize", "BlockSize", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight")

    private val BLOCK = IRProperty("Display", JsonPrimitive("BLOCK"))

    /** What Chrome computes for a control with `appearance: none` where nothing is declared; the frame is the caller's. */
    internal val CONTROL: List<IRProperty> = listOf(
        IRProperty("Display", JsonPrimitive("INLINE_BLOCK")),
        // Controls do not inherit the font: `font: 13.3333px Arial`.
        IRProperty("FontFamily", JsonArray(listOf(JsonPrimitive("Arial")))),
        IRProperty("FontSize", JsonObject(mapOf("px" to JsonPrimitive(13.3333)))),
        IRProperty("LineHeight", JsonObject(mapOf("original" to length(LINE_PX)))),
        IRProperty("Color", gray(0.0)),
        IRProperty("BackgroundColor", gray(1.0)),
    )

    /** A frame of [px] on all sides; [color] by physical side. */
    internal fun frame(px: Double, color: (String) -> Double): List<IRProperty> =
        listOf("Top", "Right", "Bottom", "Left").flatMap { side ->
            listOf(
                IRProperty("Border${side}Width", JsonObject(mapOf("px" to JsonPrimitive(px)))),
                IRProperty("Border${side}Style", JsonPrimitive("SOLID")),
                IRProperty("Border${side}Color", gray(color(side) / 255)),
            )
        }

    private val UA = CONTROL + frame(1.0) { 118.0 }
}
