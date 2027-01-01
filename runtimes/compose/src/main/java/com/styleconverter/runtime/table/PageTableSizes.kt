package com.styleconverter.runtime.table

// ── Wave 60, round 3 — the sizes a page writes beside its cells ──────────
//
// The slot table (TableSpanGrid) takes widths and heights from the cells. Pages write them
// on `<col>`, on `<tr>` and on the table, and those tables fell back to the old rows, which
// have no shared columns and no vertical alignment. Here the numbers move to the cells they
// are for, once, on the composed tree:
//
//  - a `<col>`'s width is one of its cells' (CSS 2.1 §17.5.2.2: the column is as wide as
//    its widest demand; a width on the column counts as one more). An empty `<colgroup>` is one column;
//  - a row's height is a least height of each of its cells (§17.5.3);
//  - a table's height is shared by its rows. LIMIT: in equal parts. Browsers share by the
//    rows' own heights, which only the layout knows; rows of one line are equal anyway;
//  - `table-layout: fixed` with a width in px (§17.5.2.1): the first row gives the columns
//    their widths, the others share the rest in equal parts. LIMIT: a word longer than its
//    column widens it, where a browser lets it stick out.
//
// A caption is centred by HTML's sheet (§15.3.8). Twin: table/PageTableSizes.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object PageTableSizes {

    fun applied(root: IRComponent): IRComponent = applied(root, false, emptySet())

    /** `table { border-collapse: separate; border-spacing: 2px }` (HTML §15.3.8): a table in a cell does not inherit them. */
    private val SHEET = mapOf("BorderCollapse" to JsonPrimitive("SEPARATE"),
        "BorderSpacing" to JsonObject(mapOf("type" to JsonPrimitive("single"), "px" to JsonPrimitive(2))))

    /** @param upright the lines run down: rows are columns there, and `width` and `height` mean the other way (css-writing-modes-4 §7.1).
     *  @param above which of [SHEET] a table around declares. */
    private fun applied(given: IRComponent, upright: Boolean, above: Set<String>): IRComponent {
        val own = given.properties.mapTo(HashSet()) { it.type }
        val reset = if (given._tag?.lowercase() == "table") SHEET.filterKeys { it in above && it !in own } else emptyMap()
        val root = if (reset.isEmpty()) given else given.copy(properties = given.properties + reset.map { IRProperty(it.key, it.value) })
        val below = if (own.none(SHEET::containsKey)) above else above + own.filter(SHEET::containsKey)
        val children = root.children ?: return root
        val mode = ValueExtractors.extractKeyword(root.properties.lastOrNull { it.type == "WritingMode" }?.data)?.uppercase()?.replace('-', '_')
        val turned = if (mode == null) upright else mode != "HORIZONTAL_TB"
        val walked = children.map { applied(it, turned, below) }
        val box = if (walked.indices.all { walked[it] === children[it] }) root else root.copy(children = walked)
        return if (!turned && box._tag?.lowercase() == "table" && box.selectors.isEmpty() && box.media.isEmpty() &&
            role(box) == TableBoxTree.Role.TABLE) sized(box) else box
    }

    private fun sized(painted: IRComponent): IRComponent {
        val given = ColumnGrounds.onCells(painted)
        // `table-layout: fixed` counts only with a width; without one the table is laid out like any other (CSS 2.1 §17.5.2.1).
        val table = if (isFixed(given) && given.properties.none { it.type in WIDTHS && ValueExtractors.extractKeyword(it.data)?.lowercase() != "auto" })
            given.copy(properties = given.properties.filter { it.type != "TableLayout" }) else given
        val flat = table.children.orEmpty()
        val columns = flat.filter { isColumn(it) }.flatMap { if (it._tag?.lowercase() == "col") listOf(it) else it.children.orEmpty().ifEmpty { listOf(it) } }
        val rows = rows(flat)
        // Spans move the cells away from their place in the row.
        val spans = rows.any { r -> r.children.orEmpty().any { it.attrs?.colspan != null || it.attrs?.rowspan != null } }
        val count = rows.maxOfOrNull { it.children.orEmpty().size } ?: 0
        val height = px(table, "Height").takeIf { rows.isNotEmpty() && rows.all { px(it, "Height") == null } }
        val spacing = TableSeparatedTracks.usedSpacing(table.properties.map { it.type to it.data }, table._tag)
        val shareOfHeight = height?.let { (it - ownEdges(table, "Top", "Bottom") - (spacing?.verticalPx?.toDouble() ?: 0.0) * (rows.size + 1)) / rows.size }
        val asked = List(count) { c -> columns.getOrNull(c)?.let { px(it, "Width") } }
        // Such a table has its own path, with every track of one size (FixedTableTracks).
        if (FixedTableTracks.cellOf(table) != null) return table
        val fixed = if (spans) null else fixedWidths(table, rows, asked, spacing?.horizontalPx?.toDouble() ?: 0.0)
        // A column's share of the table is that of its first cell.
        val shares = if (spans || fixed != null) emptyList() else columns.map { c ->
            c.properties.lastOrNull { it.type == "Width" }?.takeIf { px(c, "Width") == null && TableSpanGrid.percentage(it) != null } }
        val widths = if (spans) emptyList() else fixed ?: asked
        val drops = fixed != null || height != null

        // `th { text-align: -internal-center }`: in the middle unless something above it aligns; `start` is no such thing.
        val starts = word(table) == "START"

        val collapses = ValueExtractors.extractKeyword(table.properties.lastOrNull { it.type == "BorderCollapse" }?.data)?.uppercase() == "COLLAPSE"
        // A collapsed line belongs to the cell above it, whole (CollapsedBorderConflict). LIMIT: the cell's own, not a thicker neighbour's.
        fun linesOf(c: IRComponent, row: IRComponent) = -inside(c, c.properties) -
            if (collapses && row !== rows.first()) edges(c, "Top") - (px(c, "PaddingTop") ?: 0.0) else 0.0

        fun cell(c: IRComponent, at: Int, rowHeight: Double?, row: IRComponent): IRComponent {
            var own = c.properties
            if (starts && c._tag?.lowercase() == "th" && word(c) == null && word(row) == null) own = own + IRProperty("TextAlign", JsonPrimitive("CENTER"))
            widths.getOrNull(at)?.let { w ->
                // The width of a column is the outer one of its cells.
                if (fixed != null || own.none { it.type == "Width" }) own = outer(own, linesOf(c, row)).filter { it.type != "Width" } + IRProperty("Width", length(w))
            }
            if (row === rows.firstOrNull()) shares.getOrNull(at)?.let { share ->
                if (own.none { it.type == "Width" }) own = outer(own, linesOf(c, row)) + share }
            if (rowHeight != null && own.none { it.type == "Height" }) own = own + IRProperty("Height", length(rowHeight + inside(c, own)))
            return if (own === c.properties) c else c.copy(properties = own)
        }
        fun walk(c: IRComponent): IRComponent = when {
            isColumn(c) && !spans -> bare(c)
            role(c) == TableBoxTree.Role.ROW_GROUP -> c.children?.map(::walk).let { kids ->
                if (kids == null || kids.indices.all { kids[it] === c.children!![it] }) c else c.copy(children = kids) }
            role(c) == TableBoxTree.Role.ROW -> {
                val h = px(c, "Height") ?: shareOfHeight
                val cells = c.children.orEmpty()
                val kids = cells.mapIndexed { i, it -> cell(it, i, h, c) }
                if (kids.indices.all { kids[it] === cells[it] }) c
                else c.copy(children = kids, properties = if (TableSpanGrid.keepsHeight(c)) c.properties else c.properties.filter { it.type != "Height" })
            }
            // HTML §15.3.8: `caption { text-align: center }`.
            role(c) == TableBoxTree.Role.CAPTION && c.properties.none { it.type == "TextAlign" } ->
                c.copy(properties = c.properties + IRProperty("TextAlign", JsonPrimitive("CENTER")))
            else -> c
        }
        val out = flat.map(::walk)
        if (!drops && out.indices.all { out[it] === flat[it] }) return table
        return table.copy(children = out, properties = table.properties.filterNot {
            it.type == "TableLayout" && fixed != null || it.type == "Height" && height != null })
    }

    /** The declarations [own] of a cell as a border box: a height that it says for its content grows by the [edges] round it. */
    private fun outer(own: List<IRProperty>, edges: Double): List<IRProperty> = own.filter { it.type != "BoxSizing" }.map { p ->
        val px = if (edges > 0.0 && p.type in HEIGHTS) ValueExtractors.extractDp(p.data)?.value?.toDouble() else null
        if (px == null) p else IRProperty(p.type, length(px + edges)) } + BORDER_BOX

    private val HEIGHTS = setOf("Height", "MinHeight", "MaxHeight")

    /** What stands around the height of a cell when it counts the content only. */
    private fun inside(cell: IRComponent, own: List<IRProperty>): Double {
        // The row's height is the outer one; a content-box cell adds its own edges to `height`.
        if (own.any { it.type == "BoxSizing" && it.data == JsonPrimitive("BORDER_BOX") }) return 0.0
        return -edges(cell, "Top", "Bottom")
    }

    private fun edges(c: IRComponent, vararg sides: String): Double = sides.sumOf { s ->
        (px(c, "Padding$s") ?: 0.0) + (if (c.properties.any { it.type == "Border${s}Style" }) px(c, "Border${s}Width") ?: 0.0 else 0.0)
    }

    /** Wave 61: what a `<table>`, which counts them in, holds besides its rows (HTML §15.3.8). Collapsed borders are the cells'. */
    private fun ownEdges(table: IRComponent, vararg sides: String): Double {
        fun says(type: String, word: String) = ValueExtractors.extractKeyword(table.properties.lastOrNull { it.type == type }?.data)
            ?.uppercase()?.replace('-', '_') == word
        return if (says("BoxSizing", "BORDER_BOX") && !says("BorderCollapse", "COLLAPSE")) edges(table, *sides) else 0.0
    }

    /** The outer widths of the columns under `table-layout: fixed`, or null when this is not such a table. */
    private fun fixedWidths(table: IRComponent, rows: List<IRComponent>, asked: List<Double?>, spacing: Double): List<Double>? {
        if (!isFixed(table)) return null
        val width = px(table, "Width") ?: return null
        // With a height as well the older path has the table (FixedTableTracks).
        if (table.properties.any { it.type == "Height" } || rows.isEmpty()) return null
        val first = rows.first().children.orEmpty()
        if (first.size != asked.size) return null
        val own = first.mapIndexed { i, c ->
            if (c.properties.any { it.type == "Width" } && px(c, "Width") == null) return null       // a percentage
            asked[i] ?: px(c, "Width")?.let { it + if (c.properties.any { p -> p.type == "BoxSizing" && p.data == JsonPrimitive("BORDER_BOX") }) 0.0
                else edges(c, "Left", "Right") }
        }
        val free = own.count { it == null }
        val rest = width - ownEdges(table, "Left", "Right") - spacing * (own.size + 1) - own.sumOf { it ?: 0.0 }
        if (free == 0 || rest <= 0) return null
        return own.map { it ?: (rest / free) }
    }

    private val WIDTHS = setOf("Width", "InlineSize")
    private fun isFixed(table: IRComponent) =
        ValueExtractors.extractKeyword(table.properties.lastOrNull { it.type == "TableLayout" }?.data)?.uppercase() == "FIXED"

    private fun rows(children: List<IRComponent>): List<IRComponent> = children.flatMap {
        when (role(it)) {
            TableBoxTree.Role.ROW -> listOf(it)
            TableBoxTree.Role.ROW_GROUP -> rows(it.children.orEmpty())
            else -> emptyList()
        }
    }

    /** A column box without the width that its cells have now. */
    private fun bare(c: IRComponent): IRComponent {
        val kids = c.children?.map(::bare)
        val has = c.properties.any { it.type == "Width" }
        if (!has && (kids == null || kids.indices.all { kids[it] === c.children!![it] })) return c
        return c.copy(properties = c.properties.filter { it.type != "Width" || px(c, "Width") == null && TableSpanGrid.percentage(it) == null }, children = kids)
    }

    private fun word(c: IRComponent) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "TextAlign" }?.data)?.uppercase()
    private fun isColumn(c: IRComponent) = c._tag?.lowercase() in setOf("col", "colgroup")
    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)
    private fun px(c: IRComponent, type: String): Double? =
        ValueExtractors.extractDp(c.properties.lastOrNull { it.type == type }?.data)?.value?.toDouble()
    private fun length(px: Double) = JsonObject(mapOf("px" to JsonPrimitive(px)))
    private val BORDER_BOX = IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX"))
}
