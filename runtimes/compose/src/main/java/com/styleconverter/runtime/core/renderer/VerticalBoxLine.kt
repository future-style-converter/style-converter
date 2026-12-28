package com.styleconverter.runtime.core.renderer

// Wave 58 (lane L5, U1) — a vertical line made of boxes.
//
// Words and inline blocks of one paragraph follow each other along the INLINE
// axis, which runs down in `vertical-rl`/`-lr`, and wrap at the available
// inline size into lines that stack along the block axis
// (css-writing-modes-4 §6, §7.3.1; CSS 2.1 §9.4.2). The runtime had no such
// line: text with an inline block went through the horizontal fold or the
// block stack, so the green box of css-writing-modes/available-size-001 did
// not stand at the head of the second line.
//
// How: the container is rewritten once. Every word becomes an anonymous text
// leaf, the inline blocks stay, and two hidden probes ("n n" and "nn") follow
// whose length difference is the advance of one space in the used font.
// [VerticalBoxLineLayout] then breaks and places them with [place].
//
// Wave 59 (lane L5, U1): a word of shapes ("▸") is an atom too. It stands
// upright between sideways words, which one turned label cannot draw. And in
// `direction: rtl` the line starts at the bottom (VerticalLineBidi). (U2) So is
// an upright span between sideways words (UprightSpans), and the lines may stand
// at their end (`text-align: right | end`).
//
// Scope, on purpose narrow: sideways glyphs, shapes and upright spans, collapsing
// white space, no centring, leaf inline blocks. Everything else keeps its flow.
// SwiftUI twin: Renderer/VerticalBoxLine.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.text.DirectionValue
import com.styleconverter.runtime.typography.text.GlyphOrientation
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.VerticalTextFlow
import com.styleconverter.runtime.typography.text.WritingModeValue
import com.styleconverter.runtime.typography.wrapping.SoftHyphenPolicy
import com.styleconverter.runtime.typography.wrapping.WordBreakOpportunities
import kotlinx.serialization.json.JsonPrimitive

internal object VerticalBoxLine {

    /** Id suffix of an anonymous word leaf. */
    const val WORD_MARK = "#vline-word"

    /** Id suffix of the probes; the first one also carries the atom codes. */
    const val PROBE_MARK = "#vline-probe"

    private const val SOFT_HYPHEN = SoftHyphenPolicy.SOFT_HYPHEN

    /** What a word broken at a soft hyphen shows (css-text-4 §5.3, `auto`). */
    private const val HYPHEN = WordBreakOpportunities.DEFAULT_HYPHEN_CHARACTER

    /** One thing on the line: a word or an inline block. [spaceBefore]:
     *  collapsed white space stands before it. [breakBefore]: a forced line
     *  break (`<br>`) does. [softBefore]: a soft hyphen does, so the word may
     *  break there; the [hyphen] atom before it then shows (css-text-3 §5.3).
     *  [leftToRight]: null when the lines start at the top; when they stand at
     *  the bottom, whether the atom belongs to a left-to-right run
     *  (VerticalLineBidi.resolve; in an ltr paragraph all of them do). */
    data class Atom(
        val box: Boolean = false,
        val spaceBefore: Boolean = false,
        val breakBefore: Boolean = false,
        val softBefore: Boolean = false,
        val hyphen: Boolean = false,
        val text: String? = null,
        val childKey: String? = null,
        val leftToRight: Boolean? = null,
    )

    /** Where each atom goes, and how big the lines are together (CSS px).
     *  [hidden]: hyphens at which no line broke. */
    data class Placement(
        val x: List<Int>, val y: List<Int>, val width: Int, val height: Int,
        val hidden: Set<Int> = emptySet(),
    )

    /** Declarations this line does not model; a container with one is refused. */
    private val REFUSED = setOf(
        "WhiteSpace", "WhiteSpaceCollapse", "TextWrap", "TextWrapMode", "LetterSpacing",
        "WordSpacing", "TextIndent", "TextCombineUpright", "ColumnCount", "ColumnWidth",
        "HyphenateCharacter",
    )

