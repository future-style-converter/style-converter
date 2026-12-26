package com.styleconverter.runtime.widgets

// Wave 57 lane L2 (U5) — which text a text field shows, and in which ink: its
// value, or, while the value is empty, its placeholder (HTML §4.10.5.3.10).
// The `::placeholder` colours arrive in `meta.attrs` as CSS colour tokens,
// and only where the page changed them (schema/spec/04-metadata-fields.md).
// Swift twin: UAPlaceholder.swift — change both together.

import androidx.compose.ui.graphics.toArgb
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRAttrs
import com.styleconverter.runtime.core.variables.CssVariableResolver

object UAPlaceholder {

    /** Chromium's `::placeholder { color: darkGray }` — #757575 in the light
     *  scheme, read from `getComputedStyle(input, '::placeholder')`. */
    const val INK = 0xFF757575L

    /** Text, ink, and the optional fill behind the text line. */
    data class Shown(val text: String, val ink: Long, val band: Long?)

    /** What the field with these attributes shows. */
    fun shown(attrs: IRAttrs?): Shown {
        // A typed value hides the whole pseudo-element, its background too.
        val value = attrs?.value.orEmpty()
        if (value.isNotEmpty()) return Shown(value, UAWidgetsGeometry.BLACK, null)
        // No hint: an empty label, as before this file existed.
        val hint = attrs?.placeholder.orEmpty()
        if (hint.isEmpty()) return Shown("", UAWidgetsGeometry.BLACK, null)
        return Shown(
            hint,
            argb(attrs?.placeholderColor, "placeholderColor") ?: INK,
            argb(attrs?.placeholderBackground, "placeholderBackground"),
        )
    }

    /** CSS colour token → packed ARGB; an unreadable one is recorded (no
     *  silent fallthrough) and the browser's own colour stands. */
    private fun argb(token: String?, key: String): Long? {
        if (token == null) return null // absent key: the page changed nothing
        // The runtime's full CSS colour parser, the one DecorationWire uses.
        val color = CssVariableResolver.parseColorValue(token)
        if (color == null) {
            PropertyTracker.markUnhandled("Placeholder(meta.attrs $key='$token')")
            return null
        }
        return color.toArgb().toLong() and 0xFFFFFFFFL
    }
}
