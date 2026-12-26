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
 * either side of an inline block; white space at a line end takes no room.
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
        val started = lines.last().isNotEmpty()
        var gap = if (started && atoms[i].spaceBefore) space else 0.0
        val breakable = atoms[i].spaceBefore || atoms[i].box || (i > 0 && atoms[i - 1].box)
        // Half a pixel of slack: each atom was measured to a whole pixel.
        val over = breakable && limit != null && cursor + gap + heights[i] > limit + 0.5
        wrapped = wrapped || (started && over)
        if (started && (over || atoms[i].breakBefore)) {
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
    // A paragraph that had to wrap fills the available length (fit-content,
    // css-sizing-3 §5.1); forced breaks alone leave it as long as its lines.
    val height = if (wrapped) max(longest, limit ?: 0.0) else longest
    return VerticalBoxLine.Placement(x.toList(), y.toList(), whole(width), whole(height))
}

/** Nearest pixel, halves up (Swift's `rounded()` agrees for positives). */
private fun whole(v: Double): Int = floor(v + 0.5).toInt()

/** The line as a layout: [content] emits one child per atom in order, then the two probes. */
@Composable
internal fun VerticalBoxLineLayout(
    atoms: List<VerticalBoxLine.Atom>,
    rightToLeft: Boolean,
    /** The box declares its own height or max-height: that is its lines' limit. */
    ownSized: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val counts = ownSized || VerticalLineLimit.LocalScope.current.own.counts
    // The initial containing block's height, in CSS px.
    val pagePx = LocalComposedViewport.current?.heightPx?.toDouble()
    VerticalBoxLineMeasure(atoms, rightToLeft, counts, pagePx, modifier, content)
}

@Composable
private fun VerticalBoxLineMeasure(
    atoms: List<VerticalBoxLine.Atom>,
    rightToLeft: Boolean,
    counts: Boolean,
    pagePx: Double?,
    modifier: Modifier,
    content: @Composable () -> Unit,
) = Layout(content = content, modifier = modifier) { measurables, constraints ->
    val density = 1.dp.toPx().toDouble()
    // Unbounded: a word is one line of its own length.
    val placed = measurables.map { it.measure(Constraints()) }
    val n = atoms.size
    // One space = "n n" minus "nn", measured by the text machinery itself.
    val space = if (placed.size >= n + 2) max(0, placed[n].height - placed[n + 1].height) / density else 0.0
    // The available inline size (§7.3.1): the height this box may take when
    // it comes from the containing block or a scroller, else the page's.
    val limit = if (counts && constraints.hasBoundedHeight) constraints.maxHeight / density else pagePx
    val at = VerticalBoxLine.place(
        atoms, placed.take(n).map { it.width / density }, placed.take(n).map { it.height / density },
        space, limit, rightToLeft)
    layout(
        constraints.constrainWidth((at.width * density).toInt()),
        constraints.constrainHeight((at.height * density).toInt()),
    ) {
        placed.forEachIndexed { i, p ->
            // The probes are hidden; they rest at the origin.
            if (i < n) p.place((at.x[i] * density).toInt(), (at.y[i] * density).toInt()) else p.place(0, 0)
        }
    }
}
