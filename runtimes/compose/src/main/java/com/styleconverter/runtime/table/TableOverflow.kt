package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * `overflow: auto` and `scroll` do nothing on a table, a row or a row group.
 *
 * The property applies to block, flex and grid containers (css-overflow-3
 * §3.1); browsers add `hidden` and `clip` on table parts, never a scroll
 * container. The runtime clipped there, which cut the part of a cell that a
 * negative margin lifts out of the table (WPT CSS2/css21-errata/s-11-1-1b-003
 * and -004). SwiftUI twin: StyleEngine/table/TableOverflow.swift.
 */
object TableOverflow {

    private val DISPLAYS = setOf("TABLE", "INLINE_TABLE", "TABLE_ROW", "TABLE_ROW_GROUP",
        "TABLE_HEADER_GROUP", "TABLE_FOOTER_GROUP")

    /** Tags that are such a box when no `display` is on the wire. */
    private val TAGS = setOf("table", "tr", "tbody", "thead", "tfoot")

    private val OVERFLOWS = setOf("Overflow", "OverflowX", "OverflowY", "OverflowBlock", "OverflowInline")

    /** [component] without the declarations that do not apply to it. */
    fun resolve(component: IRComponent): IRComponent {
        if (component.properties.none(::scrolls)) return component
        val display = component.properties.lastOrNull { it.type == "Display" }
        val isTablePart =
            if (display != null) keyword(display) in DISPLAYS else component._tag?.lowercase() in TAGS
        if (!isTablePart) return component
        return component.copy(properties = component.properties.filterNot(::scrolls))
    }

    /** Wave 63: is [p] an `overflow` that leaves a row, a group of rows or a column as it is? */
    internal fun doesNothing(p: IRProperty): Boolean = scrolls(p) || p.type in OVERFLOWS && keyword(p) == "VISIBLE"

    private fun scrolls(p: IRProperty) = p.type in OVERFLOWS && keyword(p) in setOf("AUTO", "SCROLL")

    private fun keyword(p: IRProperty): String? =
        ValueExtractors.extractKeyword(p.data)?.uppercase()?.replace('-', '_')
}
