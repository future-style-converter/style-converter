package com.styleconverter.runtime.table

// Wave 61 — CSS 2.1 §10.7 leaves `min-height` and `max-height` of cells, rows and row groups undefined, and Chrome
// gives them no effect: `td { height: 500px; min-height: 700px }` is 500px high. `min-width` of a cell counts.
//
// A cell that floats, is absolutely positioned or is a flex or grid item is no part of a table but a block
// (css-display-3 §2.7): its limits count like those of any block, and `display` says `block` for the readers behind
// this one (a float to the right with `display: table-cell` stood beside the one to the left).
//
// In a vertical table the block axis is another one: it keeps what it has.
//
// Twin: TablePartLimits.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object TablePartLimits {

    private val LIMITS = setOf("MinHeight", "MaxHeight", "MinBlockSize", "MaxBlockSize")
    private val PARTS = setOf(TableBoxTree.Role.CELL, TableBoxTree.Role.ROW, TableBoxTree.Role.ROW_GROUP)

    fun applied(root: IRComponent): IRComponent = applied(root, inTable = true)

    /** @param inTable false for the children of a flex or grid box. */
    private fun applied(box: IRComponent, inTable: Boolean): IRComponent {
        // Set on the table or above it, the mode is that of all its parts.
        if (word(box, "WritingMode").let { it != null && it != "HORIZONTAL_TB" }) return box
        val laysOut = word(box, "Display") !in ITEMS
        val children = box.children?.map { applied(it, laysOut) }
        val isPart = TableBoxTree.roleOf(box, useUaTagDefaults = true) in PARTS
        if (isPart && (!inTable || isTakenOut(box))) return box.copy(children = children,
            properties = box.properties.filterNot { it.type == "Display" } + IRProperty("Display", JsonPrimitive("BLOCK")))
        val drops = isPart && box.properties.any { it.type in LIMITS }
        // The same instance when nothing changes, which is nearly always.
        if (!drops && (children == null || children.indices.all { children[it] === box.children!![it] })) return box
        return box.copy(children = children, properties = if (drops) box.properties.filterNot { it.type in LIMITS } else box.properties)
    }

    private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")

    private fun isTakenOut(box: IRComponent): Boolean =
        word(box, "Position") in setOf("ABSOLUTE", "FIXED") || word(box, "Float").let { it != null && it != "NONE" }

    private fun word(box: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(box.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}
