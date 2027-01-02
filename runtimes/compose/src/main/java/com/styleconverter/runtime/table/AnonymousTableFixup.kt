package com.styleconverter.runtime.table

// Wave 56 (lane L14, U3) — the anonymous table boxes of CSS 2.1 §17.2.1 /
// css-tables-3 §2.2 around table parts that have no table.
//
// `display: table-cell` boxes directly in a block or inline parent get an
// anonymous row and table around them, so they sit side by side and size like
// cells. Without it each part is laid out as a block of its own: the css-tables
// fixup-dynamic-anonymous-* pages put two 100x50 row groups next to each other
// instead of on top of each other, and lost the second of two cells.
//
// Only a parent whose WHOLE in-flow content is table parts is rewritten: a mix
// of parts and ordinary boxes needs line layout around the anonymous table.
// The synthetic boxes carry TableBodyForest.ANONYMOUS_ROLE, so they paint no
// demo cell stroke and their columns take their content width (TableCellHug).
// Twin of the iOS AnonymousTableFixup.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

object AnonymousTableFixup {

    /** The parts that need a table around them (a lone caption never occurs). */
    private val LOOSE = setOf(TableBoxTree.Role.ROW_GROUP, TableBoxTree.Role.ROW, TableBoxTree.Role.CELL)

    /**
     * Parents that are left alone although they are no table: flex and grid
     * containers turn a table part into a block item (css-display-3 §2.7), and
     * `contents` / `none` have no box to hold a table.
     */
    private val NO_FIXUP = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID", "CONTENTS", "NONE")

    /** The parent's own display in the wire's spelling, or null when undeclared. */
    private fun display(c: IRComponent): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Display" }?.data)
            ?.uppercase()?.replace('-', '_')

    /** Out of flow (§9.3): such a box never ends up inside the anonymous table. */
    internal fun isOutOfFlow(c: IRComponent): Boolean =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Position" }?.data)
            ?.uppercase() in setOf("ABSOLUTE", "FIXED")

    /** One generated box named after its parent, marked as anonymous. */
    private fun anonymous(parent: IRComponent, suffix: String, display: String, kids: List<IRComponent>) =
        IRComponent(
            id = parent.id + suffix, name = parent.name + suffix,
            properties = listOf(IRProperty("Display", JsonPrimitive(display))),
            children = kids, role = TableBodyForest.ANONYMOUS_ROLE,
        )

    /** Every run of consecutive cells in [kids] wrapped in one anonymous row (§17.2.1 rule 2). */
    private fun rowsAround(parent: IRComponent, kids: List<IRComponent>): List<IRComponent> {
        val out = mutableListOf<IRComponent>()                          // the finished list, in order
        val run = mutableListOf<IRComponent>()                          // the open run of cells
        fun close() {                                                   // ends the open run, if any
            if (run.isEmpty()) return
            out += anonymous(parent, "#row${out.size}", "TABLE_ROW", run.toList())
            run.clear()
        }
        for (kid in kids) {
            if (TableBoxTree.roleOf(kid) == TableBoxTree.Role.CELL) run += kid else { close(); out += kid }
        }
        close()                                                         // the last run has no successor
        return out
    }

    /**
     * §17.2.1 rule 2 one level up: a table whose children are all cells gets the
     * row they lack. Without it TableBoxTree.consumableRowList declines the
     * table and its border-spacing is lost
     * (height-distribution/percentage-sizing-of-table-cell-007 sat 2 px too far
     * up and left). A table without spacing (the initial value, and the collapsing
     * model) is rewritten only when a cell holds nothing but text: the block path
     * draws a cell with boxes in its place, but took one of text for a row without
     * cells and drew nothing (wave 61: `display: table` around one `table-cell`).
     * Compose only — the iOS tracks place a cell directly in the table.
     */
    private fun withRowForDirectCells(table: IRComponent, children: List<IRComponent>): IRComponent {
        val spacing = TableSeparatedTracks.usedSpacing(table.properties.map { it.type to it.data }, table._tag)
        val flow = children.filterNot(::isOutOfFlow)
        if ((spacing == null || spacing == TableSeparatedTracks.Spacing.ZERO) && flow.none(::isTextCell)) return table
        // The HTML tag counts here: the parser does leave a <td> directly in a <table> on this wire.
        if (flow.isEmpty() ||
            flow.any { TableBoxTree.roleOf(it, useUaTagDefaults = true) != TableBoxTree.Role.CELL }) return table
        return table.copy(children =
            listOf(anonymous(table, "#row", "TABLE_ROW", flow)) + children.filter(::isOutOfFlow))
    }

    /** A cell by `display` with a text and no boxes. */
    private fun isTextCell(c: IRComponent) =
        TableBoxTree.roleOf(c) == TableBoxTree.Role.CELL && !c._text.isNullOrBlank() && c.children.isNullOrEmpty()

    /** [component] with its loose table parts wrapped, or the same instance. */
    fun resolve(component: IRComponent): IRComponent {
        val children = component.children ?: return component
        if (TableBoxTree.roleOf(component, useUaTagDefaults = true) == TableBoxTree.Role.TABLE) {
            return withRowForDirectCells(component, children)
        }
        // A row group or row is a proper parent of table parts; a cell is out of scope.
        if (TableBoxTree.roleOf(component, useUaTagDefaults = true) != TableBoxTree.Role.NONE) return component
        if (display(component) in NO_FIXUP) return component
        if (!component._text.isNullOrBlank()) return component          // text beside parts: line layout
        val flow = children.filterNot(::isOutOfFlow)
        // DECLARED displays only: an HTML parser never leaves a bare <td> without its table.
        if (flow.size < 2 || flow.any { TableBoxTree.roleOf(it) !in LOOSE }) return component
        // A row group may itself hold loose cells: they need a row too.
        val parts = flow.map { part ->
            if (TableBoxTree.roleOf(part) != TableBoxTree.Role.ROW_GROUP) part
            else part.copy(children = rowsAround(part, part.children.orEmpty()))
        }
        val table = anonymous(component, "#table", "TABLE", rowsAround(component, parts))
        // The table stands where its first part stood; out-of-flow boxes keep their order.
        val at = children.indexOfFirst { !isOutOfFlow(it) }
        return component.copy(children = children.take(at) + table + children.drop(at).filter(::isOutOfFlow))
    }
}
