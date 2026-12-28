package com.styleconverter.runtime.table

// Wave 60, round 6. The shared borders of a table with `direction: rtl` (CSS 2.1 §17.6.2): its first
// column is the right one, so the line between two columns is the left border of the first of them.
// The sides change places, the borders are found as in any table, and the sides go back.
// Twin: MirroredTable.swift.

import com.styleconverter.runtime.core.ir.IRComponent

internal object MirroredTable {

    fun resolve(table: IRComponent): IRComponent {
        val direction = table.properties.filter { it.type == "Direction" }
        val turned = sides(table).let { t -> t.copy(properties = t.properties - direction.toSet()) }
        val found = CollapsedBorderConflict.resolve(turned, always = true)
        if (found === turned) return table
        return sides(found).let { it.copy(properties = it.properties + direction) }
    }

    /** Left and right borders of the table, its tracks and its cells in each other's place; what is in the cells stays. */
    private fun sides(box: IRComponent): IRComponent = box.copy(
        properties = box.properties.map { p -> when {
            p.type.startsWith("BorderLeft") -> p.copy(type = "BorderRight" + p.type.removePrefix("BorderLeft"))
            p.type.startsWith("BorderRight") -> p.copy(type = "BorderLeft" + p.type.removePrefix("BorderRight"))
            else -> p } },
        children = if (TableBoxTree.roleOf(box, useUaTagDefaults = true) == TableBoxTree.Role.CELL) box.children else box.children?.map(::sides))
}
