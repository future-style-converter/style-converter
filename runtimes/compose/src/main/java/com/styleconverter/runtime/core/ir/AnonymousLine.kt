package com.styleconverter.runtime.core.ir

// ── Wave 60 — a line of inline children (lone-or-textless-inline-content-
// has-no-line, links-in-sentence-taken-as-atom-row) ──────────────────────
//
// Inline elements in a block that has no text of its own: `<li><a>Home</a></li>`,
// `<h2><a>…</a></h2>`, `<td><code>x</code></td>`. The wire sends `meta.runs` only
// for a block with text, so nothing said that the children are one line: each was
// drawn as a block, without the block's `text-align`, its line height, a space
// between two of them, or the bold of a heading around a link.
//
// Two steps on the composed tree, both only for members the paragraph fold can
// take (text in a phrase tag):
//  1. all children are such members: the block gets the runs it would have had,
//     the children in order with a space where the source has one (`ws-after`);
//  2. they stand among block-level children: every group is put into an anonymous
//     block box (CSS 2.1 §9.2.1.1) with those runs.
//
// A block with text of its own, phrase members AND blocks is cut the same way:
// AnonymousLineCut.kt.
//
// Left alone, as before: a flex or grid container (its children are items),
// children with a pseudo-element, a float or a position, inline-blocks, images and
// controls (BoxLine), and any group the fold refuses.
//
// Twin: Models/AnonymousLine.swift on SwiftUI.

import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.InheritedInk
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.layout.InlineAtomSpacing
import com.styleconverter.runtime.spacing.TextAmongBlocks
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.InlineSpanRing
import com.styleconverter.runtime.typography.inline.LineBoxChildMetrics
import com.styleconverter.runtime.typography.inline.LinePieces
import com.styleconverter.runtime.typography.inline.MemberChain
import com.styleconverter.runtime.typography.inline.WordBox
import kotlinx.serialization.json.JsonPrimitive

internal object AnonymousLine {

    /** Containers whose children are laid out in lines: not flex, grid or table. */
    private val LINED = setOf("BLOCK", "INLINE", "INLINE_BLOCK", "LIST_ITEM", "FLOW_ROOT", "TABLE_CELL", "TABLE_CAPTION")

    fun applied(root: IRComponent): IRComponent = walk(root, emptyList())

    /**
     * [box] without its `display: none` children where the others share lines: they make no box (css-display-3 §2.6), and
     * one of them was enough to take the line apart. A child that a state or a media rule can show again stays.
     */
    internal fun withoutHidden(box: IRComponent): IRComponent {
        val children = box.children ?: return box
        val (hidden, seen) = children.partition { display(it) == "NONE" && it.selectors.isEmpty() && it.media.isEmpty() }
        if (hidden.isEmpty() || seen.isEmpty() || display(box).let { it != null && it !in LINED } || !seen.all(LinePieces::isInline)) return box
        val names = hidden.flatMapTo(HashSet()) { listOf(it.name, it.id) }
        // The spaces on its two sides meet and are one (css-text-3 §4.1.1).
        val runs = box.runs?.filter { it.child == null || it.child !in names }?.fold(emptyList<IRRun>()) { out, run ->
            val text = run.text
            val last = out.lastOrNull()?.text
            if (text == null || last == null) out + run
            else out.dropLast(1) + IRRun(text = last + if (last.endsWith(' ')) text.removePrefix(" ") else text)
        }
        return box.copy(children = seen, runs = runs)
    }

