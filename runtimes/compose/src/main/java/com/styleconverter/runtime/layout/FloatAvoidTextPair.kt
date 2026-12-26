package com.styleconverter.runtime.layout

// Wave 57 (lane L10, U2) — FloatAvoidPlan's fourth arm: a TEXT float that is a
// child of <body>, then a TEXT box that establishes a block formatting context.
// Twin of SwiftUI StyleEngine/layout/FloatAvoidTextPair.swift.
//
// CSS 2.1 §9.5: such a box "must not overlap the margin box of any floats", so
// it stands beside the float when there is room. css-contain/contain-content-001
// is that page: a 128-px margin box, then a 208-px `contain: content` box beside
// it. Both are ROOTS of the composed canvas, so RootFloatForest first gives them
// their lost parent; without it the second box was stacked below the first.
//
// The older arms want childless px boxes without margins or padding. A float of
// text has no height on the wire, but the layout measures it anyway
// (FloatAvoidLayout places MEASURED boxes); only the WIDTH the second box asks
// for must be known up front, and an `em` of the box's own px font size is.
//
// Only the synthetic pair takes this arm, and only as the last two roots:
// content after the pair would have to flow around a float this block does not
// hold. A WHITELIST of wires, so an unmodelled property always declines.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.performance.PerformanceExtractor

object FloatAvoidTextPair {

    /** In-memory role of the synthetic parent (never on the wire). */
    const val ROLE = "anonymous-float-avoid"

    /** Is [c] the synthetic parent RootFloatForest made for such a pair? */
    fun isPair(c: IRComponent): Boolean = c.role == ROLE

    /** May [float] and [next] stand side by side under one synthetic parent? */
    fun qualifies(float: IRComponent, next: IRComponent): Boolean =
        plain(float) && plain(next) &&
            keyword(float, "Float") == "LEFT" && float.properties.all { it.type in PAINT + BOX + MARGINS + "Float" } &&
            keyword(float, "Display").let { it == null || it == "BLOCK" } &&
            outerWidth(float, BOX_SIDES + MARGIN_SIDES) != null &&
            // The second box brings no margin: the canvas would have to collapse it with the root above.
            next.properties.all { it.type in PAINT + BOX + "Contain" } && establishesBfc(next) &&
            outerWidth(next, BOX_SIDES) != null

    /** The plan's input for a pair [qualifies] accepted. */
    fun shape(pair: IRComponent): FloatAvoidShape? {
        val (float, bfc) = pair.children?.takeIf { it.size == 2 } ?: return null
        return FloatAvoidShape(
            sides = listOf(FloatValue.LEFT),
            floatWidthsPx = listOf(outerWidth(float, BOX_SIDES + MARGIN_SIDES) ?: return null),
            floatHeightsPx = listOf(0.0),                               // text: only the layout knows it
            bfcInlineSizePx = outerWidth(bfc, BOX_SIDES) ?: return null,
            containerWidthPx = null,                                    // the body's own width
            containerIsBfc = false,                                     // §10.6.3: the float adds no height
        )
    }

    /** A childless box without live state or markers, on a tag without UA margins. */
    private fun plain(c: IRComponent): Boolean =
        c.children.isNullOrEmpty() && c.runs.isNullOrEmpty() && c.pseudos == null && c.role != "body-root" &&
            c.selectors.isEmpty() && c.media.isEmpty() && (c._tag == null || c._tag.lowercase() == "div")

    /** A BFC root (css-contain-2 §3.3/§3.4, css-display-3) that keeps its content's height. */
    private fun establishesBfc(c: IRComponent): Boolean {
        val contain = PerformanceExtractor
            .extractPerformanceConfig(c.properties.map { it.type to it.data }).contain
        if (contain.size || contain.blockSize || contain.inlineSize) return false
        val display = keyword(c, "Display")
        return display == "FLOW_ROOT" || ((contain.layout || contain.paint) && (display == null || display == "BLOCK"))
    }

    /** Width plus the [sides] wires in css px; null when one of them is not a known, non-negative length. */
    private fun outerWidth(c: IRComponent, sides: List<String>): Double? {
        var sum = lengthPx(c, "Width") ?: return null
        for (side in sides) {
            if (c.properties.none { it.type == side }) continue         // initial value: 0
            sum += lengthPx(c, side)?.takeIf { it >= 0.0 } ?: return null
        }
        return sum
    }

    /** A px length, or an `em` of the box's OWN px font size (an inherited size is not on this wire). */
    private fun lengthPx(c: IRComponent, type: String): Double? {
        val data = c.properties.lastOrNull { it.type == type }?.data
        return when (val v = extractLength(data)) {
            is LengthValue.Exact -> v.px
            is LengthValue.Relative -> if (v.unit != LengthUnit.EM) null else
                ValueExtractors.extractDp(c.properties.lastOrNull { it.type == "FontSize" }?.data)
                    ?.let { v.value * it.value }
            else -> null                                                // auto, %, calc: not provable here
        }
    }

    /** SHOUTY keyword of the LAST [type] wire (the cascade's winner), null when absent. */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }

    /** Inline-axis bands inside the border box, and the float's margins around it. */
    private val BOX_SIDES = listOf("PaddingLeft", "PaddingRight")
    private val MARGIN_SIDES = listOf("MarginLeft", "MarginRight")
    /** Wires that change paint or text, never where the box goes. */
    private val PAINT = setOf("Color", "BackgroundColor", "FontSize", "FontFamily", "FontWeight", "FontStyle",
        "LineHeight", "TextAlign")
    /** Wires whose geometry the arm reads, or which the measured height already holds. */
    private val BOX = setOf("Display", "Width", "Height", "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft")
    private val MARGINS = setOf("MarginTop", "MarginRight", "MarginBottom", "MarginLeft")
}
