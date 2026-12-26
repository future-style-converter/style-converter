package com.styleconverter.runtime.borders.sides

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.borders.radius.BoxCorners
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.borders.sides.BorderSideApplier.Side
import com.styleconverter.runtime.core.types.ValueExtractors.LineStyle
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * One ring (or one side of a ring) of a border: the area between the edge [outer] in from the
 * border edge and the edge [inner] in. [side] null paints the whole ring at once.
 * [overStart] / [overEnd]: this piece also covers the corner it shares with the next side
 * clockwise-first (left or top) / the other one, because that side is painted later, over it.
 */
internal data class RingPiece(
    val color: Color,
    val outer: EdgeBands,
    val inner: EdgeBands,
    val side: Side?,
    val overStart: Boolean = false,
    val overEnd: Boolean = false,
)

/**
 * What a border paints, as rings with mitred corners (css-backgrounds-3 §4.2 and §4.3).
 *
 * The four straight strokes this replaces ran each side through both corners: a green border
 * with 3D shades had no diagonal, a double border drew a cross in each corner, and a rounded
 * border kept square inner corners. Here a band follows the radii, and two sides that differ
 * meet on the line from the outer corner to the inner corner. Twin of iOS
 * `StyleEngine/borders/sides/BorderRingPlan.swift`.
 *
 * Dashed and dotted sides keep their strokes, and so does a square border the strokes already
 * paint exactly (opaque solid sides of one colour).
 */
internal object BorderRingPlan {

    fun handles(sides: AllBordersConfig, rounded: Boolean): Boolean {
        val visible = visible(sides)
        if (visible.isEmpty()) return false
        if (visible.any { it.style == LineStyle.DASHED || it.style == LineStyle.DOTTED }) return false
        if (rounded) return true
        val first = visible.first()
        val oneColour = visible.all { it.style == LineStyle.SOLID && it.color == first.color }
        // A whole translucent ring already has its own path; only a partial one overlaps itself.
        return !(oneColour && (visible.size == 1 || sides.isUniform || (first.color?.alpha ?: 1f) >= 1f))
    }

    private fun visible(s: AllBordersConfig) = listOf(s.top, s.end, s.bottom, s.start).filter { it.hasBorder }

    /** The pieces in paint order; [scale] is the number of device px in one CSS px. */
    fun pieces(sides: AllBordersConfig, rounded: Boolean, scale: Float): List<RingPiece> {
        val bySide = mapOf(Side.TOP to sides.top, Side.END to sides.end,
            Side.BOTTOM to sides.bottom, Side.START to sides.start)
        val visible = visible(sides)
        val first = visible.firstOrNull() ?: return emptyList()
        val same = visible.all { it.style == first.style && it.color == first.color }
        val flat = first.style == LineStyle.SOLID || first.style == LineStyle.DOUBLE
        fun edges(at: (Float) -> Float) = EdgeBands(
            px(sides.top, scale, at), px(sides.end, scale, at),
            px(sides.bottom, scale, at), px(sides.start, scale, at))
        // One colour all round: no corner to share, so one fill per band.
        if (same && flat) {
            val widest = visible.maxBy { it.width?.value ?: 0f }
            return bands(widest, Side.TOP, rounded).map { RingPiece(it.color, edges(it.from), edges(it.to), null) }
        }
        return listOf(Side.TOP, Side.END, Side.BOTTOM, Side.START).flatMap { side ->
            val own = bySide.getValue(side)
            if (!own.hasBorder) return@flatMap emptyList()
            val (startSide, endSide) = when (side) {
                Side.TOP, Side.BOTTOM -> Side.START to Side.END
                Side.END, Side.START -> Side.TOP to Side.BOTTOM
            }
            // Painting under a later side hides the seam between two smooth edges. Only where
            // that side covers it completely: same bands, opaque.
            fun covers(other: Side): Boolean {
                val o = bySide.getValue(other)
                return other.ordinal > side.ordinal && o.hasBorder && o.style == own.style &&
                    (o.color?.alpha ?: 1f) >= 1f
            }
            bands(own, side, rounded).map { band ->
                RingPiece(band.color, edges(band.from), edges(band.to), side, covers(startSide), covers(endSide))
            }
        }
    }

    /** A band of one side: its edges as a function of the CSS width of ANY side. */
    private class Band(val color: Color, val from: (Float) -> Float, val to: (Float) -> Float)

