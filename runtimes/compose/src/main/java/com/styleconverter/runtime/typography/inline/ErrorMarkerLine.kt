package com.styleconverter.runtime.typography.inline

// `text-decoration-line: spelling-error | grammar-error` (css-text-decor-4
// §2.1) on a member of an inline run: the user agent's own wavy or dotted
// marker under one word. The converter has no typed value for the two
// keywords, so they arrive as Generic{propertyName, rawValue}.
//
// No per-range span API draws that marker, so it is a STATED loss — named in
// the fold's log — and not a reason to refuse the fold: refusing stacks
// "The", "quikc" and "brown fox." as three blocks, far worse than one line
// without its marker (css-text-decor/text-decoration-line-grammar-error-
// color-001 and the spelling twin). Twin: ErrorMarkerLine.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object ErrorMarkerLine {

    /** The two keywords; every other raw value keeps refusing the fold. */
    private val KEYWORDS = setOf("spelling-error", "grammar-error")

    /** The marker keyword this member declares, or null. */
    fun of(properties: List<IRProperty>): String? = properties.firstNotNullOfOrNull(::keyword)

    /**
     * True for the declarations the marker makes inert: itself (it becomes the
     * stated loss), and `text-decoration-color` — the marker's colour belongs
     * to the user agent, which is the very assertion of the two tests above.
     * Ask only when [of] answered: without a marker the colour is real.
     */
    fun owns(prop: IRProperty): Boolean = keyword(prop) != null || prop.type == "TextDecorationColor"

    /** Read one property; anything but the two Generic shapes is null. */
    private fun keyword(prop: IRProperty): String? {
        if (prop.type != "Generic") return null
        val data = prop.data as? JsonObject ?: return null
        fun text(key: String) = (data[key] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
        if (text("propertyName") != "text-decoration-line") return null
        return text("rawValue")?.takeIf { it in KEYWORDS }
    }
}