    /**
     * The runs as atoms. White space collapses and is dropped at the ends of
     * the paragraph and around a forced break (css-text-3 §4.1.2). [breaks]
     * names the children that are line breaks, [spans] those that are words of
     * another orientation, with their text. Empty when the paragraph has an
     * empty line (two breaks in a row, or one at the start): not modelled.
     */
    fun atoms(runs: List<IRRun>, breaks: Set<String> = emptySet(), spans: Map<String, String> = emptyMap()): List<Atom> {
        val out = ArrayList<Atom>()
        var space = false
        var forced = false
        // One word, cut at its soft hyphens; each cut carries the hyphen it may show.
        fun add(word: String) {
            word.split(SOFT_HYPHEN).filter { it.isNotEmpty() }.forEachIndexed { n, piece ->
                if (n > 0) out += Atom(hyphen = true, text = HYPHEN)
                out += if (n > 0) Atom(softBefore = true, text = piece)
                else Atom(spaceBefore = space, breakBefore = forced, text = piece)
            }
        }
        for (run in runs) {
            val key = run.child
            if (key != null && key in breaks) {
                if (forced || out.isEmpty()) return emptyList()
                forced = true
                space = false
                continue
            }
            if (key != null) {
                out += Atom(box = key !in spans, spaceBefore = space, breakBefore = forced, childKey = key,
                    text = spans[key]?.trim())
                space = false
                forced = false
                continue
            }
            val word = StringBuilder()
            for (ch in run.text.orEmpty()) {
                val blank = ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r' || ch == '\u000C'
                if (!blank) { word.append(ch); continue }
                if (word.isNotEmpty()) {
                    add(word.toString())
                    word.clear()
                    forced = false
                }
                space = out.isNotEmpty() && !forced
            }
            if (word.isNotEmpty()) {
                add(word.toString())
                space = false
                forced = false
            }
        }
        return out
    }

