package com.styleconverter.runtime.widgets

// Wave 58 (lane L6) — a one-line text field with `appearance: none`.
//
// Like the drop-down of DevolvedSelect it loses the native look only (css-ui-4
// §7): the sunken 2 px frame, the padding, the white ground and the control font
// are plain declarations of the browser's sheet and stay. UAWidgetsResolve steps
// aside for `none`, and css-writing-modes/forms/number-input-vertical-overflow
// had no box at all on this runtime.
//
// The numbers are Chrome's: padding 1 px across the line and 2 px along it, a
// 15 px line, 145 px along it (20 letters) where no size is declared.
//
// SwiftUI twin: StyleEngine/widgets/DevolvedTextField.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.widgets.DevolvedSelect.declares
import kotlinx.serialization.json.JsonPrimitive

object DevolvedTextField {

    /** The input types that are one line of text; null is the default, `text`. */
    private val TYPES = setOf(null, "", "text", "search", "number", "email", "tel", "url", "password")

    /** Chrome paints `inset` in two grays: the sides in the shade, and the lit ones. */
    private const val SHADE = 33.0
    private const val LIGHT = 202.0

    private const val LENGTH_PX = 145.0

    /** The letters the field shows. A password shows a dot for each letter, as in UAControlStretch.fieldText. */
    private fun shown(input: IRComponent): String? {
        val value = input.attrs?.value?.takeIf { it.isNotEmpty() } ?: return input._text
        return if (input.attrs.type?.lowercase() == "password") "\u2022".repeat(value.length) else value
    }

    /** The browser's font is the only one this file knows; StyledControl has the others. */
    internal fun ownFont(input: IRComponent): Boolean = listOf("FontSize", "FontFamily", "LineHeight").any { input.declares(it) }

    /** [input] as the framed box with its value, or the same instance. */
    fun resolve(input: IRComponent): IRComponent {
        if (input._tag?.lowercase() != "input" || input.attrs?.type?.lowercase() !in TYPES) return input
        if (UAWidgetsResolve.appearanceIsNative(input.properties)) return input
        if (input.declares("Display")) return input                             // done before, or the author's own box
        if (input.attrs?.size != null || ownFont(input)) {
            PropertyTracker.markUnhandled("Appearance:none on a text field with its own font or size attribute")
            return input
        }
        val mode = ValueExtractors.extractKeyword(input.properties.lastOrNull { it.type == "WritingMode" }?.data)
        val vertical = mode != null && !mode.uppercase().startsWith("HORIZONTAL")
        val (along, across) = if (vertical) "Height" to "Width" else "Width" to "Height"
        // The flow-relative sizes by their physical names, so that both can be asked for at once.
        val own = input.properties.map {
            when (it.type) { "InlineSize" -> it.copy(type = along); "BlockSize" -> it.copy(type = across); else -> it }
        }
        val padding = listOf("Top", "Right", "Bottom", "Left").map { side ->
            val isAlong = (side == "Top" || side == "Bottom") == vertical
            IRProperty("Padding$side", DevolvedSelect.length(if (isAlong) 2.0 else 1.0))
        }
        val ua = DevolvedSelect.CONTROL + padding +
            DevolvedSelect.frame(2.0) { if (it == "Top" || it == "Left") SHADE else LIGHT } + listOf(
                IRProperty(along, DevolvedSelect.length(LENGTH_PX)),
                IRProperty(across, DevolvedSelect.length(DevolvedSelect.LINE_PX)),
                // One line, cut at the edge of the field.
                IRProperty("WhiteSpace", JsonPrimitive("PRE")),
                IRProperty("OverflowX", JsonPrimitive("HIDDEN")),
                IRProperty("OverflowY", JsonPrimitive("HIDDEN")),
            )
        return input.copy(
            properties = ua.filterNot { u -> own.any { it.type == u.type } } + own,
            _text = shown(input),
        )
    }
}
