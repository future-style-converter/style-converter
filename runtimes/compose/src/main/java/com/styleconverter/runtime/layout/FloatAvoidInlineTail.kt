package com.styleconverter.runtime.layout

// Wave 58 (lane L8, U1) — FloatAvoidPlan's fifth arm: ONE left float, then ONE
// inline box of text that cannot break. Twin of SwiftUI StyleEngine/layout/
// FloatAvoidInlineTail.swift.
//
// CSS 2.1 §9.5: "the current and subsequent line boxes created next to the
// float are shortened as necessary to make room for the margin box of the
// float". The first line of the container therefore starts at the right edge of
// a left float. css-pseudo/first-letter-001 is that page: a floated first
// letter, then a white `<span>&nbsp;</span>` that must cover the red beside it.
// Natively the span was stacked BELOW the float, like a block.
//
// Why "cannot break": a line that wraps continues under the float at the full
// width (§9.5), and the layout places the inline box as ONE rectangle. Text
// without a break opportunity (UAX #14) is one line, so one rectangle is right.
// §9.5 also says: "If a shortened line box is too small to contain any content,
// then the line box is shifted downward ... until either some content fits or
// there are no more floats present". So the box stands beside the float only
// when its MEASURED width fits the gap (bfcIsInlineBox: FloatAvoidLayout
// measures it unbounded and hands that width to the plan); else it goes below.
// An absolutely positioned container without a px Width shrinks to fit
// (§10.3.7), which this layout does not compute: such a container is refused.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

object FloatAvoidInlineTail {

    /** The plan's input when [container] is exactly such a float and inline box, else null. */
    fun shape(container: IRComponent): FloatAvoidShape? {
        val kids = container.children?.takeIf { it.size == 2 } ?: return null
        val float = kids[0]; val tail = kids[1]
        if (!quiet(container) || !container._text.isNullOrEmpty()) return null
        // No float from outside may reach in: a page-level box, or one that is absolutely
        // positioned and so starts its own block formatting context (CSS 2.1 §9.4.1).
        val abs = keyword(container, "Position") in ABSOLUTE
        if (container.slot?.parent != null && !abs) return null
        if (keyword(container, "Display") !in BLOCK || !boxFree(container, CONTAINER_WIRES)) return null
        // The float: a childless px box on the left, in flow (§9.7), without margins or bands.
        if (!quiet(float) || !float.children.isNullOrEmpty() || keyword(float, "Float") != "LEFT") return null
        if (keyword(float, "Position") !in STATIC || keyword(float, "Display") !in BLOCK) return null
        if (!boxFree(float, FLOAT_WIRES)) return null
        val width = px(float, "Width") ?: return null
        val height = px(float, "Height") ?: return null
        // The inline box: plain unbreakable text, in flow, with no box of its own.
        if (!quiet(tail) || !tail.children.isNullOrEmpty() || keyword(tail, "Display") != "INLINE") return null
        if (keyword(tail, "Position") !in STATIC || keyword(tail, "Float") !in NO_FLOAT) return null
        if (!boxFree(tail, TAIL_WIRES) || !unbreakable(tail._text)) return null
        // §10.3.7: an absolutely positioned box with an auto width shrinks to fit; not modelled here.
        val containerWidth = px(container, "Width")
        if (abs && containerWidth == null) return null
        return FloatAvoidShape(
            sides = listOf(FloatValue.LEFT), floatWidthsPx = listOf(width), floatHeightsPx = listOf(height),
            bfcInlineSizePx = FloatAvoidAutoBfc.MIN_GAP_PX,             // replaced by the measured width (below)
            containerWidthPx = containerWidth,
            containerIsBfc = abs,                                       // §10.6.7: then the float adds height
            bfcFillsGap = true,                                         // beside the float: widths add up
            bfcIsInlineBox = true,                                      // §9.5: its measured width must fit the gap
        )
    }

    /** Non-empty text of letters, digits and no-break spaces only: no UAX #14 break opportunity. */
    internal fun unbreakable(text: String?): Boolean =
        !text.isNullOrEmpty() && text.all { it == '\u00A0' || (it.isLetterOrDigit() && it.code < CJK_START) }

    /** No runs, generated content or live state. */
    private fun quiet(c: IRComponent): Boolean =
        c.runs.isNullOrEmpty() && c.pseudos == null && c.selectors.isEmpty() && c.media.isEmpty()

    /** Every wire is in [allowed], and every margin, padding and border width is absent or 0. */
    private fun boxFree(c: IRComponent, allowed: Set<String>): Boolean = c.properties.all { p ->
        when {
            p.type.startsWith("Border") && !p.type.endsWith("Width") -> true   // style / colour of a 0 border
            BANDS.any { p.type.startsWith(it) } -> zero(p.data as? JsonObject)
            else -> p.type in allowed || (p.type in INITIAL && keywordOf(p.data) == INITIAL[p.type])
        }
    }

    private fun zero(o: JsonObject?): Boolean = (o?.get("px") as? JsonPrimitive)?.doubleOrNull == 0.0

    /** Plain px of the LAST [type] wire; null for keywords, percentages and relative units. */
    private fun px(c: IRComponent, type: String): Double? {
        val o = c.properties.lastOrNull { it.type == type }?.data as? JsonObject ?: return null
        if ((o["type"] as? JsonPrimitive)?.content == "percentage") return null
        return (o["px"] as? JsonPrimitive)?.doubleOrNull
    }

    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data?.let(::keywordOf)

    private fun keywordOf(data: kotlinx.serialization.json.JsonElement): String? =
        ValueExtractors.extractKeyword(data)?.uppercase()?.replace('-', '_')

    private const val CJK_START = 0x2E80                               // ideographs break anywhere (UAX #14 ID)
    private val BLOCK = setOf(null, "BLOCK")
    private val STATIC = setOf(null, "STATIC")
    private val ABSOLUTE = setOf("ABSOLUTE", "FIXED")
    private val NO_FLOAT = setOf(null, "NONE")
    private val BANDS = listOf("Margin", "Padding", "Border")
    /** Wires that paint or style text and never move a box. */
    private val PAINT = setOf("Color", "BackgroundColor", "FontSize", "FontFamily", "FontWeight", "FontStyle")
    /** Wires that may be present only with their initial value. */
    private val INITIAL = mapOf("BoxSizing" to "CONTENT_BOX", "OverflowX" to "VISIBLE", "OverflowY" to "VISIBLE")
    private val CONTAINER_WIRES = PAINT + setOf("Display", "Position", "Left", "Top", "Width", "Height")
    private val FLOAT_WIRES = PAINT + setOf("Display", "Position", "Float", "Width", "Height")
    private val TAIL_WIRES = PAINT + setOf("Display", "Position", "Float")
}
