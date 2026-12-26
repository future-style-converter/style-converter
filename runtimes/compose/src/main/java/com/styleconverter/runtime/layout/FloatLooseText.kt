package com.styleconverter.runtime.layout

// Wave 59 (lane L9) — the text a box holds itself, between or behind its floats:
// `<div><img style="float:left"><nav style="float:right">…</nav>Loose <b>text</b></div>`. A box with
// a row of floats drew all its text first, so a page header stood below the words that follow it.
//
// CSS 2.1 §9.2.1.1: such text stands in anonymous block boxes. Here it gets them, once, so that the
// floats and the lines are the children of an ordinary block. §9.5: a float stands at the top of the
// line it appears on, never below the text behind it. The runtime has no lines beside a float: the
// text stands below the row, where a paragraph behind the floats stands too. A float behind text goes
// up to the line of that text (§9.5.1 rules 5, 6, 8): `<logo> Title <menu>` is one row as well.
//
// Pure. Twin of the iOS FloatLooseText.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import com.styleconverter.runtime.layout.position.PositionedBoxStack
import com.styleconverter.runtime.spacing.TextAmongBlocks.isGap
import com.styleconverter.runtime.typography.inline.StackedRunText
import com.styleconverter.runtime.typography.inline.TextRanges
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object FloatLooseText {

    /** Id suffix of an anonymous block that holds a piece of the text. */
    const val MARK = "#float-text"

    /** [box] with its own text in anonymous blocks, or [box] itself when it holds no text behind a float. */
    fun resolve(box: IRComponent, inherited: List<IRProperty> = emptyList()): IRComponent {
        val children = box.children.orEmpty()
        if (isGap(box._text.orEmpty()) || box.pseudos != null || children.none(::floats)) return box
        val used = inherited + box.properties
        if (!isPlainBlock(box) || keyword(used, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return box
        val entries = InlineRunPlan.resolve(box.runs, children)?.entries ?: return box
        val order = entries.mapNotNull { (it as? InlineRunPlan.Entry.Child)?.index }
        // The place of a child the runs do not name is unknown.
        if (order.sorted() != children.indices.toList()) return box
        val behind = entries.dropWhile { it !is InlineRunPlan.Entry.Child || !floats(children[it.index]) }
        if (behind.none { it is InlineRunPlan.Entry.Text && !isGap(it.text) }) return box
        val made = rebuilt(box, entries, children, StackedRunText.preservesSpaces(used))
        // An overlay would draw the text on top of the floats.
        return if (mayOverlay(box) && PositionedBoxStack.mode(made, clearanceCovers = false) == PositionedBoxStack.Mode.OVERLAY) box else made
    }

    /** A relative box, or one with absolute children, may lay its children on top of each other. */
    private fun mayOverlay(box: IRComponent): Boolean = keyword(box.properties, "Position") == "RELATIVE" ||
        box.children.orEmpty().any { keyword(it.properties, "Position") in setOf("ABSOLUTE", "FIXED") }

    private fun rebuilt(box: IRComponent, entries: List<InlineRunPlan.Entry>, children: List<IRComponent>, spaces: Boolean): IRComponent {
        val out = mutableListOf<IRComponent>()
        val line = mutableListOf<Any>()                                            // String or IRComponent, one inline run
        val later = mutableListOf<IRComponent>()                                   // absolute boxes on that line
        var opened = 0
        fun flush() {
            if (line.any { it is String && (spaces || !isGap(it)) }) out += block(box, line, opened++, out.none { !floats(it) }, spaces)
            else out += line.filterIsInstance<IRComponent>()
            out += later
            line.clear()
            later.clear()
        }
        for (entry in entries) when (entry) {
            is InlineRunPlan.Entry.Text -> {
                val before = line.lastOrNull() as? String
                if (before == null) line += entry.text
                else line[line.lastIndex] = before + if (!spaces && before.endsWith(' ')) entry.text.trimStart(' ') else entry.text
            }
            is InlineRunPlan.Entry.Child -> {
                val child = children[entry.index]
                when {
                    // Up to the top of the line, which stays whole; a float that clears an earlier one stays behind it.
                    floats(child) && line.isNotEmpty() &&
                        (FloatMixedRow.clearing(child) == FloatClearing.NONE || out.none(::floats)) -> out += child
                    keyword(child.properties, "Position") in setOf("ABSOLUTE", "FIXED") && line.isNotEmpty() -> later += child
                    !floats(child) && isInline(child) -> line += child
                    else -> { flush(); out += child }
                }
            }
        }
        flush()
        return box.copy(children = out, _text = null, runs = null, textStyles = null)
    }

    /** The anonymous block around [line]. `text-indent` is for the first line of the box only (css-text-3 §7.1). */
    private fun block(box: IRComponent, line: List<Any>, index: Int, first: Boolean, spaces: Boolean): IRComponent {
        val parts = line.toMutableList()
        if (!spaces) {
            (parts.first() as? String)?.let { parts[0] = it.trimStart(' ', '\n', '\t', '\r') }
            (parts.last() as? String)?.let { parts[parts.lastIndex] = it.trimEnd(' ', '\n', '\t', '\r') }
        }
        val kids = parts.filterIsInstance<IRComponent>()
        val text = parts.filterIsInstance<String>().joinToString("")
        val made = IRComponent(
            id = "${box.id}$MARK$index", name = "${box.name}$MARK$index", _text = text, lang = box.lang,
            children = kids.ifEmpty { null },
            runs = if (kids.isEmpty()) null else parts.mapNotNull {
                if (it is IRComponent) IRRun(child = it.name) else (it as String).takeIf(String::isNotEmpty)?.let { t -> IRRun(text = t) }
            },
            properties = if (first) emptyList() else listOf(IRProperty("TextIndent", buildJsonObject {
                put("type", "length")
                put("px", 0)
            })),
        )
        return if (text == box._text) TextRanges.taken(made, source = box) else made
    }

    /** A block container of its own lines: no flex or grid box, no columns, no text cut off at its end. */
    private fun isPlainBlock(box: IRComponent): Boolean =
        keyword(box.properties, "Display") in setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "TABLE_CELL", "INLINE_BLOCK") &&
            !InlineTagShrinkToFit.isInlineLevel(box) &&
            box.properties.none { it.type in setOf("ColumnCount", "ColumnWidth", "TextOverflow", "LineClamp", "MaxLines") }

    private fun isInline(child: IRComponent): Boolean = InlineTagShrinkToFit.isInlineLevel(child) ||
        keyword(child.properties, "Display") == "INLINE_BLOCK" ||
        (child._tag == "br" || child.role == "line-break") && child.properties.none { it.type == "Clear" }

    private fun floats(child: IRComponent): Boolean = keyword(child.properties, "Float") !in setOf(null, "NONE")

    private fun keyword(properties: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}
