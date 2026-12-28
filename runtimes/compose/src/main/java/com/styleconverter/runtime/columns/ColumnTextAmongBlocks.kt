package com.styleconverter.runtime.columns

// Wave 60, round 8 (lane android): bare text beside blocks in a container with columns.
//
// The text is an anonymous block (CSS 2.1 §9.2.1.1), so it runs down the columns like the blocks around it, and a heading
// with `column-span: all` ends one row of columns and begins the next (css-multicol-1 §6): the text before it and the text
// after it have columns of their own, balanced each. The older path took the text as one box and let the heading lie on it.
//
// Left alone: a container without bare text and without a spanning heading beside paragraphs, one with a height, one that discards what overflows,
// vertical lines, and content that is not in the flow.
// Twin: StyleEngine/columns/ColumnTextAmongBlocks.swift.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.spacing.TextAmongBlocks

internal object ColumnTextAmongBlocks {

    /** The declarations that make the columns; the rest of the box stays around them. */
    private fun isColumns(type: String) = type.startsWith("Column") && type != "ColumnSpan" || type in setOf("Orphans", "Widows")

    private fun word(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    fun applied(root: IRComponent): IRComponent {
        val before = root.children ?: return root
        val after = before.map(::applied)
        return blocks(if (after.indices.all { after[it] === before[it] }) root else root.copy(children = after))
    }

    /** [box] with its bare text in blocks, or the same instance. */
    fun blocks(box: IRComponent): IRComponent {
        if (box.properties.none { it.type == "ColumnCount" || it.type == "ColumnWidth" }) return box
        val children = box.children.orEmpty()
        if (box._text.isNullOrBlank()) return if (wordsAroundSpanner(box, children)) inRows(box, children) else box
        // A sentence with line breaks is one paragraph too: the runs were set side by side as boxes.
        if (children.any(::isLineBreak) && children.all(InlineLevel::holds) && word(box, "WritingMode") in setOf(null, "HORIZONTAL_TB") &&
            MulticolRunStrip.resolve(box) == null) return box.copy(_text = null, runs = null, children = listOf(
                AnonymousLine.line(box, children, box._text, box.runs, box.lang)))
        if (children.isEmpty() || !children.all(TextAmongBlocks::isInFlowBlock) || word(box, "WritingMode") !in setOf(null, "HORIZONTAL_TB") ||
            box.properties.any { it.type in SIZED }) return box
        val plan = InlineRunPlan.resolve(box.runs, children)?.let { TextAmongBlocks.withoutBlockGaps(it, box) } ?: return box
        // One box of a known height between two texts is MulticolRunStrip's.
        if (plan.unreferenced.isNotEmpty() || MulticolRunStrip.resolve(box) != null) return box
        val flow = plan.entries.mapIndexed { i, entry -> when (entry) {
            is InlineRunPlan.Entry.Child -> children[entry.index]
            is InlineRunPlan.Entry.Text -> AnonymousLine.line(box.copy(id = "${box.id}#$i", name = "${box.name}#$i"), null, entry.text.trim(), null, box.lang)
        } }
        if (flow.none { spans(it) } || discards(box)) return box.copy(_text = null, runs = null, children = flow)
        return inRows(box, flow)
    }

    /**
     * Round 9: a spanning heading beside paragraphs, without bare text (css-multicol-1 §6). Only where a block beside it
     * holds words of its own and has no height: the older paths set such a block whole into one column. Blocks of a known
     * height, and a heading that spans from deeper inside, stay theirs.
     */
    private fun wordsAroundSpanner(box: IRComponent, children: List<IRComponent>): Boolean =
        !discards(box) && children.any(::spans) && children.all(TextAmongBlocks::isInFlowBlock) && word(box, "WritingMode") in setOf(null, "HORIZONTAL_TB") &&
            box.properties.none { it.type in SIZED } &&
            children.any { c -> !spans(c) && !c._text.isNullOrBlank() && c.properties.none { it.type in SIZED } }

    /**
     * `continue: discard` ends the box at the first content that overflows its columns, spanning headings behind it included
     * (css-overflow-4 §5.3). Only the one box of columns can count that (MulticolSpannerFlow): rows of their own would all be kept.
     */
    private fun discards(box: IRComponent) = word(box, "Continue") == "DISCARD"

    /** [flow] in rows of columns, cut by what spans them. */
    private fun inRows(box: IRComponent, flow: List<IRComponent>): IRComponent {
        val columns = box.properties.filter { isColumns(it.type) }
        val rows = mutableListOf<IRComponent>()
        val row = mutableListOf<IRComponent>()
        fun close() {
            if (row.isEmpty()) return
            // One paragraph alone is cut between its lines as it is; one with a style of its own has the columns inside.
            val only = row.singleOrNull()?.takeIf { it._text != null && it.id.endsWith("#line") }
            row.singleOrNull()?.takeIf { only == null && isPlainParagraph(it) }?.let { p ->
                rows += p.copy(properties = p.properties + columns)
                row.clear()
                return
            }
            val group = AnonymousLine.line(box.copy(id = "${box.id}#row${rows.size}", name = "${box.name}#row${rows.size}"), if (only == null) row.toList() else null, only?._text, null, box.lang)
            rows += group.copy(properties = group.properties + columns)
            row.clear()
        }
        for (part in flow) if (spans(part)) { close(); rows += part.copy(properties = part.properties.filter { it.type != "ColumnSpan" }) } else row += part
        close()
        return box.copy(_text = null, runs = null, children = rows, properties = box.properties.filterNot { isColumns(it.type) })
    }

    /** Text alone, without a ground or an edge that every column would show again. */
    private fun isPlainParagraph(c: IRComponent) = !c._text.isNullOrBlank() && c.children.isNullOrEmpty() && c.pseudos.isNullOrEmpty() &&
        c.properties.none { p -> listOf("Background", "Border", "Padding", "Outline", "BoxShadow", "Display", "Position", "Column", "Width", "MaxWidth", "Height").any(p.type::startsWith) }

    private fun isLineBreak(c: IRComponent) = c._tag.equals("br", ignoreCase = true)

    private fun spans(c: IRComponent) = word(c, "ColumnSpan") == "ALL"

    private val SIZED = setOf("Height", "BlockSize", "MaxHeight", "MaxBlockSize", "MinHeight", "MinBlockSize", "ColumnHeight", "ColumnWrap")
}
