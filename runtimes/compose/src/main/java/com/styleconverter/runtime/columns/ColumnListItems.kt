package com.styleconverter.runtime.columns

// Wave 60, round 10: a list in a container with columns runs down them item by item (css-multicol-1 §2, css-break-3 §3:
// a column may end between two blocks, also between two inside a third). MulticolLinesDown cuts between the children of the
// container only, so `<div class="columns"><ul>…` stayed one column.
//
// The list becomes one list for each item, with the margins of the whole at its two ends and the number of each item kept.
// Only for a list that paints nothing itself, among blocks that MulticolLinesDown takes; a container with a height, with
// text of its own, or one that ends at a line or discards what overflows is left alone. The iPhone cuts the same lists (U45).

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRAttrs
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.lists.ListOrdinal
import com.styleconverter.runtime.spacing.TextAmongBlocks
import com.styleconverter.runtime.widgets.DevolvedSelect.length

internal object ColumnListItems {

    /** What a list may declare and still be the same in pieces: its indents, its marks, and what its items inherit. */
    private val PLAIN = listOf("Margin", "Padding", "ListStyle", "Font", "Color", "LineHeight", "LetterSpacing", "WordSpacing", "BoxSizing", "Text")
    /** The container ends before its content does. */
    private val ENDS = setOf("Continue", "LineClamp", "MaxLines", "BlockEllipsis")
    private val TAGS = setOf("ul", "ol")

    fun applied(root: IRComponent): IRComponent {
        val before = root.children ?: return root
        val after = before.map(::applied)
        return cut(if (after.indices.all { after[it] === before[it] }) root else root.copy(children = after))
    }

    /** [box] with the lists among its children cut into their items, or the same instance. */
    fun cut(box: IRComponent): IRComponent {
        if (box.properties.none { it.type == "ColumnCount" || it.type == "ColumnWidth" } || box.properties.any { it.type in ENDS } ||
            !box._text.isNullOrBlank() || !box.runs.isNullOrEmpty()) return box
        val children = box.children.orEmpty()
        if (children.none(::isPlainList)) return box
        val out = box.copy(children = children.flatMap { if (isPlainList(it)) items(it) else listOf(it) })
        // Any other way to fill the columns would spread the pieces.
        return if (MulticolLinesDown.boxes(out) != null) out else box
    }

    private fun isPlainList(c: IRComponent): Boolean = c._tag?.lowercase() in TAGS && c.children.orEmpty().size > 1 &&
        c._text.isNullOrBlank() && c.runs.isNullOrEmpty() && c.pseudos.isNullOrEmpty() && c.selectors.isEmpty() && c.media.isEmpty() &&
        c.properties.all { p -> PLAIN.any(p.type::startsWith) || p.type == "Display" && AnonymousLine.display(c) == "BLOCK" } &&
        c.children.orEmpty().all { it._tag?.lowercase() == "li" && AnonymousLine.display(it) in setOf(null, "LIST_ITEM") && TextAmongBlocks.isInFlowBlock(it) }

    private fun items(list: IRComponent): List<IRComponent> {
        val all = list.children.orEmpty()
        val numbers = ListOrdinal.ordinals(list.attrs?.start, list.attrs?.reversed == true, all)
        fun ends(i: Int, p: IRProperty) = !(i > 0 && p.type in TOPS || i < all.lastIndex && p.type in BOTTOMS)
        return all.mapIndexed { i, item -> list.copy(id = "${list.id}#item$i", name = "${list.name}#item$i", children = listOf(item), isMade = true,
            attrs = (list.attrs ?: IRAttrs()).copy(start = numbers[i].toString()),
            // The browser's own margins of a list stand where none are declared.
            properties = list.properties.filter { ends(i, it) } + listOfNotNull(
                IRProperty("MarginTop", length(0.0)).takeIf { i > 0 }, IRProperty("MarginBottom", length(0.0)).takeIf { i < all.lastIndex })) }
    }

    private val TOPS = setOf("MarginTop", "MarginBlockStart", "PaddingTop", "PaddingBlockStart")
    private val BOTTOMS = setOf("MarginBottom", "MarginBlockEnd", "PaddingBottom", "PaddingBlockEnd")
}
