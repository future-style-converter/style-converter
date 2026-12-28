package com.styleconverter.runtime.table

// Wave 58 (lane L7, U6) — what stands inside a table without being a part of it.
//
//  - `display: contents` parts have no box (css-display-3 §2.5): their children
//    stand in the table. Two such rows leave their cells in ONE anonymous row
//    (css-display/display-contents-tr-001 drew "PA" above "SS"), and the text of
//    such cells is one anonymous cell (-td-001 drew "P" alone).
//  - Blocks in a row that follow each other share ONE anonymous cell (CSS 2.1 §17.2.1).
//  - Text written directly in a `display: table` box is the content of an anonymous
//    cell (CSS 2.1 §17.2.1); css-tables/anonymous-table-ws-001 drew nothing.
//  - `column-count` and `column-width` do not apply to a table (css-multicol-1 §3);
//    css-backgrounds/background-color-animation-with-table4 put its rows side by side.
//  - `overflow: auto` and `scroll` do nothing on a table (CSS 2.1 errata s-11-1-1b;
//    Blink's StyleAdjuster keeps `hidden` and `clip` only); -003 and -004 cut their square.
//  - A percentage `top` or `bottom` of a relative row is 0 in a table of automatic height
//    (CSS 2.1 §9.4.3); css-position/position-relative-008 moved 100 px on iOS.
//
// Twin of the iOS TableContentsFixup.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.TextRanges
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull

object TableContentsFixup {

    /** [table] with complete rows and cells, or the same instance when nothing is missing (nearly always). */
    fun resolve(table: IRComponent): IRComponent {
        if (TableBoxTree.roleOf(table, useUaTagDefaults = true) != TableBoxTree.Role.TABLE) return table
        val kids = table.children.orEmpty()
        val flat = table.withoutInapplicable()
        // Wave 60 (android-display-table-box-with-blocks): blocks in a `display: table` box
        // stand in ONE anonymous cell (§17.2.1), not in a row each.
        // Not in an absolute table: two insets stretch the anonymous grid (css-position/position-absolute-center-006).
        if (kids.isNotEmpty() && kids.all(::isLooseBlock) && (keyword(table, "Position") ?: "STATIC") in setOf("STATIC", "RELATIVE") && table._text.isNullOrBlank() && table.pseudos == null)
            return flat.copy(children = listOf(anonymous(table, "#row", "TABLE_ROW",
                listOf(anonymous(table, "#cell", "TABLE_CELL", kids).copy(runs = table.runs)))), runs = null)
        if (kids.isEmpty() && !table._text.isNullOrBlank() && table.runs == null && table.pseudos == null)
            // What is said about the text goes with it: its bold words, its lines (also one under
            // the whole text, which TextRanges.taken would leave here), its language.
            // With them goes how they look, or the table hands the same line down a second time.
            return flat.properties.partition { table.decorations != null && it.type.startsWith("TextDecoration") }.let { (lines, own) ->
                val cell = anonymous(table, "#cell", "TABLE_CELL", null)
                flat.copy(properties = own, _text = null, textStyles = null, decorations = null, children = listOf(anonymous(table, "#row", "TABLE_ROW", listOf(
                    cell.copy(properties = cell.properties + lines, _text = table._text, textStyles = table.textStyles,
                        decorations = table.decorations, lang = table.lang)))))
            }
        // `<td>`s without a row: ContentsUnboxing took it away (no HTML parser leaves one there).
        // Cells by `display` alone keep their path: a row as high as the highest of them is not
        // modelled for percentage heights (percentage-sizing-of-table-cell-children-006).
        val loose = kids.count { role(it) == TableBoxTree.Role.CELL && it._tag in setOf("td", "th") } > 1
        if (!loose && kids.none { isContents(it) || lacksCells(it) }) return flat
        val column = columnWidth(kids)
        val rows = spliced(kids).map { if (role(it) == TableBoxTree.Role.ROW) rowOf(it, column) else it }
        // A part this file does not model stayed: leave the whole table to its old path.
        if (rows.any { isContents(it) || lacksCells(it) }) return flat
        return CollapsedTableBands.withRows(flat.copy(children = rows))
    }

