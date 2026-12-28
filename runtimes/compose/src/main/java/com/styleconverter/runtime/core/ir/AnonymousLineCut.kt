package com.styleconverter.runtime.core.ir

// ── Wave 60 — a sentence cut by a block ──────────────────────────────────
//
// A block whose `meta.runs` name phrase members and blocks: the paragraph fold
// refuses the blocks, and every piece of the sentence stood on a line of its own.
// CSS 2.1 §9.2.1.1: the inline content between two blocks is one anonymous block
// box. Each stretch of runs becomes that box, the blocks stay.
//
// Only when there is something to gain and nothing to lose: at least one phrase
// member and one block, every child named by the runs in order, every stretch with
// members foldable, collapsible white space, no generated content, no styled pieces
// of the box's own text (`meta.textStyles`).
//
// Twin: Models/AnonymousLineCut.swift on SwiftUI.

import com.styleconverter.runtime.spacing.TextAmongBlocks
import com.styleconverter.runtime.typography.inline.LinePieces
import com.styleconverter.runtime.typography.inline.StackedRunText

internal object AnonymousLineCut {

    private val CUTS = setOf(null, "BLOCK", "LIST_ITEM", "FLOW_ROOT", "TABLE_CELL")

    private sealed interface Piece {
        class Block(val child: IRComponent) : Piece
        class Line(val runs: List<IRRun>, val members: List<IRComponent>) : Piece
    }

    /** [box] with its lines in boxes of their own, or null for every other shape. */
    fun cut(box: IRComponent, inherited: List<IRProperty>): IRComponent? {
        val runs = box.runs ?: return null
        val children = box.children ?: return null
        if (box.pseudos != null || !box.textStyles.isNullOrEmpty()) return null
        if (children.none(TextAmongBlocks::isInFlowBlock) || children.none(::stands)) return null
        if (!children.all { TextAmongBlocks.isInFlowBlock(it) || stands(it) }) return null
        if (StackedRunText.preservesSpaces(inherited) || AnonymousLine.display(box) !in CUTS) return null
        val pieces = pieces(runs, children) ?: return null
        val out = mutableListOf<IRComponent>()
        pieces.forEachIndexed { n, piece ->
            when (piece) {
                is Piece.Block -> out += piece.child
                is Piece.Line -> {
                    val line = trimmed(piece.runs)
                    if (line.isEmpty()) return@forEachIndexed
                    val host = IRComponent(id = "${box.id}#$n", name = "${box.name}#$n")
                    if (piece.members.isEmpty()) {
                        out += AnonymousLine.line(host, null, line.mapNotNull { it.text }.joinToString(""), null, box.lang)
                    } else {
                        if (!AnonymousLine.lines(piece.members, line, inherited, box.lang)) return null
                        out += AnonymousLine.line(host, piece.members, null, line, box.lang)
                    }
                }
            }
        }
        return box.copy(_text = null, children = out, runs = null)
    }

    /** A phrase member, or a box that stands on a line (LinePieces). */
    private fun stands(c: IRComponent) = AnonymousLine.isMember(c) || LinePieces.isInline(c)

    /** The runs cut at every block; null when they do not name each child once and in order. */
    private fun pieces(runs: List<IRRun>, children: List<IRComponent>): List<Piece>? {
        val out = mutableListOf<Piece>()
        var line = mutableListOf<IRRun>()
        var members = mutableListOf<IRComponent>()
        var next = 0
        for (run in runs) {
            val key = run.child
            if (key == null) { line += run; continue }
            val child = children.getOrNull(next)?.takeIf { it.name == key || it.id == key } ?: return null
            next++
            if (stands(child)) { line += run; members += child; continue }
            out += Piece.Line(line, members)
            out += Piece.Block(child)
            line = mutableListOf()
            members = mutableListOf()
        }
        out += Piece.Line(line, members)
        return out.takeIf { next == children.size }
    }

    /** White space at the two ends of a line hangs (css-text-3 §4.1.2). */
    fun trimmed(runs: List<IRRun>): List<IRRun> {
        val out = runs.toMutableList()
        while (true) {
            val cut = (out.firstOrNull()?.text ?: break).trimStart()
            if (cut.isNotEmpty()) { out[0] = IRRun(text = cut); break }
            out.removeAt(0)
        }
        while (true) {
            val cut = (out.lastOrNull()?.text ?: break).trimEnd()
            if (cut.isNotEmpty()) { out[out.lastIndex] = IRRun(text = cut); break }
            out.removeAt(out.lastIndex)
        }
        return out
    }
}
