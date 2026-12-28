package com.styleconverter.runtime.layout

// Wave 60, round 5 — the clamped paragraph of the web:
// `display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2`.
// css-overflow-4 (`-webkit-line-clamp`) makes such a box a block container of lines, and not the old
// flex box its display names. On the wire it is `Display FLEX`, and a link in the sentence became
// a flex item, a column between the words. Before the box-tree rules it gets the display it has.
// Twin: layout/ClampBox.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.scrolling.LineClampCap
import kotlinx.serialization.json.JsonPrimitive

internal object ClampBox {

    fun applied(root: IRComponent): IRComponent {
        val children = root.children?.map(::applied)
        val box = if (children == null || children.indices.all { children[it] === root.children!![it] }) root else root.copy(children = children)
        return asBlock(box)
    }

    /** [component] as a block of text, or the same instance when it is no clamped box. */
    fun asBlock(component: IRComponent): IRComponent {
        val own = component.properties
        if (own.none { it.type == "LineClamp" } || LineClampCap.linesCount(own.map { it.type to it.data }) == null) return component
        val display = AnonymousLine.display(component)
        if (display != "FLEX" && display != "INLINE_FLEX") return component
        if (ValueExtractors.extractKeyword(own.lastOrNull { it.type == "BoxOrient" }?.data)?.uppercase() !in setOf("VERTICAL", "BLOCK_AXIS")) return component
        return component.copy(properties = own.filter { it.type != "BoxOrient" && it.type != "Display" } +
            IRProperty("Display", JsonPrimitive(if (display == "FLEX") "FLOW_ROOT" else "INLINE_BLOCK")) +
            // Chrome's older clamp cuts between letters.
            com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.LETTERS)
    }
}