    private fun IRComponent.withoutInapplicable(): IRComponent {
        val kept = if (properties.none(::isInapplicable)) this else copy(properties = properties.filterNot(::isInapplicable))
        val rows = kept.children.orEmpty()
        if (properties.any { it.type == "Height" } || rows.none(::hasPercentOffset)) return kept
        return kept.copy(children = rows.map(::withoutPercentOffset))
    }

    private fun isInapplicable(p: IRProperty) = when (p.type) {
        "ColumnCount", "ColumnWidth" -> true
        "OverflowX", "OverflowY" -> ValueExtractors.extractKeyword(p.data)?.uppercase() in setOf("AUTO", "SCROLL")
        else -> false
    }

    /** `top: 100%` is a bare number on the wire, a length `{px}`. */
    private fun isPercentOffset(p: IRProperty) = (p.type == "Top" || p.type == "Bottom") && p.data is JsonPrimitive && p.data.floatOrNull != null

    private fun isPart(c: IRComponent) = role(c) == TableBoxTree.Role.ROW || role(c) == TableBoxTree.Role.ROW_GROUP

    /** An absolute part takes the percentage of the finished containing block (CSS 2.1 §9.3.2): it stays. */
    private fun isMoved(c: IRComponent) = keyword(c, "Position") == "RELATIVE" && c.properties.any(::isPercentOffset)

    private fun hasPercentOffset(c: IRComponent): Boolean =
        isPart(c) && (isMoved(c) || c.children.orEmpty().any(::hasPercentOffset))

    private fun withoutPercentOffset(c: IRComponent): IRComponent = if (!hasPercentOffset(c)) c else
        c.copy(properties = if (isMoved(c)) c.properties.filterNot(::isPercentOffset) else c.properties,
            children = c.children?.map(::withoutPercentOffset))

    /** Is [c] a row with a child that is no cell? */
    private fun lacksCells(c: IRComponent) = role(c) == TableBoxTree.Role.ROW && c.children.orEmpty().any { isContents(it) || isBlock(it) }

    /**
     * §17.2.1 rule 1: text of `contents` cells that follow each other becomes one
     * anonymous cell, and so do blocks that follow each other (their margins collapse).
     */
    private fun rowOf(row: IRComponent, column: Double): IRComponent {
        val out = mutableListOf<IRComponent>()
        val text = StringBuilder()
        // The bold words and ranged lines of the joined texts, on a box that only carries them.
        var ranges = IRComponent(id = "", name = "", decorations = emptyList(), textStyles = emptyList())
        val blocks = mutableListOf<IRComponent>()
        fun close() {
            val cell = anonymous(row, "#cell${out.size}", "TABLE_CELL", null)
            if (text.isNotEmpty()) out += TextRanges.taken(cell.copy(_text = text.toString()), ranges, to = text.length)
            if (blocks.isNotEmpty()) out += cell.copy(children = oneMargin(row, blocks, column) ?: blocks.toList())
            text.clear(); blocks.clear()
            ranges = ranges.copy(decorations = emptyList(), textStyles = emptyList())
        }
        for (kid in spliced(row.children.orEmpty())) when {
            isContents(kid) && hasNoOwnStyle(kid) && kid.children.isNullOrEmpty() && kid.pseudos == null -> {
                if (blocks.isNotEmpty()) close()
                val more = TextRanges.moved(TextRanges.taken(ranges.copy(decorations = null, textStyles = null), kid), text.length)
                ranges = ranges.copy(decorations = ranges.decorations.orEmpty() + more.decorations.orEmpty(),
                    textStyles = ranges.textStyles.orEmpty() + more.textStyles.orEmpty())
                text.append(kid._text.orEmpty())
            }
            isBlock(kid) -> { if (text.isNotEmpty()) close(); blocks += kid }
            else -> { close(); out += kid }
        }
        close()
        return row.copy(children = out)
    }