    /** The last keyword of [type], upper case; empty when absent. */
    private fun keyword(type: String, properties: List<IRProperty>): String =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)
            .orEmpty().uppercase().replace('-', '_')

    /** [component] (with its merged properties) with its inline content as
     *  children, or null when it is not a covered line. */
    fun rewrite(component: IRComponent): IRComponent? {
        val children = component.children.orEmpty()
        val effective = component.properties
        val text = component._text
        // A word of a line is drawn as text: a shape would be taken apart without end.
        if (text.isNullOrEmpty() || WORD_MARK in component.id) return null
        val soft = text.indexOf(SOFT_HYPHEN) >= 0
        val shapes = text.any { VerticalTextFlow.isShape(it.code) }
        // A paragraph of text alone is a line here only for its soft hyphens
        // (the turned label measures its text without them) and its shapes.
        val runs = if (children.isEmpty() && (soft || shapes)) listOf(IRRun(text = text)) else component.runs.orEmpty()
        if (runs.isEmpty() || (children.isEmpty() && !soft && !shapes)) return null
        // `hyphens: none` makes them no break opportunities (css-text-3 §5.3).
        if (soft && SoftHyphenPolicy.suppresses(keyword("Hyphens", effective))) return null
        if (component.pseudos != null || !component.decorations.isNullOrEmpty()) return null
        // A list item's marker is not on this line yet.
        if (component._tag?.lowercase() == "li") return null
        val axis = TextExtractor.extractWritingModeConfig(effective.map { it.type to it.data })
        val mode = axis.writingMode
        if (mode != WritingModeValue.VERTICAL_RL && mode != WritingModeValue.VERTICAL_LR) return null
        val rtl = axis.direction == DirectionValue.RTL
        if ((rtl && soft) || effective.any { it.type in REFUSED }) return null
        if (keyword("Display", effective) !in setOf("", "BLOCK", "FLOW_ROOT", "INLINE_BLOCK")) return null
        // `right` is the end of the line in ltr and its start in rtl.
        val align = keyword("TextAlign", effective)
        if (align !in if (rtl) setOf("", "START", "RIGHT") else setOf("", "START", "LEFT", "RIGHT", "END")) return null
        val atEnd = !rtl && align in setOf("RIGHT", "END")
        if (atEnd && soft) return null
        // Wave 60, round 8: squares of combined letters among ideographs (CombinedUpright).
        val combined = children.isNotEmpty() && children.all(CombinedUpright::isMember)
        val lineBreaks = children.filter(::isLineBreak)
        val spans = children.filter(UprightSpans::isSpan)
        val list = atoms(runs, lineBreaks.flatMap { listOf(it.name, it.id) }.toSet(),
            spans.flatMap { listOf(it.name to it._text.orEmpty(), it.id to it._text.orEmpty()) }.toMap())
        // Every child is on the line exactly once: a leaf inline block, a span or a `<br>`.
        if (list.count { it.childKey != null } + lineBreaks.size != children.size || list.none { !it.box }) return null
        // A box is a neutral for the words around it (css-writing-modes-4 §2.4);
        // upright letters are left-to-right whatever they are (§5.1).
        val leftToRight = if (!rtl) list.map { true }.takeIf { atEnd } else VerticalLineBidi.resolve(list.map {
            if (it.box) VerticalLineBidi.NEUTRAL
            else if (it.childKey != null) VerticalLineBidi.LEFT
            else VerticalLineBidi.classOf(it.text.orEmpty()) ?: return null
        })
        val parts = ArrayList<IRComponent>()
        list.forEachIndexed { i, atom ->
            if (atom.childKey != null && !atom.box) {
                val span = spans.first { it.name == atom.childKey || it.id == atom.childKey }
                parts += leaf(component, "$WORD_MARK$i", atom.text.orEmpty(), hidden = false).copy(properties = span.properties)
            } else if (atom.childKey != null) {
                val child = children.firstOrNull { it.name == atom.childKey || it.id == atom.childKey }
                    ?.let { if (CombinedUpright.isMember(it)) CombinedUpright.square(it, effective) else it }
                if (child != null && combined) { parts += child; return@forEachIndexed }
                if (child == null || parts.any { it.id == child.id } || !isLeafInlineBlock(child)) return null
                parts += child
            } else {
                val word = atom.text.orEmpty()
                // Of the upright glyphs only the shapes are known here: they
                // advance by the em box of the line's own font (UprightLineMetrics).
                val shape = word.all { VerticalTextFlow.isShape(it.code) }
                val turn = VerticalTextFlow.runOrientation(mode, axis.textOrientation, word)
                if (turn == GlyphOrientation.UPRIGHT && !shape && !combined) return null
                if (turn == GlyphOrientation.MIXED && shapes) return null
                parts += leaf(component, "$WORD_MARK$i", word, hidden = false)
            }
        }
        val codes = list.joinToString("", transform = ::code) +
            leftToRight?.joinToString("", prefix = ":") { if (it) "l" else "r" }.orEmpty()
        parts += leaf(component, "${PROBE_MARK}0:$codes", "n n", hidden = true)
        parts += leaf(component, "${PROBE_MARK}1", "nn", hidden = true)
        // No `runs` and no text: the children are the whole content now.
        return component.copy(children = parts, _text = null, runs = null)
    }

    /** `vertical-rl`: the first line is the rightmost (css-writing-modes-4 §3.1). */
    fun startsAtRight(component: IRComponent): Boolean =
        TextExtractor.extractWritingModeConfig(component.properties.map { it.type to it.data })
            .writingMode == WritingModeValue.VERTICAL_RL

    /** One letter per atom: word or box, upper case after white space, `v`/`x`
     *  after a forced break, `s` after a soft hyphen, `h` for its hyphen. */
    private fun code(atom: Atom): String = when {
        atom.hyphen -> "h"
        atom.softBefore -> "s"
        atom.breakBefore -> if (atom.box) "x" else "v"
        atom.box -> if (atom.spaceBefore) "B" else "b"
        else -> if (atom.spaceBefore) "W" else "w"
    }

    /** A `<br>`: the extractor writes it as an empty child with this role. */
    private fun isLineBreak(child: IRComponent): Boolean =
        child.role == "line-break" && child.children.isNullOrEmpty() && child._text.isNullOrEmpty()

    /** [VerticalRunEdge]: the right edge of a box that declares its width. */
    fun edge(component: IRComponent): androidx.compose.ui.Modifier = VerticalRunEdge.modifier(
        TextExtractor.extractWritingModeConfig(component.properties.map { it.type to it.data }).writingMode,
        component.properties, wptCapture = true)

    private fun isLeafInlineBlock(child: IRComponent): Boolean =
        child.children.isNullOrEmpty() && keyword("Display", child.properties) == "INLINE_BLOCK" &&
            child.properties.none { it.type in setOf("Position", "Float", "WritingMode", "VerticalAlign") }

    private fun leaf(host: IRComponent, suffix: String, text: String, hidden: Boolean): IRComponent =
        IRComponent(
            id = host.id + suffix, name = host.name + suffix, _text = text,
            // A probe is measured, never seen.
            properties = if (hidden) listOf(IRProperty("Visibility", JsonPrimitive("HIDDEN"))) else emptyList(),
        )

    /** The atoms of a rewritten container (probes excluded), or null for any other. */
    fun plan(component: IRComponent): List<Atom>? {
        val children = component.children.orEmpty()
        if (children.size < 3) return null
        val id = children[children.size - 2].id
        val at = id.indexOf("${PROBE_MARK}0:")
        if (at < 0) return null
        val codes = id.substring(at + PROBE_MARK.length + 2).substringBefore(':')
        if (codes.length != children.size - 2) return null
        val order = id.substring(at + PROBE_MARK.length + 2).substringAfter(':', "")
        return codes.mapIndexed { i, it ->
            Atom(leftToRight = order.getOrNull(i)?.let { o -> o == 'l' },
                box = it == 'b' || it == 'B' || it == 'x', spaceBefore = it == 'B' || it == 'W',
                breakBefore = it == 'v' || it == 'x', softBefore = it == 's', hyphen = it == 'h')
        }
    }
}
