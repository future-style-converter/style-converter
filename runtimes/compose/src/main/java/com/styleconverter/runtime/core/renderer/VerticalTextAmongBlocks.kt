package com.styleconverter.runtime.core.renderer

// Wave 58 (lane L5, U7) — text beside a block child in a vertical container.
//
// CSS 2.1 §9.2.1.1: text next to a block box stands in an anonymous block box.
// In a vertical writing mode the blocks stack along the HORIZONTAL axis
// (css-writing-modes-4 §6), so "vertical", <div>horizontal</div> and "text" in
// a `sideways-lr` box stand side by side. The runtime stacked them downwards,
// because the vertical block flow refuses a container with its own text
// (css-text-decor/text-decoration-inset-orthogonal-block-001).
//
// How: the text entries become anonymous children, once, and
// [VerticalBlockFlowLayout] places all of them. A line of the container still
// runs under each of them (css-text-decor-3 §2.1, DecorationPropagation); its
// `text-decoration-inset` is not applied then, and that is logged.
// SwiftUI twin: Renderer/VerticalTextAmongBlocks.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.StackedRunText
import com.styleconverter.runtime.typography.text.DirectionValue
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.WritingModeValue
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object VerticalTextAmongBlocks {

    /** Id suffix of an anonymous block that holds one text entry. */
    const val TEXT_MARK = "#vblock-text"

    /** The rewritten container and the corner its flow starts from. */
    data class Flow(val component: IRComponent, val blockRtl: Boolean, val fromBottom: Boolean)

    /** [component] (with its merged properties) as a flow of blocks, or null
     *  when it is not vertical text beside block children. */
    fun of(component: IRComponent): Flow? {
        val runs = component.runs.orEmpty()
        val children = component.children.orEmpty()
        if (runs.isEmpty() || children.isEmpty() || component._text.isNullOrBlank()) return null
        if (component.pseudos != null || component._tag?.lowercase() == "li") return null
        val axis = TextExtractor.extractWritingModeConfig(component.properties.map { it.type to it.data })
        // rtl starts the lines at the other end: not modelled here.
        if (!axis.isVertical || axis.direction == DirectionValue.RTL) return null
        if (keyword("Display", component.properties) !in setOf(null, "BLOCK", "FLOW_ROOT", "INLINE_BLOCK")) return null
        // Every child is an in-flow block, and the text keeps no written spaces.
        if (StackedRunText.preservesSpaces(component.properties) || !children.all(::isInFlowBlock)) return null
        val parts = ArrayList<IRComponent>()
        for ((i, run) in runs.withIndex()) {
            val key = run.child
            if (key != null) {
                val child = children.firstOrNull { it.name == key || it.id == key } ?: return null
                if (parts.any { it.id == child.id }) return null
                parts += child
                continue
            }
            // White space beside a block makes no box (§9.2.2.1).
            val text = run.text.orEmpty().trim()
            if (text.isNotEmpty()) parts += block(component, i, text, first = parts.isEmpty())
        }
        if (parts.count { !it.id.contains(TEXT_MARK) } != children.size) return null
        if (component.decorations.orEmpty().any { it.inset != null }) {
            PropertyTracker.markUnhandled("VerticalTextAmongBlocks:text-decoration-inset")
        }
        return Flow(
            component.copy(children = parts, _text = null, runs = null),
            blockRtl = axis.writingMode == WritingModeValue.VERTICAL_RL || axis.writingMode == WritingModeValue.SIDEWAYS_RL,
            // `sideways-lr` lines run upwards (css-writing-modes-4 §3.1).
            fromBottom = axis.writingMode == WritingModeValue.SIDEWAYS_LR,
        )
    }

    private fun block(host: IRComponent, index: Int, text: String, first: Boolean): IRComponent =
        IRComponent(
            id = "${host.id}$TEXT_MARK$index", name = "${host.name}$TEXT_MARK$index", _text = text,
            // `text-indent` is for the first line of the container (css-text-3 §7.1).
            properties = if (first) emptyList() else listOf(IRProperty("TextIndent", buildJsonObject {
                put("type", "length")
                put("px", 0)
            })),
        )

    private fun isInFlowBlock(child: IRComponent): Boolean =
        StackedRunText.isBlockLevel(child) && child.role != "line-break" &&
            keyword("Position", child.properties) !in setOf("ABSOLUTE", "FIXED") &&
            keyword("Float", child.properties) in setOf(null, "NONE")

    private fun keyword(type: String, properties: List<IRProperty>): String? =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}
