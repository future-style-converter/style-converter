package com.styleconverter.runtime.table

// Wave 57 (lane L11, U6) — border conflict resolution of the collapsing model
// (CSS 2.1 §17.6.2.1) for the tables TableSpanGrid places.
//
// Two neighbours and, on the outside, the table compete for every grid line.
// Each box used to draw its own: css-tables/border-conflict-resolution showed
// the red, dotted and dashed borders that lose. The rewrite hands every cell the
// WINNER of each side and turns the table into a separated one with no spacing
// and no border of its own. Every line belongs to ONE cell, whole: the one left of
// or above it. (CSS splits it half and half; the content stands at the same place
// either way, and one owner draws the crossings without a step.)
//
// Twin of the iOS CollapsedBorderConflict.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object CollapsedBorderConflict {

    /** One declared border. [style] NONE draws nothing and loses to everything. */
    data class Edge(val px: Double, val style: String, val color: JsonElement?)

    /** §17.6.2.1 rule 3: the order of the styles at equal width, strongest first. */
    private val STYLE_ORDER =
        listOf("DOUBLE", "SOLID", "DASHED", "DOTTED", "RIDGE", "OUTSET", "GROOVE", "INSET")

    /** The four physical sides, as the wire names them. */
    private val SIDES = listOf("Top", "Right", "Bottom", "Left")

    /** What resolve() replaces on the table and on every cell. */
    private val BORDER = Regex("^Border(Top|Right|Bottom|Left)(Width|Style|Color)$")

    /**
     * §17.6.2.1. [stronger] is the edge the rules prefer when nothing else
     * decides: the cell before the table, the left or upper cell before the other.
     */
    fun winner(stronger: Edge?, weaker: Edge?): Edge? {
        if (stronger?.style == "HIDDEN" || weaker?.style == "HIDDEN") return HIDDEN     // rule 1
        val a = stronger?.takeIf { it.style in STYLE_ORDER && it.px > 0 }               // rule 2: none loses
        val b = weaker?.takeIf { it.style in STYLE_ORDER && it.px > 0 }
        if (a == null || b == null) return a ?: b
        if (a.px != b.px) return if (a.px > b.px) a else b                              // rule 3: the wider
        // Rule 3 again: the style; rule 4: the stronger origin or position.
        return if (STYLE_ORDER.indexOf(b.style) < STYLE_ORDER.indexOf(a.style)) b else a
    }

    /** `border-style: hidden` won: the line is not drawn, whoever else asks for it. */
    private val HIDDEN = Edge(0.0, "HIDDEN", null)

    /** The declared border of [c] on [side]; null when none is declared. */
    internal fun edge(c: IRComponent, side: String): Edge? {
        fun value(part: String) = c.properties.lastOrNull { it.type == "Border$side$part" }?.data
        val style = ValueExtractors.extractKeyword(value("Style"))?.uppercase() ?: return null
        // A painted style without a readable width is `medium`: 3 px (css-backgrounds-3 §3.3).
        val px = ValueExtractors.extractDp(value("Width"))?.value?.toDouble() ?: 3.0
        return Edge(px, style, value("Color"))
    }

    /**
     * [table] with resolved borders, or the same instance: not collapsing, no
     * span, or a case one border per cell side cannot express.
     */
    fun resolve(table: IRComponent): IRComponent {
        val collapse = ValueExtractors.extractKeyword(
            table.properties.lastOrNull { it.type == "BorderCollapse" }?.data)?.uppercase()
        if (collapse != "COLLAPSE") return table                                        // the cheap test first
        val grid = TableSpanGrid.of(table) ?: return table
        val own = SIDES.associateWith { edge(table, it) }
        // The table border lies half outside the declared width; that sum is not made here.
        if (grid.tableWidth != null && own.values.any { it != null }) return table
        val at = HashMap<Pair<Int, Int>, TableSpanGrid.Cell>()                          // slot → cell
        for (c in grid.cells) for (y in c.row until c.row + c.rowSpan)
            for (x in c.col until c.col + c.colSpan) at[y to x] = c
        // An empty slot at the edge would leave a gap in the table's own border.
        if (own.values.any { it != null } && at.size != grid.rows * grid.cols) return table
        val resolved = grid.cells.associate { c ->
            c.component.id to SIDES.associateWith { side ->
                side(grid, at, c, side, own.getValue(side)) ?: return table
            }
        }
        // Cells stand on one left and one upper line: unequal outer borders would shift them.
        if (grid.cells.filter { it.col == 0 }.distinctBy { resolved.getValue(it.component.id).getValue("Left").px }.size > 1 ||
            grid.cells.filter { it.row == 0 }.distinctBy { resolved.getValue(it.component.id).getValue("Top").px }.size > 1) return table
        return table.copy(
            properties = table.properties.filterNot { BORDER.matches(it.type) || it.type in SPACING } +
                IRProperty("BorderSpacing", buildJsonObject { put("type", "single"); put("px", 0.0) }),
            children = table.children?.map { withBorders(it, resolved) },
        )
    }

    /** The border [cell] draws on [side]: the winner, if this cell owns the line; null when the line is not uniform. */
    private fun side(
        grid: TableSpanGrid.Grid, at: Map<Pair<Int, Int>, TableSpanGrid.Cell>,
        cell: TableSpanGrid.Cell, side: String, tableEdge: Edge?,
    ): Edge? {
        val rows = cell.row until cell.row + cell.rowSpan
        val cols = cell.col until cell.col + cell.colSpan
        val beyond = when (side) {                                                      // the slots across the line
            "Top" -> cols.map { cell.row - 1 to it }
            "Bottom" -> cols.map { cell.row + cell.rowSpan to it }
            "Left" -> rows.map { it to cell.col - 1 }
            else -> rows.map { it to cell.col + cell.colSpan }
        }
        val outer = when (side) {
            "Top" -> cell.row == 0
            "Bottom" -> cell.row + cell.rowSpan == grid.rows
            "Left" -> cell.col == 0
            else -> cell.col + cell.colSpan == grid.cols
        }
        val mine = edge(cell.component, side)
        if (outer) return winner(mine, tableEdge) ?: NOTHING                            // the whole line is this cell's
        val leads = side == "Right" || side == "Bottom"                                 // this cell is left of / above the line
        val across = SIDES[(SIDES.indexOf(side) + 2) % 4]                               // the neighbour's facing side
        val winners = beyond.map { slot ->
            val other = at[slot]?.let { edge(it.component, across) }
            (if (leads) winner(mine, other) else winner(other, mine)) ?: NOTHING
        }.distinct()
        val line = winners.singleOrNull() ?: return null
        if (beyond.none { it in at }) return line                                       // no neighbour owns it
        return if (leads) line else NOTHING                                             // one owner per line
    }

    /** No border on this line. */
    private val NOTHING = Edge(0.0, "NONE", null)

    /** The declarations of the collapsing model that end with this rewrite. */
    private val SPACING = setOf("BorderCollapse", "BorderSpacing")

    /** [box] with the borders of [resolved] on every cell below it. */
    private fun withBorders(box: IRComponent, resolved: Map<String, Map<String, Edge>>): IRComponent {
        val edges = resolved[box.id]
            ?: return box.copy(children = box.children?.map { withBorders(it, resolved) })
        val borders = edges.filterValues { it.px > 0 }.flatMap { (side, e) ->
            listOfNotNull(
                IRProperty("Border${side}Width", buildJsonObject { put("px", e.px) }),
                IRProperty("Border${side}Style", JsonPrimitive(e.style)),
                e.color?.let { IRProperty("Border${side}Color", it) },                  // absent: currentColor
            )
        }
        return box.copy(properties = box.properties.filterNot { BORDER.matches(it.type) } + borders)
    }
}
