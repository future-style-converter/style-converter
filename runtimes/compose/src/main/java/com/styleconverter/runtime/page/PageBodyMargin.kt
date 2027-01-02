package com.styleconverter.runtime.page

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.spacing.InlineLevel
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The body's margins that meet those of its first and its last block, in px. */
internal data class MeetingMargins(val above: Float = 0f, val below: Float = 0f)

/**
 * Wave 64: the margin of `<body>` and that of its first block are one.
 *
 * `body { margin: 20px }` with an `<h1>` on top: a browser keeps the larger of the two margins above the title, not their
 * sum, because nothing stands between them (CSS 2.1 §8.3.1, "top margin of a box and top margin of its first in-flow
 * child"). The phones added them up, so an app's page began too low. The test pictures have a frame around the body, a
 * padding, which keeps the margins apart: nothing changes there. SwiftUI twin: PageBodyMargin.swift.
 */
internal object PageBodyMargin {
    private val PLAIN = setOf("Float", "ColumnCount", "ColumnWidth", "Contain")

    /**
     * For the [flow] of a page whose body has the margins [top] and [bottom]; 0 where they stay apart.
     * [framedTop] and [framedBottom]: the page has a frame, padding or border at that edge.
     */
    fun meeting(
        flow: List<IRComponent>, body: IRComponent?, top: Float, bottom: Float,
        framedTop: Boolean, framedBottom: Boolean, hasMinHeight: Boolean,
    ): MeetingMargins {
        if (body == null || !isPlainBlock(body)) return MeetingMargins()
        // Floats and placed boxes are not in the flow: the margin of the block after them still meets the body's (§9.3, §9.5).
        val blocks = flow.filter { it.id != body.id && !isFloat(it) && !ComponentRenderer.isOutOfFlowChild(it.properties) }
        return MeetingMargins(
            above = if (framedTop || !isBlock(blocks.firstOrNull())) 0f else top,
            // A minimum height ends the body below its last block (§8.3.1: both margins meet only under `height: auto`).
            below = if (framedBottom || hasMinHeight || !isBlock(blocks.lastOrNull())) 0f else bottom,
        )
    }

    /** [plans] for a body whose margins meet others: its own empty box, the first of [flow], lets them through. */
    fun letThrough(plans: List<RootStackMargin>, flow: List<IRComponent>, meeting: MeetingMargins): List<RootStackMargin> {
        val at = flow.indexOfFirst { it.role == "body-root" }
        if (meeting == MeetingMargins() || plans.size != flow.size || at < 0) return plans
        return plans.mapIndexed { i, plan -> if (i == at) plan.copy(topPx = 0f, bottomPx = 0f, marginTransparent = true) else plan }
    }

    /** A body whose inside is not closed off: §8.3.1 keeps the margins of a box that lays out its own content for itself. */
    private fun isPlainBlock(body: IRComponent): Boolean = keyword(body, "Display") in setOf("", "BLOCK") &&
        body.properties.none { it.type in PLAIN && keyword(it) !in setOf("NONE", "AUTO") } &&
        keyword(body, "Position") !in setOf("ABSOLUTE", "FIXED")

    /** A box on a line keeps its margins to itself: by its `display`, or by its tag (`<img>`) when none is written. */
    private fun isBlock(root: IRComponent?): Boolean = root != null && (!InlineLevel.holds(root) || keyword(root, "Display") == "CONTENTS")

    private fun isFloat(root: IRComponent): Boolean = keyword(root, "Float") !in setOf("", "NONE")

    private fun keyword(box: IRComponent, type: String): String = keyword(box.properties.lastOrNull { it.type == type })

    private fun keyword(p: IRProperty?): String {
        val said = p?.data as? JsonPrimitive ?: (p?.data as? JsonObject)?.get("type") as? JsonPrimitive
        return said?.content.orEmpty().uppercase().replace('-', '_')
    }
}
