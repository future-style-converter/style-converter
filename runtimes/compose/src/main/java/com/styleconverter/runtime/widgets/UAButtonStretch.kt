package com.styleconverter.runtime.widgets

// Wave 56 (lane L11, U4-button-fill) — a button stretched between its insets
// is painted at the stretched size, not at its text size.
//
// The replica painter draws every control at its natural size. For an
// absolutely positioned button with both insets on both axes the used box is
// the space between them (css-position-3 §4.1; csswg-drafts issue 6789 for
// buttons and inputs), and AbsposInsetStretch has already written it on the
// property list. css-position/position-absolute-semi-replaced-stretch-button
// painted a 53×21 button in the corner of its 144×94 box.
//
// Only this out-of-flow shape: a control with a declared size in flow keeps its
// natural replica, whose geometry is pinned per control. Since wave 57 the box
// is found for every kind UAControlStretch has a plan for; this file keeps the
// button's own plan. Twin: UAButtonStretch.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object UAButtonStretch {

    private val INSETS = listOf(
        "Left" to "InsetInlineStart", "Right" to "InsetInlineEnd",
        "Top" to "InsetBlockStart", "Bottom" to "InsetBlockEnd",
    )
    /** An author border or padding is painted by the box chain around the
     *  replica, so the replica would no longer fill the used box. */
    private val BAND = Regex("Padding.*|Border.*Width")

    /** True for an out-of-flow box with four px insets and no own bands. */
    fun isStretched(properties: List<IRProperty>): Boolean {
        fun last(type: String) = properties.lastOrNull { it.type == type }?.data
        val position = (last("Position") as? JsonPrimitive)?.contentOrNull?.uppercase()
        if (position != "ABSOLUTE" && position != "FIXED") return false
        if (INSETS.any { (a, b) ->
                listOf(a, b).none { (last(it) as? JsonObject)?.containsKey("px") == true } }) return false
        return properties.none {
            it.type.matches(BAND) && (extractLength(it.data) as? LengthValue.Exact)?.px != 0.0
        }
    }

    /**
     * The used border box in px, read from the sizes AbsposInsetStretch
     * appended (last declaration wins over the wire's `auto`), or null when
     * the control keeps its natural size.
     */
    fun usedBox(spec: UAWidgetsGeometry.Spec, properties: List<IRProperty>): Pair<Float, Float>? {
        if (!UAControlStretch.handles(spec.kind) || !isStretched(properties)) return null
        fun px(type: String) = (properties.lastOrNull { it.type == type }
            ?.let { extractLength(it.data) } as? LengthValue.Exact)?.px?.toFloat()
        val w = px("Width") ?: return null
        val h = px("Height") ?: return null
        return w to h
    }

    /** The paint plan of a button of [boxW]×[boxH]: the same three ops as the
     *  natural-size plan in UAWidgetsGeometry, at the used size. */
    fun plan(spec: UAWidgetsGeometry.Spec, boxW: Float, boxH: Float, measure: (String) -> Float) = listOf(
        UAWidgetOp.FillRRect(0f, 0f, boxW, boxH, UAWidgetsGeometry.RADIUS, UAWidgetsGeometry.CHROME),
        UAWidgetOp.StrokeRRect(0.5f, 0.5f, boxW - 1, boxH - 1, UAWidgetsGeometry.RADIUS, UAWidgetsGeometry.BORDER),
        UAWidgetOp.Label(spec.label, labelX(boxW, measure(spec.label)), labelBaseline(boxH),
            UAWidgetsGeometry.FONT, false, UAWidgetsGeometry.BLACK),
    )

    /** Label x: the text is centred in the box (UA `text-align: center`). */
    fun labelX(boxW: Float, labelW: Float): Float = (boxW - labelW) / 2f

    /**
     * Label baseline from the box top. The 15px line of the 13.33px control
     * font sits in the vertical middle with its baseline 12px down, so
     * h/2 − 7.5 + 12, on a whole pixel as Chromium places text. It gives the
     * pinned LABEL_BASELINE_Y (15) for the natural 21px button and 52 for the
     * 94px one, both equal to the reference.
     */
    fun labelBaseline(boxH: Float): Float = kotlin.math.floor(boxH / 2f + 4.5f + 0.5f)
}
