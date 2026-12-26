package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * A block-level absolute box as the first thing in an inline box.
 *
 * Without insets it stands where it would stand in the flow (CSS 2.1 §10.6.4),
 * and in the flow it would split the inline box (§9.2.1.1). The part before it is
 * an empty line, which has no height, unless the inline box starts with a margin,
 * a border or a padding (§9.4.2): then the box stands one line lower. That line
 * was missing in CSS2/abspos/static-inside-inline-002 (the browser misses it too,
 * so the web runtime does; the reference shows the rule).
 *
 * The page contains the box, so the clip of the block around the inline box does
 * not cut it (§11.1.1), and one line lower it is outside that clip. It therefore
 * becomes a root in front of the block, at the block's place plus the line; still
 * at its static position there, so its own place in the flow stays as it was.
 * Only for a root block of this one shape. Twin: SwiftUI StaticAfterInlineStart.swift.
 */
object StaticAfterInlineStart {

    fun rewrite(roots: List<IRComponent>): List<IRComponent> =
        roots.flatMap { splitOff(it) ?: listOf(it) }

    private fun splitOff(block: IRComponent): List<IRComponent>? {
        if (block.role == "body-root" || !block._text.isNullOrEmpty() || block.pseudos != null) return null
        if (block.properties.any { it.type !in BLOCK && !it.type.startsWith("Background") }) return null
        val line = block.children?.singleOrNull() ?: return null
        if (!InlineTagShrinkToFit.isInlineLevel(line) || line.pseudos != null) return null
        if (line.properties.any { it.type == "Position" || it.type == "WritingMode" || it.type == "Direction" }) return null
        val box = line.children?.firstOrNull() ?: return null
        // First in the inline box: nothing but the inline box's own start edge stands before it.
        // A run names its child by the authoring name, or by the id.
        val first = line.runs?.firstOrNull()?.child ?: return null
        if (first != box.name && first != box.id) return null
        if (keyword(box, "Position") != "ABSOLUTE" || CanvasRootHoist.hasAnyInset(box.properties)) return null
        if (InlineTagShrinkToFit.isInlineLevel(box)) return null
        val start = listOf("MarginLeft", "PaddingLeft").map { px(line, it) ?: 0f } +
            if (keyword(line, "BorderLeftStyle") in setOf(null, "NONE", "HIDDEN")) 0f else px(line, "BorderLeftWidth") ?: 0f
        if (start.all { it == 0f }) return null
        // The height of that line; a `normal` one is the font's and not known here.
        val height = px(line, "LineHeight") ?: return null

        fun margin(side: String, extra: Float) =
            IRProperty(side, JsonObject(mapOf("px" to JsonPrimitive((px(block, side) ?: 0f) + (px(box, side) ?: 0f) + extra))))
        val placed = box.copy(slot = null, properties = box.properties.filterNot { it.type == "MarginTop" || it.type == "MarginLeft" } +
            margin("MarginTop", height) + margin("MarginLeft", 0f))
        val rest = line.children.drop(1)
        val emptied = line.copy(children = rest.ifEmpty { null }, runs = line.runs.drop(1).ifEmpty { null })
        return listOf(placed, block.copy(children = listOf(emptied)))
    }

    /** What the block may declare: its place is its margins, and a border or padding would move the line. */
    private val BLOCK = setOf("Width", "Height", "OverflowX", "OverflowY",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")

    private fun px(c: IRComponent, type: String): Float? =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.let { ValueExtractors.extractDp(it)?.value }

    private fun keyword(c: IRComponent, type: String): String? =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}
