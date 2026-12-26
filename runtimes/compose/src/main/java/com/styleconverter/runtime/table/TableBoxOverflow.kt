package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * CSS 2.1 §11.1.1 (errata s-11-1-1b): `overflow` applies to block containers. A table box is
 * none, and browsers let it take `hidden` and `clip` only: `auto` and `scroll` leave it
 * `visible`. WPT CSS2/css21-errata/s-11-1-1b-003 and -004 show a 20px square that starts 15px
 * above its 5px high table; both natives cut those 15px away. Twin of iOS
 * `StyleEngine/table/TableBoxOverflow.swift`.
 */
internal object TableBoxOverflow {
    private val names = setOf("Overflow", "OverflowX", "OverflowY", "OverflowBlock", "OverflowInline")
    private val roles = setOf(TableBoxTree.Role.TABLE, TableBoxTree.Role.ROW_GROUP, TableBoxTree.Role.ROW)

    /** [properties] without the scrolling values a table box ignores; the same list if none. */
    fun resolve(properties: List<IRProperty>, sourceTag: String?): List<IRProperty> {
        fun scrolls(p: IRProperty) =
            p.type in names && ValueExtractors.extractKeyword(p.data)?.uppercase() in setOf("AUTO", "SCROLL")
        if (properties.none { scrolls(it) }) return properties
        if (TableBoxTree.roleOf(properties.map { it.type to it.data }, sourceTag) !in roles) return properties
        return properties.filterNot { scrolls(it) }
    }
}
