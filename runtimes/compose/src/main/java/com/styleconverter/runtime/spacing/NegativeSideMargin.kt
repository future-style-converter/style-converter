package com.styleconverter.runtime.spacing

// ── Wave 60, round 3 — `margin: 0 -12px` ─────────────────────────────────
//
// A block without a width is as wide as its container less its two side margins
// (CSS 2.1 §10.3.3), so negative ones make it wider: the picture that runs to the edges of
// a padded card, a row of columns that takes back the gutter. The runtime moved the box by
// the difference and kept its width.
//
// The step stands where the margin stands: it offers the box the wider line and puts it at
// its new start. A box that does not take the offer (it has a width of its own) is measured
// as before and only moves. Twin: StyleEngine/spacing/NegativeSideMargin.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal object NegativeSideMargin {

    /** [left] and [right] are the margins; positive ones count as 0 here (they are padding). */
    fun modifier(left: Dp, right: Dp): Modifier = Modifier.layout { measurable, constraints ->
        val start = left.coerceAtMost(0.dp).roundToPx()
        val more = -(start + right.coerceAtMost(0.dp).roundToPx())
        val wide = if (!constraints.hasBoundedWidth) constraints else constraints.copy(
            // A width fixed from outside is the width with the margins: the box is wider than it.
            minWidth = if (constraints.hasFixedWidth) constraints.maxWidth + more else constraints.minWidth,
            maxWidth = constraints.maxWidth + more)
        val placeable = measurable.measure(wide)
        // It took the wider line: in its container it counts with its margins, so as the line itself.
        // Without a limit nothing was taken: who asks like that counts the margin itself (FlexNowrapLine).
        val filled = constraints.hasBoundedWidth && placeable.width > constraints.maxWidth
        layout(if (filled) maxOf(0, placeable.width - more) else placeable.width, placeable.height) {
            placeable.place(if (filled) start else start - minOf(0, right.roundToPx()), 0)
        }
    }
}
