package com.styleconverter.runtime.table

// Wave 57 (lane L11, U6) — border conflict resolution of the collapsing model
// (CSS 2.1 §17.6.2.1) for the tables TableSpanGrid places. Wave 58 (L7 U2): also
// for a table without a span, and with the borders of rows, groups and columns.
//
// All boxes that touch a line and, on the outside, the table compete for it.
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
import kotlinx.serialization.json.JsonObject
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
     * Did [resolve] write this table? Its zero spacing says so, and nothing on the
     * wire does: TableSpanGrid then places it without a span.
     */
    fun isResolved(table: IRComponent): Boolean =
        ((table.properties.lastOrNull { it.type == "BorderSpacing" }?.data as? JsonObject)
            ?.get("lines") as? JsonPrimitive)?.content == "resolved"

    /**
     * May the row, group or column box [c] be reduced to its borders? Anything that
     * paints, positions or sizes would be lost with the box.
     */
    private fun isBorderBand(c: IRComponent): Boolean {
        if (c.selectors.isNotEmpty() || c.media.isNotEmpty()) return false
        // A row height counts when no cell says its own (§17.5.3): not modelled.
        val cells = c.children.orEmpty().flatMap { child ->
            if (TableBoxTree.roleOf(child, useUaTagDefaults = true) == TableBoxTree.Role.ROW) child.children.orEmpty()
            else listOf(child)
        }
        val sized = cells.isNotEmpty() && cells.all { cell -> cell.properties.any { it.type == "Height" } }
        return c.properties.all { p ->
            val word by lazy { ValueExtractors.extractKeyword(p.data)?.uppercase() }
            when (p.type) {
                "Width", "Height" -> sized                                  // a baked copy of what the cells say
                "Position" -> word == "STATIC"
                "OverflowX", "OverflowY" -> word == "VISIBLE"
                "BackgroundColor" -> ValueExtractors.extractColor(p.data)?.alpha == 0f  // surely transparent
                "Display", "BoxSizing", "WillChange", "VerticalAlign" -> true
                // Neither padding nor margin applies to these boxes (§8.3, §8.4).
                // Wave 60, round 7: `tr { cursor: pointer }`, a row that counts.
                else -> BORDER.matches(p.type) || TableSpanGrid.paintsNothing(p) || p.type.startsWith("Padding") || p.type.startsWith("Margin")
            }
        }
    }

    /**
     * [source] with resolved borders, or the same instance: not collapsing, borders
     * that CollapsedTableGeometry already shares, or a case one border per cell side
     * cannot express. The result is a separated table, so it is never resolved twice.
     */
    fun resolve(source: IRComponent): IRComponent = if (keyword(source, "Direction") == "RTL") MirroredTable.resolve(source) else resolve(source, always = false)

    /** @param always also where the overlap of equal borders would do: that path does not know the other direction. */
    internal fun resolve(source: IRComponent, always: Boolean): IRComponent {
        val collapse = ValueExtractors.extractKeyword(
            source.properties.lastOrNull { it.type == "BorderCollapse" }?.data)?.uppercase()
        if (collapse != "COLLAPSE") return source                                       // the cheap test first
        val table = TableRowStyles.onCells(CollapsedTableBands.withRows(source))
        val grid = TableSpanGrid.slots(table, ::isBorderBand) ?: return source
        // One border everywhere and no span: the overlap draws that already, unless the
        // columns have to be found (wave 59).
        val spans = TableSpanGrid.hasSpan(grid)
        if (!always && !spans && !TableSharedColumns.fromText(table, grid) && CollapsedTableGeometry.overlapPx(table) > 0.0) return source
        val own = SIDES.associateWith { edge(table, it) }
        // A baked `0px none` is no frame.
        val framed = own.values.any { it != null && it.px > 0 && it.style != "NONE" }
        // The table border lies half outside the declared width; that sum is not made here.
        if (grid.tableWidth != null && framed) return source
        val at = HashMap<Pair<Int, Int>, TableSpanGrid.Cell>()                          // slot → cell
        for (c in grid.cells) for (y in c.row until c.row + c.rowSpan)
            for (x in c.col until c.col + c.colSpan) at[y to x] = c
        // An empty slot at the edge would leave a gap in the table's own border.
        if (framed && at.size != grid.rows * grid.cols) return source
        val resolved = grid.cells.associate { c ->
            c.component.id to SIDES.associateWith { side ->
                line(grid, at, c, side, own.getValue(side)) ?: return source
            }
        }
        // No line at all: nothing collapses, and the table keeps its ordinary path.
        if (!spans && resolved.values.none { edges -> edges.values.any { it.px > 0 } }) return source
        // Cells stand on one left and one upper line: unequal outer borders would shift them.
        if (grid.cells.filter { it.col == 0 }.distinctBy { resolved.getValue(it.component.id).getValue("Left").px }.size > 1 ||
            grid.cells.filter { it.row == 0 }.distinctBy { resolved.getValue(it.component.id).getValue("Top").px }.size > 1) return source
        return table.copy(
            properties = table.properties.filterNot { BORDER.matches(it.type) || it.type in SPACING } +
                IRProperty("BorderSpacing", buildJsonObject {
                    put("type", "single"); put("px", 0.0); put("lines", "resolved") }),
            children = table.children
                ?.filter { TableBoxTree.roleOf(it, useUaTagDefaults = true) != TableBoxTree.Role.NONE }  // a column has no box (§17.2)
                ?.map { withBorders(it, resolved, align = null) },
        )
    }

    /** The border [cell] draws on [side]: the winner, if this cell owns the line; null when the line is not uniform. */
    private fun line(
        grid: TableSpanGrid.Grid, at: Map<Pair<Int, Int>, TableSpanGrid.Cell>,
        cell: TableSpanGrid.Cell, side: String, tableEdge: Edge?,
    ): Edge? {
        val rows = cell.row until cell.row + cell.rowSpan
        val cols = cell.col until cell.col + cell.colSpan
        val horizontal = side == "Top" || side == "Bottom"
        val last = if (horizontal) grid.rows else grid.cols                             // the table's far line
        val n = when (side) {                                                           // the line's number
            "Top" -> cell.row
            "Bottom" -> cell.row + cell.rowSpan
            "Left" -> cell.col
            else -> cell.col + cell.colSpan
        }
        val leads = side == "Right" || side == "Bottom"                                 // this cell is left of / above the line
        val across = SIDES[(SIDES.indexOf(side) + 2) % 4]                               // the neighbour's facing side
        val mine = edge(cell.component, side)
        val beyond = if (leads) n else n - 1                                            // the track across the line
        var owned = true                                                                // no neighbour draws it
        val winners = (if (horizontal) cols else rows).map { i ->
            val other = at[if (horizontal) beyond to i else i to beyond]
            if (other != null) owned = false
            val facing = other?.let { edge(it.component, across) }
            // Rule 4: cells, rows, row groups, columns, column groups, the table.
            var best = if (leads) winner(mine, facing) else winner(facing, mine)
            val bands = if (horizontal) grid.bands.onHorizontal(n, i, last) else grid.bands.onVertical(n, i, last)
            for ((box, face) in bands) best = winner(best, edge(box, face))
            if (n == 0 || n == last) best = winner(best, tableEdge)
            best ?: NOTHING
        }.distinct()
        val line = winners.singleOrNull() ?: return null
        if (owned) return line                                                          // the whole line is this cell's
        return if (leads) line else NOTHING                                             // one owner per line
    }

    private fun keyword(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()

    /** No border on this line. */
    private val NOTHING = Edge(0.0, "NONE", null)

    /** The declarations of the collapsing model that end with this rewrite. */
    private val SPACING = setOf("BorderCollapse", "BorderSpacing")

    /**
     * [box] with the borders of [resolved] on every cell below it. The boxes between
     * table and cell keep their display only; their `vertical-align` goes to the
     * cells (HTML §15.3.8: `td { vertical-align: inherit }`).
     */
    private fun withBorders(box: IRComponent, resolved: Map<String, Map<String, Edge>>, align: IRProperty?): IRComponent {
        val own = box.properties.lastOrNull { it.type == "VerticalAlign" } ?: align
        val edges = resolved[box.id]
            ?: return box.copy(properties = box.properties.filter { it.type == "Display" },
                children = box.children?.map { withBorders(it, resolved, own) })
        val borders = edges.filterValues { it.px > 0 }.flatMap { (side, e) ->
            listOfNotNull(
                IRProperty("Border${side}Width", buildJsonObject { put("px", e.px) }),
                IRProperty("Border${side}Style", JsonPrimitive(e.style)),
                e.color?.let { IRProperty("Border${side}Color", it) },                  // absent: currentColor
            )
        }
        return box.copy(properties = box.properties.filterNot { BORDER.matches(it.type) || it.type == "VerticalAlign" } +
            listOfNotNull(own) + borders)
    }
}