    private fun bands(side: BorderSideConfig, at: Side, rounded: Boolean): List<Band> {
        val color = side.color ?: Color.Black
        val width = side.width?.value ?: 0f
        val none: (Float) -> Float = { 0f }
        val all: (Float) -> Float = { it }
        return when (side.style) {
            // Two lines of a third each, in whole pixels (4px: 1+2+1, 5px: 2+1+2, 8px: 3+2+3).
            LineStyle.DOUBLE -> if (width < 3f) listOf(Band(color, none, all)) else listOf(
                Band(color, none) { third(it) }, Band(color, { it - third(it) }, all))
            LineStyle.GROOVE, LineStyle.RIDGE -> {
                if (width < 2f) return listOf(Band(color, none, all))
                val (outer, inner) = BorderSideApplier.grooveRidgeBandShades(color, at, side.style == LineStyle.GROOVE)
                // The odd pixel, as Chrome 155 places it: in the outer half of a square box's top
                // and left side, in the inner half everywhere else.
                val outerTakesIt = !rounded && (at == Side.TOP || at == Side.START)
                val half: (Float) -> Float = {
                    if (it < 2f) it else if (outerTakesIt) ceil(it / 2f) else floor(it / 2f)
                }
                listOf(Band(outer, none, half), Band(inner, half, all))
            }
            LineStyle.INSET, LineStyle.OUTSET -> listOf(Band(
                BorderSideApplier.shade(color, BorderSideApplier.isLightBand(at, side.style == LineStyle.INSET)),
                none, all))
            else -> listOf(Band(color, none, all))
        }
    }

    /** One line of a double side; a side too thin for two lines is one line. */
    private fun third(width: Float): Float = if (width < 3f) width else round(width / 3f)

    private fun px(side: BorderSideConfig, scale: Float, at: (Float) -> Float): Float =
        if (side.hasBorder) at(side.width?.value ?: 0f) * scale else 0f

    /** [box] made large enough for its own borders (a box squeezed to no height keeps them). */
    fun fitted(box: Size, widths: EdgeBands): Size =
        Size(max(box.width, widths.left + widths.right), max(box.height, widths.top + widths.bottom))

    /**
     * The outer and the inner edge of [piece] in the border box [outline], each as the shapes
     * whose common area it encloses ([RoundedBox.parts]): the inner edge of a large radius keeps
     * its true arc there, the same one a `background-clip` box has, so no gap opens between ring
     * and background. No inner edge when nothing is left inside.
     */
    fun edges(piece: RingPiece, outline: RoundedBox, outerIsClipped: Boolean): List<List<RoundRect>> {
        val outer = if (outerIsClipped && piece.outer.isZero) RoundedBox(outline.rect, BoxCorners())
            else outline.inset(piece.outer)
        val inner = outline.inset(piece.inner)
        val open = inner.rect.width > 0f && inner.rect.height > 0f
        return if (open) listOf(outer.parts(), inner.parts()) else listOf(outer.parts())
    }

    /** The area of a square-cornered [piece] on one side: the band, cut on the corner diagonals. */
    fun trapezoid(piece: RingPiece, box: Size): List<Offset> {
        val side = piece.side ?: return emptyList()
        val o = axis(side, piece.outer, box)
        val i = axis(side, piece.inner, box)
        // Covering the corner = keeping the outer length all the way in.
        return listOf(
            point(side, box, o.start, o.depth), point(side, box, o.length - o.end, o.depth),
            point(side, box, i.length - (if (piece.overEnd) o.end else i.end), i.depth),
            point(side, box, if (piece.overStart) o.start else i.start, i.depth))
    }

    /**
     * The part of [box] that belongs to [piece]'s side: cut on the lines through its outer and
     * inner corners, up to where they meet or, before that, to the middle ground with the
     * opposite side. [widths] are the four border widths.
     */
    fun mitre(piece: RingPiece, widths: EdgeBands, box: Size): List<Offset> {
        val side = piece.side ?: return emptyList()
        val a = axis(side, widths, box)
        val opposite = if (side == Side.TOP) widths.bottom else if (side == Side.BOTTOM) widths.top
            else if (side == Side.START) widths.right else widths.left
        val breadth = if (side == Side.TOP || side == Side.BOTTOM) box.height else box.width
        val meet = if (a.start + a.end > 0f) a.length * a.depth / (a.start + a.end) else Float.MAX_VALUE
        val cut = min(meet, breadth * a.depth / (a.depth + opposite))
        // One px past the line on a side that is painted over; from one px outside the box, so
        // that the box edge itself is never an edge of the cut.
        val s = if (piece.overStart) 1f else 0f
        val e = if (piece.overEnd) 1f else 0f
        fun from(d: Float) = d * a.start / a.depth - s
        fun to(d: Float) = a.length - d * a.end / a.depth + e
        return listOf(point(side, box, from(-1f), -1f), point(side, box, to(-1f), -1f),
            point(side, box, to(cut), cut), point(side, box, from(cut), cut))
    }

    /** A side seen along its own edge: the bands at its two ends, its own band, its length. */
    private class Axis(val start: Float, val end: Float, val depth: Float, val length: Float)

    private fun axis(side: Side, b: EdgeBands, box: Size): Axis = when (side) {
        Side.TOP -> Axis(b.left, b.right, b.top, box.width)
        Side.BOTTOM -> Axis(b.left, b.right, b.bottom, box.width)
        Side.START -> Axis(b.top, b.bottom, b.left, box.height)
        Side.END -> Axis(b.top, b.bottom, b.right, box.height)
    }

    private fun point(side: Side, box: Size, along: Float, depth: Float): Offset = when (side) {
        Side.TOP -> Offset(along, depth)
        Side.BOTTOM -> Offset(along, box.height - depth)
        Side.START -> Offset(depth, along)
        Side.END -> Offset(box.width - depth, along)
    }
}
