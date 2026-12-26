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
import kotlin.math.max

/** The line as a layout: [content] emits one child per atom in order, then the two probes. */
@Composable
internal fun VerticalBoxLineLayout(
    atoms: List<VerticalBoxLine.Atom>,
    rightToLeft: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val counts = VerticalLineLimit.LocalScope.current.own.counts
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
