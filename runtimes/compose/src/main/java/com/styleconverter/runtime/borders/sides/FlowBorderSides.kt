package com.styleconverter.runtime.borders.sides

// Wave 58 (lane L6) — `border-inline-*` and `border-block-*` by their physical
// sides.
//
// css-logical-1 §4: a flow-relative border belongs to the side the element's
// writing mode, direction and text orientation give it. BorderSideExtractor
// reads them as in a horizontal left-to-right box, so the coloured frames of
// css-writing-modes/direction-upright-002 had every colour on the wrong side.
// The names are changed in place: the later declaration still wins.
//
// SwiftUI twin: StyleEngine/borders/sides/FlowBorderSides.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.text.VerticalFlowSides

object FlowBorderSides {

    private val NAME = Regex("Border(BlockStart|BlockEnd|InlineStart|InlineEnd)(Width|Style|Color)")

    /** The used [properties] with physical border names, or the same instance when there is nothing to change. */
    fun physical(properties: List<IRProperty>): List<IRProperty> {
        if (properties.none { NAME.matches(it.type) }) return properties
        val (block, inline) = startSides(properties) ?: return properties
        return properties.map { p ->
            val (edge, what) = NAME.matchEntire(p.type)?.destructured ?: return@map p
            val start = if (edge.startsWith("Block")) block else inline
            p.copy(type = "Border" + (if (edge.endsWith("Start")) start else OPPOSITE.getValue(start)) + what)
        }
    }

    /** Where blocks and lines start; null for a horizontal left-to-right box. */
    private fun startSides(properties: List<IRProperty>): Pair<String, String>? {
        VerticalFlowSides.of(properties)?.let { sides ->
            return (if (sides.blockStartRight) "Right" else "Left") to (if (sides.inlineStartBottom) "Bottom" else "Top")
        }
        val direction = ValueExtractors.extractKeyword(properties.lastOrNull { it.type == "Direction" }?.data)
        return if (direction?.uppercase() == "RTL") "Top" to "Right" else null
    }

    private val OPPOSITE = mapOf("Top" to "Bottom", "Bottom" to "Top", "Left" to "Right", "Right" to "Left")
}
