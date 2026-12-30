package com.styleconverter.runtime.table

// Wave 61 — `table { box-sizing: border-box }` stands in the browser's own sheet (HTML §15.3.8): the width, the height and
// the limits of a `<table>` hold its padding and its border. `display: table` on another element has no such rule. The
// default of this runtime is the one of every other box, so the rule is written down where it makes a difference.
//
// Twin: TableBorderBox.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive

internal object TableBorderBox {

    private val SIZE = Regex("(Min|Max)?(Width|Height|InlineSize|BlockSize)")
    private val EDGE = Regex("Padding.*|Border.*Width")

    fun applied(box: IRComponent): IRComponent {
        val children = box.children?.map(::applied)
        val same = children == null || children.indices.all { children[it] === box.children!![it] }
        val types = box.properties.map { it.type }
        // Without an edge both ways of counting give the same table.
        val counts = box._tag?.lowercase() == "table" && "BoxSizing" !in types && types.any(SIZE::matches) && types.any(EDGE::matches)
        if (same && !counts) return box
        val own = if (counts) box.properties + IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")) else box.properties
        return box.copy(properties = own, children = if (same) box.children else children)
    }
}
