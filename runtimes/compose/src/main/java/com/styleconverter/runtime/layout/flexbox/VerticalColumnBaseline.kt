package com.styleconverter.runtime.layout.flexbox

// Wave 57 (lane L15, U9) — the one item of a wrapping `flex-direction: column`
// box whose text runs vertically and right-to-left, aligned by baseline.
//
// In vertical writing a column's cross axis is the vertical one, and with
// `direction: rtl` it starts at the BOTTOM (css-flexbox-1 §5.1,
// css-writing-modes-4 §2). An item in a column shares no baseline with its line,
// so `baseline` falls back to `start` (css-align-3 §9.3): the bottom edge,
// whatever flex-wrap says. The runtime laid the item at the top
// (flex-align-baseline-column-vert-{lr,rl}-rtl-wrap-reverse).
//
// Only this shape: several items, or another alignment, need real vertical flex
// layout, which neither native has.
// Swift twin: StyleEngine/layout/flexbox/VerticalColumnBaseline.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.VerticalFlowStart
import com.styleconverter.runtime.typography.text.TextExtractor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

internal object VerticalColumnBaseline {

    /**
     * How far (px) the item moves down from the top of the box, or null when
     * the box is not of this shape.
     *
     * @param container the flex box's inheritance-merged declarations
     * @param inFlow its in-flow children
     */
    fun dropPx(container: List<IRProperty>, inFlow: List<IRComponent>, hasText: Boolean): Double? {
        // Own text would be a second item.
        val item = inFlow.singleOrNull()?.takeUnless { hasText } ?: return null
        // The mount that applies the drop is the one of a positioned box.
        if (!VerticalFlowStart.isRelative(container)) return null
        if (word(container, "Display") !in setOf("FLEX", "INLINE_FLEX") ||
            word(container, "FlexDirection") != "COLUMN" ||
            word(container, "FlexWrap") !in setOf("WRAP", "WRAP_REVERSE") ||
            word(container, "AlignItems") != "BASELINE") return null
        val mode = TextExtractor.extractWritingModeConfig(container.map { it.type to it.data })
        // Only a mode whose lines start at the bottom moves the item.
        if (VerticalFlowStart.corner(mode.writingMode, mode.isRtl)?.bottom != true) return null
        // The item's own alignment, or a margin on the axis, changes the answer.
        if (item.properties.any { it.type in OWN_PLACE }) return null
        val room = px(container) ?: return null
        val size = px(item.properties) ?: return null
        return room - size
    }

    // Declarations of the item that this rule does not weigh in.
    private val OWN_PLACE = setOf(
        "AlignSelf", "MarginTop", "MarginBottom", "MarginInlineStart", "MarginInlineEnd")

    private fun word(props: List<IRProperty>, type: String): String? =
        props.lastOrNull { it.type == type }?.let { ValueExtractors.extractKeyword(it.data) }
            ?.uppercase()?.replace('-', '_')

    // The declared px height; every other size is unknown here.
    private fun px(props: List<IRProperty>): Double? =
        ((props.lastOrNull { it.type == "Height" }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull
}
