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
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlin.math.abs

internal object NegativeSideMargin {

    /** What the negative side margins of [own] take from its place in a line, in css px (0 or less): the box itself
     *  reports its border box there, and the next one stood 10px too far to the right behind a `margin-left: -10px`. */
    fun pull(own: List<IRProperty>): Pull = Pull(side(own, "MarginLeft"), side(own, "MarginRight"))

    private fun side(own: List<IRProperty>, type: String): Float =
        minOf(0f, own.lastOrNull { it.type == type }?.let { ValueExtractors.extractDp(it.data)?.value } ?: 0f)

    data class Pull(val left: Float = 0f, val right: Float = 0f) {
        val sum get() = left + right

        /** [modifier] moves a box by both. In a line the one at its end moves only what follows, so this much goes back, from the start side. */
        fun back(rtl: Boolean): Float = if (rtl) left else right
    }

    /** Did [modifier] count the margins in the width it gave? That width alone does not tell: 295 is a box of 295, or one of 305 that
     *  has room for 300 and 10 of margin. The answer travels as a point far away or near, because every box around it moves such a line by
     *  its edges, and a `transform` turns it: of a far point one of the two coordinates stays far, however the box is turned. */
    fun counted(placeable: Placeable): Boolean = counted(placeable[ACROSS], placeable[DOWN])

    fun counted(across: Int, down: Int): Boolean = far(across) || far(down)

    private fun far(line: Int): Boolean = line != AlignmentLine.Unspecified && abs(line) > FAR / 1024

    /** A box [width] wide asked with [constraints]. A fixed width tells nothing: a box that shrinks to its content is measured with
     *  the width it asked for, and that one is without the margins (css-ui box-sizing-007, pictures 7 and 17). */
    fun countsItself(width: Int, constraints: Constraints): Boolean =
        constraints.hasBoundedWidth && !constraints.hasFixedWidth && width > constraints.maxWidth

    private val DOWN = HorizontalAlignmentLine(::maxOf)
    private val ACROSS = VerticalAlignmentLine(::maxOf)
    const val FAR = 1 shl 24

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
        // Near is written too: it replaces the answer of a box inside this one.
        val answer = if (countsItself(placeable.width, constraints)) FAR else 0
        layout(if (filled) maxOf(0, placeable.width - more) else placeable.width, placeable.height, mapOf(DOWN to answer, ACROSS to answer)) {
            placeable.place(if (filled) start else start - minOf(0, right.roundToPx()), 0)
        }
    }
}
