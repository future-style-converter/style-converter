package com.styleconverter.runtime.layout

// ── Wave 60 (floats) — a float that is a child of `<body>` ───────────────
//
// The converter writes the children of the body as roots next to each other, and the page
// stacks them. An information box (`<table style="float: right">`) between them stood on a
// line of its own, with the article below it. Here all roots of such a page become the
// children of one block without declarations, which FloatFlowHost takes like any other: the
// text beside a tall box reaches past the next root, so a pair of neighbours would not do.
//
// Runs behind RootFloatForest and only where that found nothing: its shapes are drawn right.
//
// Twin: layout/RootFloatFlow.swift on SwiftUI.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.typography.inline.LinePieces

object RootFloatFlow {

    const val SUFFIX = "#float-page"

    /** [roots] with everything behind the body in one float host, or [roots] itself. */
    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        val bodies = roots.takeWhile { it.role == "body-root" }
        val blocks = roots.drop(bodies.size)
        if (bodies.size > 1 || blocks.none(FloatFlowItems::floats)) return roots
        return bodies + (host(blocks, bodies.firstOrNull()) ?: return roots)
    }

    private fun host(blocks: List<IRComponent>, body: IRComponent?): IRComponent? {
        fun refused(reason: String): IRComponent? {
            PropertyTracker.logOnce("float-flow:page:$reason:${blocks[0].id}",
                "text beside a float of the body: $reason, the roots stay stacked")
            return null
        }
        // Another pass has made a block of some roots already.
        if (blocks.any { '#' in it.id }) return refused("other-plan")
        if (body != null) {
            // The body lays its children out itself, or is a box with a place of its own.
            if (!body.children.isNullOrEmpty() || !body._text.isNullOrEmpty()) return refused("body-content")
            if (AnonymousLine.display(body) !in setOf(null, "BLOCK", "FLOW_ROOT")) return refused("body-display")
        }
        // Words of the body between its blocks belong to a line that is not on the wire.
        if (blocks.any(LinePieces::isInline)) return refused("inline-root")
        val block = IRComponent(id = blocks[0].id + SUFFIX, name = blocks[0].name + SUFFIX, children = blocks, isMade = true)
        val modes = body?.properties.orEmpty().filter { it.type == "WritingMode" || it.type == "Direction" }
        return when (val answer = FloatFlowHost.claim(block, modes)) {
            is FloatFlowHost.Answer.Refused -> refused(answer.reason)
            // Beside a float there has to be something it can stand next to.
            is FloatFlowHost.Answer.Claimed -> if (blocks.dropWhile { !FloatFlowItems.floats(it) }.any {
                    FloatFlowItems.kind(it, block, emptyList()) == FloatItem.Kind.Block && hasText(it) }) answer.host else refused("no-text")
        }
    }

    private fun hasText(box: IRComponent): Boolean = !box._text.isNullOrBlank() || box.children.orEmpty().any(::hasText)
}
