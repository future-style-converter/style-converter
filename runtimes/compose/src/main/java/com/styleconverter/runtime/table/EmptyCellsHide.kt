package com.styleconverter.runtime.table

// Wave 60, round 8 — `empty-cells: hide` (CSS 2.2 §17.6.1.1): with separated borders a cell without content paints
// neither its background nor its borders; it keeps its place and its size. The property inherits from the table.
// Twin: EmptyCellsHide.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object EmptyCellsHide {

    private const val COLLAPSES = " \t\n\u000C\r"
    private val PAINTED = setOf("BackgroundColor", "BackgroundImage")
    private val COLORS = listOf("BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor")
    private val CLEAR = JsonObject(mapOf("srgb" to JsonObject(listOf("r", "g", "b", "a").associateWith { JsonPrimitive(0) })))

    private fun word(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() }

    /** [table] with its empty cells unpainted, or the same instance (nearly always). */
    fun applied(table: IRComponent): IRComponent {
        if (!declares(table) || word(table, "BorderCollapse") == "COLLAPSE") return table
        return table.copy(children = table.children?.map { walk(it, word(table, "EmptyCells") == "HIDE") })
    }

    private fun declares(c: IRComponent): Boolean =
        c.properties.any { it.type == "EmptyCells" } || c.children.orEmpty().any { isPart(it) && declares(it) }

    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)
    private fun isPart(c: IRComponent) = role(c) in setOf(TableBoxTree.Role.ROW, TableBoxTree.Role.ROW_GROUP, TableBoxTree.Role.CELL)

    private fun walk(c: IRComponent, inherited: Boolean): IRComponent {
        if (!isPart(c)) return c
        val hides = word(c, "EmptyCells")?.let { it == "HIDE" } ?: inherited
        if (role(c) != TableBoxTree.Role.CELL) return c.copy(children = c.children?.map { walk(it, hides) })
        // Only white space that collapses away counts as nothing; U+00A0 does not (css-text-3 §4.1.1).
        val isEmpty = c._text.orEmpty().all { it in COLLAPSES } && c.children.isNullOrEmpty() && c.pseudos.isNullOrEmpty()
        if (!hides || !isEmpty) return c
        return c.copy(properties = c.properties.filterNot { it.type in PAINTED || it.type in COLORS } + COLORS.map { IRProperty(it, CLEAR) })
    }
}
