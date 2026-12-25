package com.styleconverter.runtime.layout

// wave-56 lane L13 (U4) — FloatAvoidPlan's third arm: ONE float, then an
// AUTO-WIDTH `display: flow-root` box. Twin of SwiftUI StyleEngine/layout/
// FloatAvoidAutoBfc.swift.
//
// CSS 2.1 §9.5: a box that establishes a new BFC "must not overlap the margin
// box of any floats in the same block formatting context as the element itself",
// and "implementations may place it beside the floats if there is sufficient
// space, making it narrower" (paraphrased) — so an auto width is the width the
// float leaves over. css-display/display-flow-root-001's third box is exactly
// that: a 20-px float, then a bordered flow-root holding "x". The two older arms
// refuse it because its width is not on the wire; here the width is a RESULT of
// the layout, so its borders, padding, text and background are all fine: the
// box never overlaps the float it stands beside.
//
// One float only: its top is the box's top, so the float limits the box at any
// height and the gap is known before the box is measured.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

object FloatAvoidAutoBfc {

    /** The least gap, CSS px, an auto-width box is placed in; below it the box drops under the float. */
    const val MIN_GAP_PX = 1.0

    /** Is [bfc] an in-flow, auto-width flow-root this arm can size? */
    fun fillsGap(bfc: IRComponent): Boolean {
        if (!FlowRoot.isDeclared(bfc.properties.map { it.type to it.data })) return false  // declared, not implied
        if (bfc.pseudos != null || bfc.selectors.isNotEmpty() || bfc.media.isNotEmpty()) return false // live state
        if (bfc._tag != null && bfc._tag.lowercase() !in PLAIN_TAGS) return false          // UA margins / widgets
        // Any size, margin or placement wire makes the used width something else than the gap.
        return bfc.properties.none { it.type in BAILS || it.type.startsWith("Margin") } &&
            keyword(bfc, "Position").let { it == null || it == "STATIC" } &&
            keyword(bfc, "Float").let { it == null || it == "NONE" }
    }

    /** The box's border-box width next to a [floatWidth] float in a [containerWidth] container ([scale] = density). */
    fun usedWidth(containerWidth: Double, floatWidth: Double, scale: Double = 1.0): Double {
        val gap = containerWidth - floatWidth
        return if (gap >= MIN_GAP_PX * scale) gap else containerWidth   // no room: full width, below the float
    }

    /** SHOUTY keyword of the LAST [type] wire, null when absent. */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }

    /** Tags without UA margins once `display` is declared (`span` is display-flow-root-001's own markup). */
    private val PLAIN_TAGS = setOf("div", "span")
    /** Inline-size wires (the width is then not the gap) and axis / paint remaps this arm does not model. */
    private val BAILS = setOf(
        "Width", "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize", "AspectRatio",
        "WritingMode", "Direction", "Order", "Transform", "Translate", "Scale", "Rotate",
    )
}