    private fun walk(root: IRComponent, inherited: List<IRProperty>): IRComponent {
        val box = withoutHidden(root)
        val children = box.children
        if (children.isNullOrEmpty()) return box
        val merged = ComponentRenderer.mergeInherited(box.properties, inherited)
        val down = merged.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }
        val walked = children.map { walk(it, down) }
        // Untouched children keep the instance: render keys and frozen captures.
        val out = if (walked.indices.all { walked[it] === children[it] }) box else box.copy(children = walked)
        AnonymousLineCut.cut(out, down)?.let { return it }
        if (!takesLines(out) || isChain(out) || isVertical(merged)) return out
        return withLines(out, merged, down)
    }

    /** `display` as declared, upper case with underscores; null when it is not declared. */
    fun display(c: IRComponent): String? =
        LineBoxChildMetrics.keyword(c.properties, "Display")?.uppercase()?.replace('-', '_')

    private fun takesLines(box: IRComponent): Boolean =
        box.runs.isNullOrEmpty() && box._text.isNullOrBlank() && display(box).let { it == null || it in LINED }

    /** An inline wrapper around one box, which MemberChain draws as that box; it knows no runs. */
    private fun isChain(box: IRComponent): Boolean =
        box._tag?.lowercase() in InlineSpanRing.STYLED_MEMBER_TAGS && MemberChain.unwrap(box) is MemberChain.Result.Merged

    /** The vertical lines have their own path (VerticalTextFlow). */
    private fun isVertical(properties: List<IRProperty>): Boolean {
        val mode = properties.lastOrNull { it.type == "WritingMode" } ?: return false
        return ValueExtractors.extractKeyword(mode.data)?.uppercase()?.replace('-', '_') != "HORIZONTAL_TB"
    }

    /** A word on a plain ground, alone in its block, is drawn right as a box already. */
    private fun isLoneGround(children: List<IRComponent>): Boolean {
        val only = children.singleOrNull() ?: return false
        if (only.properties.none { it.type == "BackgroundColor" }) return false
        return only.properties.none {
            (it.type.startsWith("Padding") || it.type.endsWith("Radius")) && ValueExtractors.extractDp(it.data)?.value != 0f
        }
    }

    private fun withLines(box: IRComponent, merged: List<IRProperty>, inherited: List<IRProperty>): IRComponent {
        val children = box.children.orEmpty()
        if (children.all(::isMember)) {
            if (children.all(::isBreak) || isLoneGround(children)) return box
            val runs = runs(children)
            return if (lines(children, runs, merged, box.lang)) box.copy(runs = runs) else box
        }
        // Boxes among the words: BoxLine sets a word or a lone box, a longer text has to break between them.
        if (children.all(LinePieces::isInline)) {
            val long = children.any { !LinePieces.isAtom(it) && !isBreak(it) && !isWord(it) }
            if (!long && BoxLine.groups(children) != null) return box
            val runs = runs(children)
            return if (LinePieces.of(runs, children, merged) != null) box.copy(runs = runs) else box
        }
        // Among blocks only: beside an inline-block or an image the group shares ITS line.
        if (!children.all { isMember(it) || TextAmongBlocks.isInFlowBlock(it) || ComponentRenderer.isOutOfFlowChild(it.properties) }) return box
        val out = mutableListOf<IRComponent>()
        val group = mutableListOf<IRComponent>()
        var lines = 0
        fun close() {
            if (group.isEmpty()) return
            val runs = runs(group)
            if (group.all(::isBreak) || isLoneGround(group) || !lines(group, runs, inherited, box.lang)) out += group
            else { out += line(group[0], group.toList(), null, runs, box.lang); lines++ }
            group.clear()
        }
        for (child in children) if (isMember(child)) group += child else { close(); out += child }
        close()
        return if (lines == 0) box else box.copy(children = out)
    }

    /** The anonymous block around a line; named after its first box, or the box it is cut from. */
    fun line(named: IRComponent, children: List<IRComponent>?, text: String?, runs: List<IRRun>?, lang: String?): IRComponent =
        IRComponent(id = named.id + "#line", name = named.name + "#line",
            properties = listOf(IRProperty("Display", JsonPrimitive("BLOCK"))),
            children = children, _text = text, lang = lang, runs = runs, isMade = true)

    /** The children in order, a space where the source has one between two of them. */
    fun runs(children: List<IRComponent>): List<IRRun> = children.flatMapIndexed { i, child ->
        val member = IRRun(child = child.name.ifEmpty { child.id })
        val space = InlineAtomSpacing.after(listOf(child))[0] && i + 1 < children.size
        if (space) listOf(member, IRRun(text = " ")) else listOf(member)
    }

    private fun isWord(c: IRComponent) = c.children.isNullOrEmpty() && ' ' !in c._text.orEmpty().trim()

    private fun isBreak(c: IRComponent): Boolean = c._tag?.lowercase() == "br"

    /** Text in a phrase tag, or a `<br>`, in the flow and without generated content. */
    fun isMember(child: IRComponent): Boolean {
        // A `<br>` with a line height of its own makes a line the fold does not model.
        if (isBreak(child)) return child.properties.none { it.type == "LineHeight" }
        // A badge of one word stands in the line like a span.
        val c = WordBox.asSpan(child) ?: child
        val tag = c._tag?.lowercase() ?: return false
        if (tag !in InlineSpanRing.STYLED_MEMBER_TAGS || c.pseudos != null) return false
        // Weights set on a part of the text (`textStyles`) do not travel through the fold.
        if (!c.textStyles.isNullOrEmpty() || (c._text.isNullOrEmpty() && c.runs.isNullOrEmpty())) return false
        // `mark` without a colour keeps the browser's; in a line it would take the paragraph's.
        if (c.properties.none { it.type == "Color" } && InheritedInk.withheld(true, true, tag)) return false
        if (ComponentRenderer.isOutOfFlowChild(c.properties)) return false
        if (LineBoxChildMetrics.keyword(c.properties, "Float").let { it != null && it != "none" }) return false
        return display(c).let { it == null || it == "INLINE" }
    }

    /** Does a line take these runs: as one paragraph, or piece by piece? */
    fun lines(children: List<IRComponent>, runs: List<IRRun>, properties: List<IRProperty>, lang: String?): Boolean =
        // One phrase alone, which the paragraph refuses, draws its own text as a box.
        folds(children, runs, properties, lang) || runs.size > 1 && LinePieces.of(runs, children, properties) != null

    /** Does the paragraph fold take this line as a whole? */
    fun folds(children: List<IRComponent>, runs: List<IRRun>, properties: List<IRProperty>, lang: String?): Boolean {
        val plan = InlineRunPlan.resolve(runs, children) ?: return false
        return plan.unreferenced.isEmpty() &&
            InlineRunFold.fold(plan.entries, children, properties, lang) is InlineRunFold.Outcome.Folded
    }
}
