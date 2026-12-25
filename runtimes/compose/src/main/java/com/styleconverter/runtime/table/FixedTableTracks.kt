package com.styleconverter.runtime.table

// Wave 57 (lane L10, U1) — the tracks of a `table-layout: fixed` table that is
// larger than its content (CSS 2.1 §17.5.2.1, §17.5.3).
//
// The runtimes size a row and a cell from the content alone. A fixed table with
// a definite box gives that box away instead: without column widths the columns
// share the width equally (§17.5.2.1 rule 3), and when the table is taller than
// its rows the extra height goes to the rows (§17.5.3; css-tables-3 §3.9.2 hands
// it out in proportion to the rows' own heights). css-contain/contain-content-004
// is that table: 206x206, spacing 2, 2x2 cells of one line. Its cells were
// 20 px high, so the last two sat on a mostly empty blue square.
//
// The used track sizes are written onto the cells as ordinary border-box sizes,
// so both table paths draw them without a second size channel. Equal row heights
// are only right for rows of equal content, so everything but a cell of one line
// (one word, own or in a text-level tag) keeps the frozen layout: two words could
// wrap in a narrow column, and nothing here measures text. So does a table too low
// for a line in every row, which grows in the browser.
//
// LIMIT: the line is the reference page's 20 px; a larger font is not looked at.
// Capture-gated by the caller.
// Twin of the iOS FixedTableTracks.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.UAWidgetIntrinsics
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object FixedTableTracks {

    /** The used border-box size of every cell, in px. */
    data class Cell(val widthPx: Double, val heightPx: Double)

    /** Tags whose box is text on the cell's one line, never a block of its own. */
    private val TEXT_TAGS = setOf("span", "b", "i", "em", "strong", "a", "code", "small")

    /** Bands of the table box: they would come off its size, which nothing here models. */
    private val BANDS = listOf("Top", "Right", "Bottom", "Left")
        .flatMap { listOf("Border${it}Width", "Padding$it") }

    /** A size already on a row or cell wins over the shared one, so its table is left alone. */
    private val SIZES = setOf("Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight",
        "InlineSize", "BlockSize", "MinInlineSize", "MinBlockSize", "WritingMode")

    /** The value of [type] on [c] (last one wins, as in the cascade). */
    private fun value(c: IRComponent, type: String): JsonElement? =
        c.properties.lastOrNull { it.type == type }?.data

    /** An enum value in the wire's upper-case, underscore spelling. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(value(c, type))?.uppercase()?.replace('-', '_')

    /** A definite pixel length, or null (absent, %, auto …). */
    private fun px(c: IRComponent, type: String): Double? =
        ValueExtractors.extractDp(value(c, type))?.value?.toDouble()

    /** Declared display first, HTML tag second: the reading of the whole table path. */
    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

    /** Out of flow (§9.3): such a box adds nothing to its cell's height. */
    private fun isOutOfFlow(c: IRComponent): Boolean = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    /** At most one word, so no break point: ASCII letters and digits, or white space alone. */
    private val ONE_WORD = Regex("""[\s\u00a0]*[A-Za-z0-9]*[\s\u00a0]*""")

    /** Is the text of [c] one word or none? Runs mix text and boxes: not looked into. */
    private fun isOneWord(c: IRComponent): Boolean = c.runs == null && ONE_WORD.matches(c._text.orEmpty())

    /** One line of text: the cell's own, or one text-level child. */
    private fun isOneLine(cell: IRComponent): Boolean {
        val kids = cell.children.orEmpty().filterNot(::isOutOfFlow)
        if (!isOneWord(cell)) return false
        if (kids.isEmpty()) return true                                 // own word or nothing
        return kids.size == 1 && cell._text.isNullOrBlank() && kids[0]._tag in TEXT_TAGS && isOneWord(kids[0]) &&
            kids[0].children.isNullOrEmpty() && keyword(kids[0], "Display") in setOf(null, "INLINE")
    }

    /** The size every cell of [table] gets, or null when the table is not of the modelled kind. */
    fun cellOf(table: IRComponent): Cell? {
        // The cheap, rare test first: nearly no box declares a fixed layout.
        if (keyword(table, "TableLayout") != "FIXED" || role(table) != TableBoxTree.Role.TABLE) return null
        val width = px(table, "Width") ?: return null                   // auto width: §17.5.2.2, not this
        val height = px(table, "Height") ?: return null                 // auto height: the content decides
        if (keyword(table, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return null
        if (BANDS.any { (px(table, it) ?: 0.0) > 0.0 }) return null
        // null = the collapsing model, whose lines lie on shared borders instead.
        val spacing = TableSeparatedTracks.usedSpacing(table.properties.map { it.type to it.data }, table._tag)
            ?: return null
        val rows = rowsIn(table) ?: return null
        val columns = rows.first().children.orEmpty().size
        // Unequal rows mean spans or missing cells; both need a real column pass.
        if (columns == 0 || rows.any { it.children.orEmpty().size != columns }) return null
        val sized = { c: IRComponent -> c.properties.any { it.type in SIZES } }
        if (rows.any { r -> sized(r) || r.children.orEmpty().any {
                role(it) != TableBoxTree.Role.CELL || sized(it) || !isOneLine(it) } }) return null
        // §17.6.1: one spacing before every track and one after the last.
        val cell = Cell(
            (width - spacing.horizontalPx * (columns + 1)) / columns,
            (height - spacing.verticalPx * (rows.size + 1)) / rows.size)
        // A row is never lower than its line (§17.5.3).
        return cell.takeIf { it.widthPx > 0.0 && it.heightPx >= UAWidgetIntrinsics.TEXT_LINE_BOX_PX }
    }

    /** The table's rows through its row groups, or null when something else is in there. */
    private fun rowsIn(table: IRComponent): List<IRComponent>? {
        val rows = table.children.orEmpty().flatMap {
            if (role(it) == TableBoxTree.Role.ROW_GROUP && it.properties.none { p -> p.type in SIZES })
                it.children.orEmpty() else listOf(it)
        }
        // A caption, a column box or an out-of-flow box changes the sums: declined.
        return rows.takeIf { it.isNotEmpty() && it.all { r -> role(r) == TableBoxTree.Role.ROW } }
    }

    /** [table] with the used track sizes on its cells, or the same instance. */
    fun resolve(table: IRComponent): IRComponent {
        val cell = cellOf(table) ?: return table
        val sizes = listOf(
            IRProperty("Width", length(cell.widthPx)), IRProperty("Height", length(cell.heightPx)),
            IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")))       // tracks are outer sizes
        fun sized(c: IRComponent): IRComponent = if (role(c) == TableBoxTree.Role.CELL)
            c.copy(properties = c.properties.filterNot { it.type == "BoxSizing" } + sizes)
        else c.copy(children = c.children?.map(::sized))                // group → row → cell
        return sized(table)
    }

    /** One pixel length in the converter's own shape. */
    private fun length(px: Double): JsonElement = buildJsonObject { put("type", "length"); put("px", px) }
}
