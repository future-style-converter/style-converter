package com.styleconverter.runtime.table

// Wave 64 — `display: table` is an old way to make a box as wide as its content (`body { display: table; margin: auto }`),
// and what stands in such a box are ordinary boxes. CSS 2.1 §17.2.1 rule 2 puts each run of them into one anonymous cell,
// and the cells into one anonymous row. Without it the table had no cell to measure and was drawn empty.
// Twin: OwnCell.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object OwnCell {
    /** [table] with the cells and rows its own boxes lack, and no margins on its cells, or the same instance. */
    fun applied(table: IRComponent): IRComponent =
        if (TableBoxTree.roleOf(table, useUaTagDefaults = true) != TableBoxTree.Role.TABLE) table else marginless(withCells(table))

    /** CSS 2.1 §8.3: margins do not apply to a cell. `margin-top: -15px` moved one over the text above the table. */
    private fun marginless(box: IRComponent): IRComponent {
        val children = box.children ?: return box
        val bare = children.map { child -> when (TableBoxTree.roleOf(child, useUaTagDefaults = true)) {
            TableBoxTree.Role.CELL -> if (isLoose(child) || child.properties.none { it.type in TableBodyForest.MARGIN_TYPES }) child
                else child.copy(properties = child.properties.filterNot { it.type in TableBodyForest.MARGIN_TYPES })
            TableBoxTree.Role.ROW, TableBoxTree.Role.ROW_GROUP -> marginless(child)
            else -> child
        } }
        return if (bare.indices.all { bare[it] === children[it] }) box else box.copy(children = bare)
    }

    /** Its own text stays with it: that is a cell already. */
    private fun withCells(table: IRComponent): IRComponent {
        if (TableBoxTree.roleOf(table) != TableBoxTree.Role.TABLE || !table._text.isNullOrBlank()) return table
        // An HTML <table> cannot hold them: the parser moves them out.
        if (table._tag?.lowercase() == "table") return table
        val children = table.children.orEmpty()
        if (children.none(::isOrdinary)) return table

        val out = mutableListOf<IRComponent>()
        val row = mutableListOf<IRComponent>()
        val cell = mutableListOf<IRComponent>()
        fun closeCell() {
            if (cell.isNotEmpty()) row += made(table, "#cell${out.size}-${row.size}", "TABLE_CELL", cell.toList())
            cell.clear()
        }
        fun closeRow() {
            closeCell()
            if (row.isNotEmpty()) out += made(table, "#row${out.size}", "TABLE_ROW", row.toList())
            row.clear()
        }
        for (child in children) when {
            isLoose(child) || isBoxless(child) -> out += child
            isOrdinary(child) -> cell += spaceless(child)
            TableBoxTree.roleOf(child, useUaTagDefaults = true) == TableBoxTree.Role.CELL -> { closeCell(); row += child }
            else -> { closeRow(); out += child }
        }
        closeRow()
        return table.copy(children = out)
    }

    /** The children of [table] as the document has them: through the row and the cell made here. */
    fun written(table: IRComponent): List<IRComponent> = table.children.orEmpty().flatMap {
        if (it.isMade && keyword(it, "Display") in setOf("TABLE_ROW", "TABLE_CELL")) written(it) else listOf(it)
    }

    private fun isOrdinary(c: IRComponent): Boolean = !isLoose(c) && !isBoxless(c) &&
        TableBoxTree.roleOf(c, useUaTagDefaults = true) in setOf(TableBoxTree.Role.NONE, TableBoxTree.Role.TABLE) &&
        keyword(c, "Display") != "CONTENTS"

    /** Nothing of it is drawn, so the boxes before and after it share a cell: a hidden menu between two paragraphs. */
    private fun isBoxless(c: IRComponent): Boolean =
        keyword(c, "Display") in setOf("NONE", "TABLE_COLUMN", "TABLE_COLUMN_GROUP") || TableBoxTree.generatesNoBoxes(c._tag)

    /** Out of flow: such a box is in no cell. */
    private fun isLoose(c: IRComponent): Boolean = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    /** A browser drops the blanks between the boxes of a table before it makes the cell. */
    private fun spaceless(c: IRComponent): IRComponent = if (c.role == "ws-after") c.copy(role = null) else c

    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    private fun made(table: IRComponent, suffix: String, display: String, kids: List<IRComponent>) = IRComponent(
        id = table.id + suffix, name = table.name + suffix, properties = listOf(IRProperty("Display", JsonPrimitive(display))),
        children = kids, role = TableBodyForest.ANONYMOUS_ROLE, isMade = true)
}
