package com.styleconverter.runtime.spacing

// ── Wave 60, round 3 — the margins of HTML's own sheet that no table had ─
//
// HTML §15.3.3: `blockquote, figure { margin-inline: 40px }`, `dl { margin-block: 1em }`,
// `dd { margin-inline-start: 40px }`. The runtime knew the block margins of paragraphs and
// headings (UaBlockChildMargins) but no side margin below a page's roots, so a quotation
// stood flush with the text around it. They are written onto the element here, once, on
// the composed tree: whoever reads margins then sees them. The author's own declaration of
// a side wins (css-cascade-4 §6.1). A nested `dl` has no block margins in the sheet.
//
// Twin: StyleEngine/spacing/SheetSideMargins.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object SheetSideMargins {

    private val SIDE = JsonObject(mapOf("px" to JsonPrimitive(40.0)))
    private val EM = JsonObject(mapOf("original" to JsonObject(mapOf("v" to JsonPrimitive(1.0), "u" to JsonPrimitive("EM")))))

    fun applied(root: IRComponent): IRComponent = walk(root, rtl = false, inList = false)

    /** In a right-to-left box the start is the right side (css-logical-1 §4.2); the readers of a margin take left for it. */
    private val MIRRORED = mapOf("MarginInlineStart" to "MarginRight", "MarginInlineEnd" to "MarginLeft")

    private fun sided(box: IRComponent): IRComponent = if (box.properties.none { it.type in MIRRORED }) box else
        box.copy(properties = box.properties.map { p -> MIRRORED[p.type]?.let { IRProperty(it, p.data) } ?: p })

    private fun walk(box: IRComponent, rtl: Boolean, inList: Boolean): IRComponent {
        val direction = ValueExtractors.extractKeyword(box.properties.lastOrNull { it.type == "Direction" }?.data)?.uppercase()
        val right = if (direction == null) rtl else direction == "RTL"
        val tag = box._tag?.lowercase()
        // In a vertical text the inline sides are the upper and the lower one: left to the old rule.
        if (box.properties.any { it.type == "WritingMode" }) return box
        val children = box.children?.map { walk(it, right, inList || tag == "dl") }
        val own = if (right) sided(box) else box
        val out = if (children == null || children.indices.all { children[it] === box.children!![it] }) own else own.copy(children = children)
        val wanted = when (tag) {
            "blockquote", "figure" -> listOf("MarginLeft" to SIDE, "MarginRight" to SIDE)
            "dd" -> listOf((if (right) "MarginRight" else "MarginLeft") to SIDE)
            "dl" -> if (inList) emptyList() else listOf("MarginTop" to EM, "MarginBottom" to EM)
            else -> return out
        }.filter { (side, _) -> own.properties.none { it.type == side || it.type in LOGICAL.getValue(side) } }
        return if (wanted.isEmpty()) out else out.copy(properties = out.properties + wanted.map { (type, value) -> IRProperty(type, value) })
    }

    /** The author may have named the side by the flow. */
    private val LOGICAL = mapOf(
        "MarginLeft" to setOf("MarginInlineStart", "MarginInlineEnd"),
        "MarginRight" to setOf("MarginInlineStart", "MarginInlineEnd"),
        "MarginTop" to setOf("MarginBlockStart"),
        "MarginBottom" to setOf("MarginBlockEnd"),
    )
}
