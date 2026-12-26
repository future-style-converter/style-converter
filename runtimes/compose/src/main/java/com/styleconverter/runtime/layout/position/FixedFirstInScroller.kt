package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * A `fixed` box without insets as the first child of a positioned scroller.
 *
 * The page contains it, so the scroller does not clip it (CSS 2.1 §11.1.1), but
 * without insets the page lift leaves it where it is, and there it was cut
 * (css-position/position-fixed-scroll-nested-fixed: 100 px of a 200 px green
 * area). As the first child it stands at the scroller's content corner. So it
 * becomes the root right after the scroller, with the scroller's `top` and `left`,
 * or its static position, and the scroller's margin added to its own.
 * Twin: SwiftUI FixedFirstInScroller.swift.
 */
object FixedFirstInScroller {

    fun rewrite(roots: List<IRComponent>): List<IRComponent> =
        roots.flatMap { splitOff(it) ?: listOf(it) }

    private fun splitOff(scroller: IRComponent): List<IRComponent>? {
        if (keyword(scroller, "Position") !in setOf("ABSOLUTE", "FIXED") || !clips(scroller)) return null
        if (!scroller._text.isNullOrEmpty() || scroller.pseudos != null) return null
        // A border or a padding moves the corner; a transform would contain the box (css-transforms-1 §3).
        if (scroller.properties.any { it.type !in SCROLLER && !it.type.startsWith("Background") }) return null
        val box = scroller.children?.firstOrNull() ?: return null
        if (keyword(box, "Position") != "FIXED" || CanvasRootHoist.hasAnyInset(box.properties)) return null
        if (InlineTagShrinkToFit.isInlineLevel(box) || box.properties.any { it.type == "ZIndex" }) return null
        val rest = scroller.children.drop(1)
        // It now paints after the scroller's whole content, which is only right over plain flow.
        if (!rest.all(PaintAfterLift::isPlainFlow)) return null

        val moved = listOf("MarginTop", "MarginLeft").map { side ->
            val sum = (px(scroller, side) ?: return null) + (px(box, side) ?: return null)
            IRProperty(side, JsonObject(mapOf("px" to JsonPrimitive(sum))))
        } + scroller.properties.filter { it.type == "Top" || it.type == "Left" }
        val out = box.copy(slot = null, properties = box.properties.filterNot { it.type == "MarginTop" || it.type == "MarginLeft" } + moved)
        return listOf(scroller.copy(children = rest.ifEmpty { null }), out)
    }

    private val SCROLLER = setOf("Position", "Top", "Left", "Width", "Height", "OverflowX", "OverflowY",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")

    private fun clips(c: IRComponent) = listOf("OverflowX", "OverflowY").all { (keyword(c, it) ?: "VISIBLE") != "VISIBLE" }

    /** 0 when not declared, null when it is no px length. */
    private fun px(c: IRComponent, type: String): Float? {
        val data = c.properties.lastOrNull { it.type == type }?.data ?: return 0f
        return (data as? JsonObject)?.let { ValueExtractors.extractDp(it)?.value }
    }

    private fun keyword(c: IRComponent, type: String): String? =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}
