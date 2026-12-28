package com.styleconverter.runtime.spacing

// Wave 57, lane L9 (U7) - a block container that holds its own text AND block
// children, the shape of css-lists/counter-list-item: "Ordered lists", then
// three `<ol>`. Two rules of CSS 2.1 the runtime did not apply to it:
//
// 1. 9.2.2.1: white space between two blocks makes no box. `meta.runs` keeps
//    the space between two lists as an entry, and each was painted as an empty
//    20px line ([withoutBlockGaps]).
// 2. 8.3.1: a line box keeps the margins on its two sides apart, everything
//    else collapses as usual. The collapse plan gave up on any container with
//    text, so the lists lost their browser margins ([breaks]).
//
// Twin: runtimes/swiftui/.../StyleEngine/spacing/TextAmongBlocks.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.typography.inline.StackedRunText

internal object TextAmongBlocks {

    /**
     * [plan] without the white-space-only runs that stand between two block
     * boxes, or between one and the container's edge. Between two inline boxes the
     * space is a real word space and stays. Wave 60, round 7: with a block or the edge on ONE
     * side it is the first or the last of its line, and goes too (css-text-3 §4.1.2): the blanks
     * around a `<textarea>` between a heading and a paragraph were two empty lines.
     */
    fun withoutBlockGaps(plan: InlineRunPlan.Plan, host: IRComponent): InlineRunPlan.Plan {
        // `white-space: pre` and its kin keep every space, and its line.
        if (StackedRunText.preservesSpaces(host.properties)) return plan
        val children = host.children.orEmpty()
        // No entry on that side means the container's own edge.
        fun blockOrEdge(i: Int): Boolean = when (val e = plan.entries.getOrNull(i)) {
            null -> true
            is InlineRunPlan.Entry.Child -> isInFlowBlock(children[e.index])
            is InlineRunPlan.Entry.Text -> false
        }
        val kept = plan.entries.filterIndexed { i, e ->
            !(e is InlineRunPlan.Entry.Text && isGap(e.text) && (blockOrEdge(i - 1) || blockOrEdge(i + 1)))
        }
        // The same object when nothing went, so callers can compare cheaply.
        return if (kept.size == plan.entries.size) plan else plan.copy(entries = kept)
    }

    /**
     * Where [c]'s own text stands among its children: the index of the child it
     * directly precedes, or the child count for text after the last one.
     *
     * @return empty when [c] has no text; null when the margins around its text
     *   cannot be described this way (inline children, runs out of order),
     *   which keeps the container without a collapse plan.
     */
    fun breaks(c: IRComponent): Set<Int>? {
        if (c._text.isNullOrEmpty()) return emptySet()
        val children = c.children.orEmpty()
        // An inline child shares a line with the text; only blocks have the
        // simple picture "line, margin, box, margin, line".
        if (children.isEmpty() || !children.all(::isInFlowBlock)) return null
        // Without `meta.runs` the text is painted first, as one leading line.
        val plan = InlineRunPlan.resolve(c.runs, children)?.let { withoutBlockGaps(it, c) }
            ?: return setOf(0)
        // A child the runs do not name is painted after them: not modelled.
        if (plan.unreferenced.isNotEmpty()) return null
        val out = mutableSetOf<Int>()
        // The child the walk expects next; the runs must name them in order.
        var next = 0
        for (entry in plan.entries) when (entry) {
            is InlineRunPlan.Entry.Text -> out += next
            is InlineRunPlan.Entry.Child -> if (entry.index == next) next++ else return null
        }
        return out
    }

    /** Does [c]'s own text close the given edge, or is its place unknown? */
    fun closesEdge(c: IRComponent, edgeIsTop: Boolean): Boolean {
        val breaks = breaks(c) ?: return true
        return (if (edgeIsTop) 0 else c.children.orEmpty().size) in breaks
    }

    /** Only collapsible white space (css-text-3 4.1): U+00A0 is a real character. */
    fun isGap(text: String): Boolean = text.all { it in " \t\n\r\u000C" }

    /** A block-level box that takes part in the flow (CSS 2.1 9.2.1, 9.3.1, 9.5). */
    internal fun isInFlowBlock(c: IRComponent): Boolean =
        StackedRunText.isBlockLevel(c) && !NestedHoistChain.hasNoFlowBox(c)
}
