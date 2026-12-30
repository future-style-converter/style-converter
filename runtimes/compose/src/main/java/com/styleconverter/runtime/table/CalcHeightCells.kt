package com.styleconverter.runtime.table

// Wave 57 (lane L10, U6) — a table whose cells all declare a height in px well over
// their line and hold one line of text (css-values/calc-height-table-1). Three rules of
// CSS 2.1 were missing on it:
//
//  1. §17.5.3: the height of a row or row group is a MINIMUM. The row group's
//     own 500 px cut a two-row table to one row on iOS.
//  2. §17.5.2.2: a column of an auto-width table is as wide as its content. On
//     Android the first cell took the whole row and the second was lost
//     (TableCellHug.chrome asks [isRewritten]).
//  3. HTML's UA sheet gives cells `vertical-align: middle`: the text stands in
//     the middle of its 500 px, not at the top.
//
// Rule 3 is written as the box css-tables-3 describes in other words: the cell's
// text moves into one anonymous flex box of the cell's height that centres it
// (ChildlessFlexText already draws that on both runtimes).
//
// SCOPE. `calc(500px)` is 500px (wave 61, ComputedLengths), so the size has to say it: only
// cells more than two font sizes high. A cell whose height was read back from the page is as
// high as its line, and the three rules would change nothing there but the rounding.
// Capture-gated by the caller.
// Twin of the iOS CalcHeightCells.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

object CalcHeightCells {

    /** The suffix of the generated box: how a rewritten table is recognised. */
    private const val SUFFIX = "#middle"

    /** Is [name] the name of the generated box? ColumnText asks. */
    fun isGenerated(name: String): Boolean = name.endsWith(SUFFIX)

    /** Declarations that pick another width or another place for the text. */
    private val BAILS = setOf("Width", "MinWidth", "MaxWidth", "VerticalAlign", "TableLayout", "WritingMode", "BoxSizing")

    /** Declared display first, HTML tag second: the reading of the whole table path. */
    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

    /** The px of a Height that leaves room around one line, or null for every other height. */
    private fun roomyPx(c: IRComponent): Double? {
        fun px(type: String) = ((c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull
        return px("Height")?.takeIf { it > 2 * (px("FontSize") ?: 16.0) }
    }

    /** The table's rows through its row groups, null when something else is in there. */
    private fun rowsOf(table: IRComponent): List<IRComponent>? = table.children.orEmpty()
        .flatMap { if (role(it) == TableBoxTree.Role.ROW_GROUP) it.children.orEmpty() else listOf(it) }
        .takeIf { rows -> rows.isNotEmpty() && rows.all { role(it) == TableBoxTree.Role.ROW } }

    /** Is [cell] one line of text in a much higher cell, with nothing that places it? */
    private fun isPlainCell(cell: IRComponent): Boolean =
        role(cell) == TableBoxTree.Role.CELL && cell._tag in setOf("td", "th") && roomyPx(cell) != null &&
            !cell._text.isNullOrBlank() && cell.children.isNullOrEmpty() && cell.runs.isNullOrEmpty() &&
            cell.pseudos == null && cell.properties.none { it.type in BAILS }

    /** Does the rule hold for all of [table]? One foreign cell and the table keeps its layout. */
    private fun applies(table: IRComponent): Boolean {
        if (role(table) != TableBoxTree.Role.TABLE) return false
        val rows = rowsOf(table) ?: return false
        val cells = rows.flatMap { it.children.orEmpty() }
        if (cells.isEmpty() || !cells.all(::isPlainCell)) return false
        // The collapsing model shares borders; a declared size or alignment above the cells wins over the rule.
        val above = listOf(table) + table.children.orEmpty() + rows
        return ValueExtractors.extractKeyword(table.properties.lastOrNull { it.type == "BorderCollapse" }?.data)
            ?.uppercase() != "COLLAPSE" && above.none { c -> c.properties.any { it.type in BAILS } }
    }

    /** Did [resolve] rewrite [table]? Its columns then take their content width. */
    fun isRewritten(table: IRComponent): Boolean = rowsOf(table)?.firstOrNull()
        ?.children?.firstOrNull()?.children?.singleOrNull()?.id?.endsWith(SUFFIX) == true

    /** [table] with the three rules applied, or the same instance. */
    fun resolve(table: IRComponent): IRComponent = if (applies(table)) rewritten(table, isTable = true) else table

    /** group → row → cell; a group or row loses the height its cells already exceed (rule 1). */
    private fun rewritten(c: IRComponent, isTable: Boolean = false): IRComponent = when {
        role(c) == TableBoxTree.Role.CELL -> withMiddleText(c)
        isTable -> c.copy(children = c.children?.map { rewritten(it) })  // the table's own wires stay
        else -> c.copy(properties = c.properties.filterNot { it.type == "Height" },
            children = c.children?.map { rewritten(it) })
    }

    /** Rule 3: the text in a centring box of the cell's height; the cell wraps that box. */
    private fun withMiddleText(cell: IRComponent): IRComponent {
        val height: JsonElement = JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(roomyPx(cell))))
        val box = com.styleconverter.runtime.typography.inline.TextRanges.taken(source = cell, box = IRComponent(
            id = cell.id + SUFFIX, name = cell.name + SUFFIX, _text = cell._text,
            properties = listOf(IRProperty("Display", JsonPrimitive("FLEX")),
                IRProperty("AlignItems", JsonPrimitive("CENTER")), IRProperty("Height", height))))
        return cell.copy(_text = null, children = listOf(box),
            properties = cell.properties.filterNot { it.type == "Height" })
    }
}
