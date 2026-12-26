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
// Scope, on purpose narrow: ltr, sideways glyphs, collapsing white space,
// start alignment, leaf inline blocks. Everything else keeps its flow.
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
import kotlin.math.floor
import kotlin.math.max
import kotlinx.serialization.json.JsonPrimitive

internal object VerticalBoxLine {

    /** Id suffix of an anonymous word leaf. */
    const val WORD_MARK = "#vline-word"

    /** Id suffix of the probes; the first one also carries the atom codes. */
    const val PROBE_MARK = "#vline-probe"

    /** One thing on the line: a word or an inline block. [spaceBefore]:
     *  collapsed white space stands before it. */
    data class Atom(
        val box: Boolean = false,
        val spaceBefore: Boolean = false,
        val text: String? = null,
        val childKey: String? = null,
    )

    /** Where each atom goes, and how big the lines are together (CSS px). */
    data class Placement(val x: List<Int>, val y: List<Int>, val width: Int, val height: Int)

    /** Declarations this line does not model; a container with one is refused. */
    private val REFUSED = setOf(
        "WhiteSpace", "WhiteSpaceCollapse", "TextWrap", "TextWrapMode", "LetterSpacing",
        "WordSpacing", "TextIndent", "TextCombineUpright", "ColumnCount", "ColumnWidth",
    )

    /** The runs as atoms. White space collapses and is dropped at both ends. */
    fun atoms(runs: List<IRRun>): List<Atom> {
        val out = ArrayList<Atom>()
        var space = false
        for (run in runs) {
            val key = run.child
            if (key != null) {
                out += Atom(box = true, spaceBefore = space, childKey = key)
                space = false
                continue
            }
            val word = StringBuilder()
            for (ch in run.text.orEmpty()) {
                val blank = ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r' || ch == '\u000C'
                if (!blank) { word.append(ch); continue }
                if (word.isNotEmpty()) { out += Atom(spaceBefore = space, text = word.toString()); word.clear(); space = false }
                space = out.isNotEmpty()
            }
            if (word.isNotEmpty()) { out += Atom(spaceBefore = space, text = word.toString()); space = false }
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
        val runs = component.runs.orEmpty()
        val children = component.children.orEmpty()
        val effective = component.properties
        if (runs.isEmpty() || component._text.isNullOrEmpty() || children.isEmpty()) return null
        if (component.pseudos != null || !component.decorations.isNullOrEmpty()) return null
        // A list item's marker is not on this line yet.
        if (component._tag?.lowercase() == "li") return null
        val axis = TextExtractor.extractWritingModeConfig(effective.map { it.type to it.data })
        val mode = axis.writingMode
        if (mode != WritingModeValue.VERTICAL_RL && mode != WritingModeValue.VERTICAL_LR) return null
        if (axis.direction == DirectionValue.RTL || effective.any { it.type in REFUSED }) return null
        if (keyword("Display", effective) !in setOf("", "BLOCK", "FLOW_ROOT", "INLINE_BLOCK")) return null
        if (keyword("TextAlign", effective) !in setOf("", "START", "LEFT")) return null
        val list = atoms(runs)
        // Every child is on the line exactly once, as a leaf inline block.
        if (list.count { it.box } != children.size || list.none { !it.box }) return null
        val parts = ArrayList<IRComponent>()
        list.forEachIndexed { i, atom ->
            if (atom.childKey != null) {
                val child = children.firstOrNull { it.name == atom.childKey || it.id == atom.childKey }
                if (child == null || parts.any { it.id == child.id } || !isLeafInlineBlock(child)) return null
                parts += child
            } else {
                val word = atom.text.orEmpty()
                // Upright glyphs advance differently (UprightLineMetrics).
                if (VerticalTextFlow.runOrientation(mode, axis.textOrientation, word) == GlyphOrientation.UPRIGHT) {
                    return null
                }
                parts += leaf(component, "$WORD_MARK$i", word, hidden = false)
            }
        }
        val codes = list.joinToString("") {
            if (it.box) (if (it.spaceBefore) "B" else "b") else (if (it.spaceBefore) "W" else "w")
        }
        parts += leaf(component, "${PROBE_MARK}0:$codes", "n n", hidden = true)
        parts += leaf(component, "${PROBE_MARK}1", "nn", hidden = true)
        // No `runs` and no text: the children are the whole content now.
        return component.copy(children = parts, _text = null, runs = null)
    }

    /** `vertical-rl`: the first line is the rightmost (css-writing-modes-4 §3.1). */
    fun startsAtRight(component: IRComponent): Boolean =
        TextExtractor.extractWritingModeConfig(component.properties.map { it.type to it.data })
            .writingMode == WritingModeValue.VERTICAL_RL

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
        val codes = id.substring(at + PROBE_MARK.length + 2)
        if (codes.length != children.size - 2) return null
        return codes.map { Atom(box = it == 'b' || it == 'B', spaceBefore = it == 'B' || it == 'W') }
    }

    /**
     * Greedy lines (CSS 2.1 §9.4.2). A line may break at white space and on
     * either side of an inline block; white space at a line end takes no room.
     * [rightToLeft]: the first line is the rightmost (`vertical-rl`).
     */
    fun place(
        atoms: List<Atom>, widths: List<Double>, heights: List<Double>,
        space: Double, limit: Double?, rightToLeft: Boolean,
    ): Placement {
        val lines = arrayListOf(ArrayList<Int>())
        val tops = DoubleArray(atoms.size)
        var cursor = 0.0
        var longest = 0.0
        for (i in atoms.indices) {
            if (i >= heights.size) break
            val started = lines.last().isNotEmpty()
            var gap = if (started && atoms[i].spaceBefore) space else 0.0
            val breakable = atoms[i].spaceBefore || atoms[i].box || (i > 0 && atoms[i - 1].box)
            // Half a pixel of slack: each atom was measured to a whole pixel.
            if (started && breakable && limit != null && cursor + gap + heights[i] > limit + 0.5) {
                lines += ArrayList<Int>()
                cursor = 0.0
                gap = 0.0
            }
            tops[i] = cursor + gap
            cursor = tops[i] + heights[i]
            longest = max(longest, cursor)
            lines.last() += i
        }
        // Each line is as thick as its thickest atom; the atoms share its centre.
        val thick = lines.map { line -> line.maxOfOrNull { widths[it] } ?: 0.0 }
        val width = thick.sum()
        val x = IntArray(atoms.size)
        val y = IntArray(atoms.size)
        var before = 0.0
        lines.forEachIndexed { n, line ->
            val left = if (rightToLeft) width - before - thick[n] else before
            for (i in line) {
                x[i] = whole(left + (thick[n] - widths[i]) / 2)
                y[i] = whole(tops[i])
            }
            before += thick[n]
        }
        // A wrapped paragraph fills the available length (fit-content, css-sizing-3 §5.1).
        val height = if (lines.size > 1) max(longest, limit ?: 0.0) else longest
        return Placement(x.toList(), y.toList(), whole(width), whole(height))
    }

    /** Nearest pixel, halves up (Swift's `rounded()` agrees for positives). */
    private fun whole(v: Double): Int = floor(v + 0.5).toInt()
}
