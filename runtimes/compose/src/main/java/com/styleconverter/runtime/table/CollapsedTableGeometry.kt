package com.styleconverter.runtime.table

// Wave 56 (lane L14, U2) — the geometry of `border-collapse: collapse`
// (CSS 2.1 §17.6.2) that the table path did not model. Three facts:
//
//  1. Neighbouring cells SHARE one border. Each cell carries its whole border
//     on the wire, so a grid line was drawn twice: border-collapse-empty-cell
//     had 20 px lines where Chrome has 10. Moving every following track back by
//     one border width lays the two copies on top of each other.
//  2. A table column box is never drawn as a box (§17.2, css-tables-3 §2.1).
//     A post-load capture bakes `display: table-column` and a size onto <col>,
//     and the size then took the place of a row
//     (border-collapse-dynamic-col-001).
//  3. The table's own border lies half inside its width: the table box is the
//     width plus HALF of each border (border-collapse-dynamic-oof: 50 px wide,
//     50 px borders, 100 px outside).
//
// Conflict resolution between DIFFERENT borders (§17.6.2.1) is not modelled:
// the overlap is only used where every cell has the same border, because there
// the painting order cannot show. Twin of the iOS CollapsedTableGeometry.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object CollapsedTableGeometry {

    /** The four physical sides, as the wire names them. */
    private val SIDES = listOf("Top", "Right", "Bottom", "Left")

    /** Border styles that draw nothing, whatever the width says. */
    private val UNPAINTED = setOf("NONE", "HIDDEN")

    /** One painted border: what two neighbours must agree on to be one line. */
    private data class Edge(val px: Double, val style: String, val color: JsonElement?)

    /** The value of [type] on [c] (last one wins, as in the cascade). */
    private fun value(c: IRComponent, type: String): JsonElement? =
        c.properties.lastOrNull { it.type == type }?.data

    /** An enum value in the wire's upper-case, underscore spelling. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(value(c, type))?.uppercase()?.replace('-', '_')

    /** A definite pixel length, or null (absent, %, auto …). */
    private fun px(c: IRComponent, type: String): Double? =
        ValueExtractors.extractDp(value(c, type))?.value?.toDouble()

    /** The border of [c] on [side], or null when that side draws nothing. */
    private fun edge(c: IRComponent, side: String): Edge? {
        val style = keyword(c, "Border${side}Style") ?: return null     // initial style: none
        if (style in UNPAINTED) return null                             // declared, still unpainted
        val width = px(c, "Border${side}Width") ?: return null          // unknown width: never guess
        return Edge(width, style, value(c, "Border${side}Color")).takeIf { width > 0.0 }
    }

    /** Does [c] draw a border on any side? */
    private fun hasBorder(c: IRComponent): Boolean = SIDES.any { edge(c, it) != null }

    /** Is [c] a table (declared, or an HTML <table>) in the collapsing model? */
    private fun collapses(c: IRComponent): Boolean =
        keyword(c, "BorderCollapse") == "COLLAPSE" &&
            TableBoxTree.roleOf(c, useUaTagDefaults = true) == TableBoxTree.Role.TABLE

    /**
     * The width every following row and cell moves back, in px; 0 when the
     * cells do not all share one border (or there is nothing to share).
     */
    fun overlapPx(table: IRComponent): Double {
        if (!collapses(table) || hasBorder(table)) return 0.0           // own border: a §17.6.2.1 conflict
        val rows = TableBoxTree.rowsOf(table.children, useUaTagDefaults = true)
        if (rows.any(::hasBorder)) return 0.0                           // the same conflict, one level down
        val cells = rows.flatMap { it.children.orEmpty() }
        if (cells.size < 2) return 0.0                                  // one cell shares with nobody
        if (cells.any { TableBoxTree.roleOf(it, useUaTagDefaults = true) != TableBoxTree.Role.CELL }) return 0.0
        val first = edge(cells.first(), "Top") ?: return 0.0            // the one border all must have
        val uniform = cells.all { c -> SIDES.all { edge(c, it) == first } }
        return if (uniform) first.px else 0.0
    }

    /** A box that DECLARES `display: table-column` / `-group`: fact 2 above. */
    fun isDeclaredColumn(c: IRComponent): Boolean =
        keyword(c, "Display") in setOf("TABLE_COLUMN", "TABLE_COLUMN_GROUP")

    /**
     * Fact 3: a collapsing table with its own border and a definite content-box
     * size, rewritten to the border-box size CSS gives it. Every other component
     * comes back as the same instance.
     */
    fun withHalvedOwnBorder(c: IRComponent): IRComponent {
        if (!collapses(c) || keyword(c, "BoxSizing") != "CONTENT_BOX" || !hasBorder(c)) return c
        val width = px(c, "Width") ?: return c                          // auto width: the content decides
        val height = px(c, "Height") ?: return c
        val b = SIDES.associateWith { edge(c, it)?.px ?: 0.0 }
        val replaced = mapOf(
            "Width" to length(width + (b.getValue("Left") + b.getValue("Right")) / 2),
            "Height" to length(height + (b.getValue("Top") + b.getValue("Bottom")) / 2),
            "BoxSizing" to JsonPrimitive("BORDER_BOX"),                 // the sums above are outer sizes
        )
        return c.copy(properties = c.properties.map { p ->
            replaced[p.type]?.let { IRProperty(p.type, it) } ?: p       // order and the rest untouched
        })
    }

    /** One pixel length in the converter's own shape. */
    private fun length(px: Double): JsonElement = buildJsonObject { put("type", "length"); put("px", px) }
}
