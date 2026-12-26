package com.styleconverter.runtime.typography.inline

// `text-decoration-line: spelling-error | grammar-error` (css-text-decor-4
// §2.1) on a member of an inline run: the user agent's own wavy or dotted
// marker under one word. The converter has no typed value for the two
// keywords, so they arrive as Generic{propertyName, rawValue}.
//
// The word stays in its line and hands the marker over as a decoration line
// of its own (wave 58), drawn with the paragraph's other lines
// (css-text-decor/text-decoration-line-grammar-error-color-001 and the
// spelling twin). Twin: ErrorMarkerLine.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.DecorationColorOps
import com.styleconverter.runtime.typography.DecorationExtent
import com.styleconverter.runtime.typography.DecorationLength
import com.styleconverter.runtime.typography.DecorationOps
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object ErrorMarkerLine {

    /** The two keywords with Chrome 155's colours for them; every other raw
     *  value keeps refusing the fold. */
    private val COLORS = mapOf(
        "spelling-error" to DecorationColorOps.Rgba(1f, 108f / 255, 100f / 255, 1f),
        "grammar-error" to DecorationColorOps.Rgba(83f / 255, 195f / 255, 101f / 255, 1f),
    )

    /** The marker keyword this member declares, or null. */
    fun of(properties: List<IRProperty>): String? = properties.firstNotNullOfOrNull(::keyword)

    /**
     * True for the declarations the marker makes inert: itself (it becomes a
     * line of its own, [lines]), and `text-decoration-color` — the marker's colour belongs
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
        return text("rawValue")?.takeIf { it in COLORS }
    }

    /** The marker as a line of the box [extent]; none without a marker. Colour,
     *  thickness and place are the browser's own, whatever the author says. */
    fun lines(properties: List<IRProperty>, extent: DecorationExtent): List<DecorationColorOps.DecorationLine> {
        val color = of(properties)?.let(COLORS::get) ?: return emptyList()
        val own = extent.copy(
            style = DecorationOps.LineStyle.ERROR_MARKER,
            // 2 px high, 1 px under the baseline.
            thickness = DecorationLength(px = 2f), underlineOffset = DecorationLength.AUTO,
        )
        return listOf(DecorationColorOps.DecorationLine(DecorationColorOps.LineKind.UNDERLINE, color, own))
    }
}
