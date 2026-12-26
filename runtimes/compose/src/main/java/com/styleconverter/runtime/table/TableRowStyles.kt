package com.styleconverter.runtime.table

// Wave 59 (lane L9) — a coloured header row, a striped table, `thead { color }`.
//
// TableSpanGrid has cells but no boxes for the rows and groups, and refused every table with
// a style on one. What such a box says reaches the picture only through its cells: its
// background is painted behind them and nowhere else (CSS 2.1 §17.5.1), and its text
// properties are inherited. So the cells take it over, unless they say something of their own.
//
// Twin of the iOS TableRowStyles.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

object TableRowStyles {

    /** Inherited text properties, and `vertical-align`, which HTML §15.3.8 makes a cell inherit. */
    private val TEXT = setOf("Color", "FontFamily", "FontStyle", "FontWeight", "FontSize", "TextAlign", "TextTransform",
        "WhiteSpace", "VerticalAlign")
    private const val PAINT = "BackgroundColor"

    /** [table] with those declarations on its cells; the same instance when there are none, or one that cannot move. */
    fun onCells(table: IRComponent): IRComponent {
        val kids = table.children ?: return table
        if (kids.none { carries(it) || it.children.orEmpty().any(::carries) }) return table
        return table.copy(children = kids.map { box ->
            when (TableBoxTree.roleOf(box, useUaTagDefaults = true)) {
                TableBoxTree.Role.ROW -> row(box, emptyList())
                TableBoxTree.Role.ROW_GROUP -> stripped(box).copy(children = box.children?.map { row(it, moving(box)) ?: return table })
                else -> box
            } ?: return table
        })
    }

    private fun carries(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true).let {
        it == TableBoxTree.Role.ROW || it == TableBoxTree.Role.ROW_GROUP } && moving(c).isNotEmpty()

    /** An `em` size counts from the box that says it: it stays, and the table keeps its path. */
    private fun moving(c: IRComponent) = c.properties.filter {
        (it.type == PAINT && alpha(it) != 0f) || it.type in TEXT && (it.type != "FontSize" || ValueExtractors.extractDp(it.data) != null) }

    /** Unreadable (`currentColor`) counts as translucent. */
    private fun alpha(p: IRProperty): Float = ValueExtractors.extractColor(p.data)?.alpha ?: 0.5f

    private fun stripped(c: IRComponent) = moving(c).let { gone -> c.copy(properties = c.properties.filterNot { it in gone }) }

    /** The row with its own declarations and those of its group on its cells, or null: two paints lie on each other. */
    private fun row(row: IRComponent, above: List<IRProperty>): IRComponent? {
        val given = over(moving(row), above) ?: return null
        return stripped(row).copy(children = row.children?.map { cell ->
            // The browser's sheet makes a header cell bold whatever its row says.
            val handed = if (cell._tag?.lowercase() == "th") given.filter { it.type != "FontWeight" } else given
            cell.copy(properties = over(cell.properties, handed) ?: return null)
        })
    }

    /** [own] and what it leaves of [under]; null when a translucent [own] background lies on another. */
    private fun over(own: List<IRProperty>, under: List<IRProperty>): List<IRProperty>? {
        val paint = own.lastOrNull { it.type == PAINT }?.let(::alpha) ?: 0f
        if (paint > 0f && paint < 1f && under.any { it.type == PAINT }) return null
        val kept = if (paint == 0f && under.any { it.type == PAINT }) own.filter { it.type != PAINT } else own
        return under.filter { u -> kept.none { it.type == u.type } } + kept
    }
}
