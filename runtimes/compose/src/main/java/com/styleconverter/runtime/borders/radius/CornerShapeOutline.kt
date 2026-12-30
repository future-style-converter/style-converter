package com.styleconverter.runtime.borders.radius

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.variables.SideShare
import kotlin.math.min

/**
 * The outline of a border box whose corners have css-borders-4 shapes: one closed polygon, for the
 * box itself, for an edge inside it (a border's inner edge) or around it (a shadow's spread).
 * Twin: CornerShapeOutline.swift.
 */
internal object CornerShapeOutline {

    /**
     * Clockwise points from the left edge's top end, relative to the border box.
     * [radii] and [shapes] run top-left, top-right, bottom-right, bottom-left; [inset] is the same
     * on every side.
     */
    fun points(size: Size, radii: List<CornerRadius>, shapes: List<Float>, inset: Float): List<Offset> {
        val w = size.width
        val h = size.height
        // An edge moved past the middle of the box encloses nothing.
        if (w - 2 * inset <= 0f || h - 2 * inset <= 0f) return emptyList()
        val f = min(adjacentScale(w, h, radii), CornerShapeOverlap.oppositeScale(w, h, radii, shapes))
        val r = radii.map { CornerRadius(it.x * f, it.y * f) }
        // Per corner: the box corner, the way to the curve's start and end, and its radius that way.
        val corners = listOf(
            corner(Offset(0f, 0f), Offset(0f, 1f), Offset(1f, 0f), r[0].y, r[0].x, w, h, r[0], inset, shapes[0]),
            corner(Offset(w, 0f), Offset(-1f, 0f), Offset(0f, 1f), r[1].x, r[1].y, w, h, r[1], inset, shapes[1]),
            corner(Offset(w, h), Offset(0f, -1f), Offset(-1f, 0f), r[2].y, r[2].x, w, h, r[2], inset, shapes[2]),
            corner(Offset(0f, h), Offset(1f, 0f), Offset(0f, -1f), r[3].x, r[3].y, w, h, r[3], inset, shapes[3]),
        ).toMutableList()
        // The straight edge after each corner; two concave cuts that meet on it end in a point.
        val edges = listOf(Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f), Offset(0f, -1f))
        for (i in 0..3) {
            val n = (i + 1) % 4
            val (first, second) = CornerShapeOverlap.join(corners[i], corners[n], edges[i])
            corners[i] = first
            corners[n] = second
        }
        return corners.flatten()
    }

    private fun corner(
        at: Offset, toStart: Offset, toEnd: Offset, startRadius: Float, endRadius: Float,
        w: Float, h: Float, radius: CornerRadius, inset: Float, k: Float,
    ): List<Offset> {
        val insetX = usedInset(radius.x, inset, radius, w, h)
        val insetY = usedInset(radius.y, inset, radius, w, h)
        // The start edge lies across `toEnd`, so it moves along that axis.
        val startInset = if (toEnd.x != 0f) insetX else insetY
        val endInset = if (toStart.x != 0f) insetX else insetY
        val curve = CornerShapeCurve(startRadius.toDouble(), endRadius.toDouble(),
            startInset.toDouble(), endInset.toDouble(), k.toDouble()).points()
        // The curve is laid out from the TARGET edge's own corner.
        val shift = (toEnd + toStart) * inset - toEnd * startInset - toStart * endInset
        return curve.map { (x, y) -> at + shift + toStart * x.toFloat() + toEnd * y.toFloat() }
    }

    /** css-borders-4 "outset-adjusted border radius": a small corner grows by less than the spread. */
    private fun usedInset(radius: Float, inset: Float, both: CornerRadius, w: Float, h: Float): Float {
        val outset = -inset
        // A box without a width or height has no share to take: 0 / 0 would make the whole outline NaN.
        val coverage = if (w <= 0f || h <= 0f) 0f else 2 * min(both.x / w, both.y / h)
        if (outset <= 0f || radius > outset || coverage > 1f) return inset
        fun cube(v: Float) = v * v * v
        return -outset * (1 - cube(1 - radius / outset) * (1 - cube(coverage)))
    }

    /** css-backgrounds-3 §4.5: adjacent radii that do not fit shrink all corners by one factor. */
    private fun adjacentScale(w: Float, h: Float, r: List<CornerRadius>): Float {
        fun ratio(side: Float, sum: Float) = if (sum > side) side / sum else 1f
        return min(min(ratio(w, r[0].x + r[1].x), ratio(w, r[3].x + r[2].x)),
            min(ratio(h, r[0].y + r[3].y), ratio(h, r[1].y + r[2].y)))
    }

    /** [points] for [config]'s used radii and shapes, placed around [box], added to [into]. */
    fun addTo(into: Path, config: BorderRadiusConfig, box: Rect, inset: Float, density: Density, ltr: Boolean) {
        fun radius(dp: Pair<Dp, Dp>, share: Pair<SideShare?, SideShare?>) =
            with(density) {
                CornerRadius(share.first?.size(box.width, this.density) ?: dp.first.toPx(), share.second?.size(box.height, this.density) ?: dp.second.toPx())
            }
        val c = config
        val r = listOf(radius(c.topStart, c.topStartFraction), radius(c.topEnd, c.topEndFraction),
            radius(c.bottomEnd, c.bottomEndFraction), radius(c.bottomStart, c.bottomStartFraction))
        val k = with(c.shapes) { listOf(topStart, topEnd, bottomEnd, bottomStart) }
        val startIsLeft = config.startIsLeft(ltr)
        fun <T> physical(v: List<T>) = if (startIsLeft) v else listOf(v[1], v[0], v[3], v[2])
        val line = points(box.size, physical(r), physical(k), inset)
        if (line.isEmpty()) return
        line.forEachIndexed { i, p ->
            if (i == 0) into.moveTo(box.left + p.x, box.top + p.y) else into.lineTo(box.left + p.x, box.top + p.y)
        }
        into.close()
    }

    /** A filled outline. */
    fun path(config: BorderRadiusConfig, box: Rect, inset: Float, density: Density, ltr: Boolean): Path =
        Path().also { addTo(it, config, box, inset, density, ltr) }
}

/** The border box of a shaped element, for `clip` and `background`; [BorderRadiusApplier.shapeFor] picks it. */
internal data class CornerShapedBox(val config: BorderRadiusConfig) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(CornerShapeOutline.path(config, Rect(Offset.Zero, size), 0f, density, layoutDirection == LayoutDirection.Ltr))

    /** The uniform border band: everything between the box and the edge [widthPx] inside it. */
    fun band(size: Size, widthPx: Float, layoutDirection: LayoutDirection, density: Density): Path {
        val box = Rect(Offset.Zero, size)
        val ltr = layoutDirection == LayoutDirection.Ltr
        return Path().also {
            it.fillType = PathFillType.EvenOdd
            CornerShapeOutline.addTo(it, config, box, 0f, density, ltr)
            CornerShapeOutline.addTo(it, config, box, widthPx, density, ltr)
        }
    }
}
