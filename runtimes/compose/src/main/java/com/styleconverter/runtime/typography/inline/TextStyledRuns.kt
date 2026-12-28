package com.styleconverter.runtime.typography.inline

// ── Wave 60, round 3 — bold and slanted words of a text among elements ───
//
// `Read the <a>guide</a> with <b>admin rights</b>`: the producer folds a bare `<b>` into the
// text around it and keeps it as a range (`meta.textStyles`, schema/spec/04). A label
// draws the ranges of a component that is only text (PhraseStyles). Beside elements the
// text comes from `meta.runs`, and inside a line it is a member's: there the ranges were
// lost. Each becomes the element it was, on the composed tree, and every later step
// knows it: a `<b>`, an `<i>`, or a span that is both.
//
// The offsets count in the component's whole text, whose white space is collapsed over
// the runs, so each run is found in it again. When one is not found, nothing changes and
// that is logged. Twin: typography/inline/TextStyledRuns.swift on SwiftUI.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.ir.IRTextStyle
import com.styleconverter.runtime.spacing.InlineLevel
import kotlinx.serialization.json.JsonPrimitive

internal object TextStyledRuns {

    fun applied(root: IRComponent): IRComponent {
        val children = root.children?.map(::applied)
        val box = if (children == null || children.indices.all { children[it] === root.children!![it] }) root else root.copy(children = children)
        val styles = box.textStyles ?: return box
        val text = box._text ?: return box
        val isMember = InlineLevel.holds(box) && AnonymousLine.display(box).let { it == null || it == "INLINE" }
        // A leaf that is a block draws its ranges itself.
        val runs = box.runs?.takeIf { it.isNotEmpty() } ?: if (isMember && box.children.isNullOrEmpty()) listOf(IRRun(text = text)) else return box
        if (styles.any { it.start < 0 || it.end > text.length }) return box
        val out = mutableListOf<IRRun>()
        val added = mutableListOf<IRComponent>()
        var cursor = 0
        for (run in runs) {
            val piece = run.text
            val words = piece?.trim(' ')
            if (words.isNullOrEmpty()) { out += run; continue }
            val at = text.indexOf(words, cursor)
            if (at < 0) { PropertyTracker.markUnhandled("TextStyles::run-not-found"); return box }
            cursor = at + words.length
            cut(box, piece, at - piece.indexOf(words), styles, out, added)
        }
        if (added.isEmpty()) return box
        // In the order of the runs, as every reader of children expects.
        val named = (added + box.children.orEmpty()).associateBy { it.name }
        val ordered = out.mapNotNull { r -> r.child?.let(named::get) }
        return box.copy(textStyles = null, runs = out, children = ordered + box.children.orEmpty().filter { c -> ordered.none { it === c } })
    }

    /** [piece], which starts at [at] of the whole text, as runs with a child for each range. */
    private fun cut(box: IRComponent, piece: String, at: Int, styles: List<IRTextStyle>, runs: MutableList<IRRun>, added: MutableList<IRComponent>) {
        var from = 0
        for (style in styles) {
            val start = (style.start - at).coerceIn(from, piece.length)
            val end = (style.end - at).coerceIn(start, piece.length)
            if (start == end) continue
            if (start > from) runs += IRRun(text = piece.substring(from, start))
            val name = "${box.name}#b${added.size}"
            added += IRComponent(id = "${box.id}#b${added.size}", name = name, lang = box.lang, _text = piece.substring(start, end),
                _tag = if (style.bolder) "b" else "i",
                properties = if (style.bolder && style.italic) listOf(IRProperty("FontStyle", JsonPrimitive("italic"))) else emptyList())
            runs += IRRun(child = name)
            from = end
        }
        if (from < piece.length) runs += IRRun(text = piece.substring(from))
    }
}