    /**
     * Blocks with nothing in them have one margin between them, the largest (CSS 2.1 §8.3.1):
     * one box of that height. Null when a block has content, paint or another length.
     */
    private fun oneMargin(row: IRComponent, blocks: List<IRComponent>, column: Double): List<IRComponent>? {
        val all = blocks.flatMap(::nested)
        if (!all.all(::isEmptyBlock)) return null
        val margin = all.maxOf { maxOf(px(it, "MarginTop") ?: return null, px(it, "MarginBottom") ?: return null) }
        val width = maxOf(column, blocks.maxOf { px(it, "Width") ?: return null })
        fun size(type: String, px: Double) =
            IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(px))))
        return listOf(anonymous(row, "#margin", "BLOCK", null).let { it.copy(properties = it.properties + size("Width", width) + size("Height", margin)) })
    }

    /** The widest block of a table with one column of loose blocks: every row is that wide. 0: not known. */
    private fun columnWidth(rows: List<IRComponent>): Double {
        val blocks = rows.flatMap { it.children.orEmpty() }
        if (rows.any { role(it) != TableBoxTree.Role.ROW } || !blocks.all(::isBlock)) return 0.0
        return blocks.maxOfOrNull { px(it, "Width") ?: 0.0 } ?: 0.0
    }

    /** A declared length in px, 0 when absent, null for a negative one or anything else. */
    private fun px(b: IRComponent, type: String): Double? {
        val data = b.properties.lastOrNull { it.type == type }?.data ?: return 0.0
        return ValueExtractors.extractDp(data)?.value?.toDouble()?.takeIf { it >= 0 }
    }

    private val EMPTY_BLOCK = setOf("Display", "Width", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")

    /** Nothing in [b] itself: an `<img>` or an `<input>` has content without a text, and a rule may bring some. */
    private fun isEmptyBlock(b: IRComponent) = b._tag?.lowercase() in PLAIN_TAGS && (keyword(b, "Display") ?: "BLOCK") == "BLOCK" &&
        b._text.isNullOrBlank() && b.runs == null && b.pseudos == null && b.markerText == null && b.selectors.isEmpty() && b.media.isEmpty() &&
        b.properties.all { it.type in EMPTY_BLOCK }

    /** Elements without a content of their own (null: a `<div>`, the wire leaves it out). */
    private val PLAIN_TAGS = setOf(null, "div", "p")

    private fun nested(b: IRComponent): List<IRComponent> = listOf(b) + b.children.orEmpty().flatMap(::nested)

    /** A plain block in flow. */
    private fun isBlock(c: IRComponent) = role(c) == TableBoxTree.Role.NONE && !TableBoxTree.generatesNoBoxes(c._tag) &&
        // Wave 60: whatever the tag, when it declares `display: block` (`<td style="display: block">`).
        (keyword(c, "Display") ?: "BLOCK") == "BLOCK" && (c._tag?.lowercase() in PLAIN_TAGS || keyword(c, "Display") == "BLOCK") &&
        c.properties.none { it.type == "Position" || it.type == "Float" }

    /** [boxes] with every `contents` box that only holds boxes replaced by them. */
    /** A block or a list in flow: no part of a table, no caption, no column. */
    private fun isLooseBlock(c: IRComponent) = role(c) == TableBoxTree.Role.NONE && !TableBoxTree.generatesNoBoxes(c._tag) &&
        (keyword(c, "Display") ?: "BLOCK") in setOf("BLOCK", "LIST_ITEM", "FLEX", "GRID") &&
        c.properties.none { it.type == "Position" || it.type == "Float" }

    private fun spliced(boxes: List<IRComponent>): List<IRComponent> = boxes.flatMap { box ->
        if (isContents(box) && hasNoOwnStyle(box) && box._text.isNullOrBlank() && box.pseudos == null &&
            !box.children.isNullOrEmpty()) spliced(box.children) else listOf(box)
    }

    /** Declarations of a box that end with the box; an inherited one would be lost with it. */
    private fun hasNoOwnStyle(c: IRComponent) = c.properties.all { p -> NOT_INHERITED.any { p.type.startsWith(it) } }

    private val NOT_INHERITED = listOf("Display", "Padding", "Margin", "BackgroundColor", "BorderTop", "BorderRight",
        "BorderBottom", "BorderLeft", "Width", "Height", "Position", "BoxSizing", "Overflow")

    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

    private fun isContents(c: IRComponent) = keyword(c, "Display") == "CONTENTS"

    private fun keyword(c: IRComponent, type: String) =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()

    /** One generated box: no tag, no role. */
    private fun anonymous(parent: IRComponent, suffix: String, display: String, kids: List<IRComponent>?) =
        IRComponent(id = parent.id + suffix, name = parent.name + suffix, children = kids,
            properties = listOf(IRProperty("Display", JsonPrimitive(display))))
}
