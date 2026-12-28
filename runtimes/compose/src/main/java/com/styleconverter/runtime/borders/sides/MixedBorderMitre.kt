package com.styleconverter.runtime.borders.sides

// Wave 60, round 8 — a dotted side beside a side of another style (css-backgrounds-3 §4.4: the corner is shared by
// both sides). Each side keeps its half of that corner square, cut on the diagonal: the first dot shows in the corner
// and the solid neighbour ends in a slope. A corner without a dotted side, or of two dotted ones, is not cut: the
// sides overlap there, and a cut would leave a hairline. Twin: MixedBorderMitre.swift on SwiftUI.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.sides.BorderSideApplier.Side
import com.styleconverter.runtime.core.types.ValueExtractors.LineStyle

internal object MixedBorderMitre {

    /** The corners cut on the diagonal, clockwise from the one of the top and the start side. */
    fun cuts(s: AllBordersConfig): List<Boolean> = listOf(s.start to s.top, s.top to s.end, s.end to s.bottom, s.bottom to s.start)
        .map { (a, b) -> a.hasBorder && b.hasBorder && a.style != b.style && (a.style == LineStyle.DOTTED || b.style == LineStyle.DOTTED) }

    /** The part of the border of a box of [size] that belongs to [side]: its strip, less the halves cut off at [cuts]. */
    fun part(side: Side, w: EdgeBands, size: Size, cuts: List<Boolean>): List<Offset> {
        val (r, b) = size.width to size.height
        val inner = listOf(Offset(w.left, w.top), Offset(r - w.right, w.top), Offset(r - w.right, b - w.bottom), Offset(w.left, b - w.bottom))
        fun corner(i: Int, whole: Offset) = if (cuts[i]) inner[i] else whole
        return when (side) {
            Side.TOP -> listOf(Offset(0f, 0f), Offset(r, 0f), corner(1, Offset(r, w.top)), corner(0, Offset(0f, w.top)))
            Side.END -> listOf(Offset(r, 0f), Offset(r, b), corner(2, Offset(r - w.right, b)), corner(1, Offset(r - w.right, 0f)))
            Side.BOTTOM -> listOf(Offset(r, b), Offset(0f, b), corner(3, Offset(0f, b - w.bottom)), corner(2, Offset(r, b - w.bottom)))
            Side.START -> listOf(Offset(0f, b), Offset(0f, 0f), corner(0, Offset(w.left, 0f)), corner(3, Offset(w.left, b)))
        }
    }

    /** Runs [paint] inside the part of the border that belongs to [side]. */
    fun DrawScope.within(side: Side, widths: EdgeBands, cuts: List<Boolean>, paint: DrawScope.() -> Unit) {
        val points = part(side, widths, Size(size.width, size.height), cuts)
        clipPath(Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }) { paint() }
    }
}
