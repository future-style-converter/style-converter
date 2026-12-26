package com.styleconverter.runtime.core.renderer

// Wave 58 (lane L5, U1) — the layout of a vertical line made of boxes: measures
// the atoms [VerticalBoxLine.rewrite] made and places them with
// [VerticalBoxLine.place]. SwiftUI twin: Renderer/VerticalBoxLineLayout.swift.

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.max

/**
 * Greedy lines (CSS 2.1 §9.4.2). A line may break at white space and on
 * either side of an inline block, and at a soft hyphen; white space at a line end takes no room.
 * [rightToLeft]: the first line is the rightmost (`vertical-rl`).
 */
internal fun VerticalBoxLine.place(
    atoms: List<VerticalBoxLine.Atom>, widths: List<Double>, heights: List<Double>,
    space: Double, limit: Double?, rightToLeft: Boolean,
): VerticalBoxLine.Placement {
    val lines = arrayListOf(ArrayList<Int>())
    val tops = DoubleArray(atoms.size)
    var cursor = 0.0
    var longest = 0.0
    var wrapped = false
    for (i in atoms.indices) {
        if (i >= heights.size) break
        // Placed when the line breaks after it, below; else not shown.
        if (atoms[i].hyphen) continue
        val started = lines.last().isNotEmpty()
        var gap = if (started && atoms[i].spaceBefore) space else 0.0
        val breakable = atoms[i].spaceBefore || atoms[i].softBefore || atoms[i].box || (i > 0 && atoms[i - 1].box)
        // Half a pixel of slack: each atom was measured to a whole pixel.
        val over = breakable && limit != null && cursor + gap + need(atoms, heights, i) > limit + 0.5
        wrapped = wrapped || (started && over)
        if (started && (over || atoms[i].breakBefore)) {
            if (atoms[i].softBefore) {
                tops[i - 1] = cursor
                longest = max(longest, cursor + heights[i - 1])
                lines.last() += i - 1
            }
            lines += ArrayList<Int>()
            cursor = 0.0
            gap = 0.0
        }
        tops[i] = cursor + gap
        cursor = tops[i] + heights[i]
        longest = max(longest, cursor)
        lines.last() += i
    }
    // A paragraph that had to wrap fills the available length (fit-content,
    // css-sizing-3 §5.1); forced breaks alone leave it as long as its lines.
    val height = if (wrapped) max(longest, limit ?: 0.0) else longest
    lines.forEach { placeFromBottom(atoms, it, tops, heights, space, height) }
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
    val hidden = atoms.indices.filter { atoms[it].hyphen && lines.none { line -> it in line } }.toSet()
    return VerticalBoxLine.Placement(x.toList(), y.toList(), whole(width), whole(height), hidden)
}

/** An rtl or end-aligned [line] of a paragraph [height] long: it ends at the
 *  bottom, its atoms in visual order (VerticalLineBidi). Else nothing to do. */
private fun placeFromBottom(
    atoms: List<VerticalBoxLine.Atom>, line: List<Int>, tops: DoubleArray, heights: List<Double>,
    space: Double, height: Double,
) {
    if (line.any { atoms[it].leftToRight == null }) return
    val groups = VerticalLineBidi.visual(line, atoms.map { it.leftToRight == true })
    // The white space before an atom stands on the side of its logical neighbour:
    // above it inside a Latin run, below its group between two groups.
    val gaps = line.drop(1).sumOf { if (atoms[it].spaceBefore) space else 0.0 }
    var cursor = height - line.sumOf { heights[it] } - gaps
    for (group in groups) {
        group.forEachIndexed { n, i ->
            if (n > 0 && atoms[i].spaceBefore) cursor += space
            tops[i] = cursor
            cursor += heights[i]
        }
        if (atoms[group.first()].spaceBefore) cursor += space
    }
}

/** The room atom [i] needs on a line: a piece of a word cut at soft hyphens
 *  must fit with its hyphen, or the rest of the word must fit without one. */
private fun need(atoms: List<VerticalBoxLine.Atom>, heights: List<Double>, i: Int): Double {
    if (atoms.getOrNull(i + 1)?.hyphen != true) return heights[i]
    var rest = heights[i]
    var next = i + 2
    while (next < atoms.size && atoms[next].softBefore) {
        rest += heights[next]
        next += 2
    }
    return minOf(rest, heights[i] + heights[i + 1])
}

/** Nearest pixel, halves up (Swift's `rounded()` agrees for positives). */
private fun whole(v: Double): Int = floor(v + 0.5).toInt()

/** The line as a layout: [content] emits one child per atom in order, then the two probes. */
@Composable
internal fun VerticalBoxLineLayout(
    atoms: List<VerticalBoxLine.Atom>,
    rightToLeft: Boolean,
    /** The box's own content height or max-height in CSS px, which comes first. */
    ownLimitPx: Double?,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    // §7.3.1: own size, the containing block, the nearest scroller, the page.
    val limitPx = ownLimitPx ?: VerticalLineLimit.LocalScope.current.own.px
        ?: LocalComposedViewport.current?.heightPx?.toDouble()
    VerticalBoxLineMeasure(atoms, rightToLeft, limitPx, modifier, content)
}

@Composable
private fun VerticalBoxLineMeasure(
    atoms: List<VerticalBoxLine.Atom>,
    rightToLeft: Boolean,
    limit: Double?,
    modifier: Modifier,
    content: @Composable () -> Unit,
) = Layout(content = content, modifier = modifier) { measurables, constraints ->
    val density = 1.dp.toPx().toDouble()
    // Unbounded: a word is one line of its own length.
    val placed = measurables.map { it.measure(Constraints()) }
    val n = atoms.size
    // One space = "n n" minus "nn", measured by the text machinery itself.
    val space = if (placed.size >= n + 2) max(0, placed[n].height - placed[n + 1].height) / density else 0.0
    // (The height constraint is not the available inline size: VerticalLineLimit.)
    val at = VerticalBoxLine.place(
        atoms, placed.take(n).map { it.width / density }, placed.take(n).map { it.height / density },
        space, limit, rightToLeft)
    val laidOut = constraints.constrainHeight((at.height * density).toInt())
    // In a box longer than its text such a line still stands at the bottom edge.
    val below = if (atoms.any { it.leftToRight != null }) laidOut - (at.height * density).toInt() else 0
    layout(constraints.constrainWidth((at.width * density).toInt()), laidOut) {
        placed.forEachIndexed { i, p ->
            // The probes are hidden; they rest at the origin. An unused hyphen is not placed.
            if (i in at.hidden) return@forEachIndexed
            if (i < n) p.place((at.x[i] * density).toInt(), (at.y[i] * density).toInt() + below) else p.place(0, 0)
        }
    }
}
