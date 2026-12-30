package com.styleconverter.runtime.borders.radius

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.variables.SideShare
import kotlin.math.max
import kotlin.math.min

/** One distance per physical side of a box, in px. */
internal data class EdgeBands(
    val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f, val left: Float = 0f,
) {
    val isZero: Boolean get() = top == 0f && right == 0f && bottom == 0f && left == 0f
}

/** The four corner radii of one box, in px. */
internal data class BoxCorners(
    val topLeft: CornerRadius = CornerRadius.Zero,
    val topRight: CornerRadius = CornerRadius.Zero,
    val bottomRight: CornerRadius = CornerRadius.Zero,
    val bottomLeft: CornerRadius = CornerRadius.Zero,
) {
    /** A corner with a zero radius on either axis is square (css-backgrounds-3 §4.1). */
    val isSquare: Boolean
        get() = listOf(topLeft, topRight, bottomRight, bottomLeft).all { it.x <= 0f || it.y <= 0f }
}

/**
 * A box with rounded corners and the boxes inside it.
 *
 * css-backgrounds-3 §4.2: the padding edge (and the content edge) curves by the outer radius
 * MINUS the band between the two edges, on each axis, and is a sharp corner once that is zero.
 * Border rings, `background-clip` and `contain: paint` all need that edge; twin of iOS
 * `StyleEngine/borders/radius/RoundedBox.swift`.
 */
internal data class RoundedBox(val rect: Rect, val corners: BoxCorners) {

    /** The box [bands] further in; a negative band moves the edge out (`overflow-clip-margin`). */
    fun inset(bands: EdgeBands): RoundedBox {
        val r = Rect(
            rect.left + bands.left, rect.top + bands.top,
            max(rect.left + bands.left, rect.right - bands.right),
            max(rect.top + bands.top, rect.bottom - bands.bottom),
        )
        fun corner(c: CornerRadius, x: Float, y: Float): CornerRadius {
            val coverage = coverage(c, rect)
            val rx = moved(c.x, x, coverage)
            val ry = moved(c.y, y, coverage)
            return if (rx <= 0f || ry <= 0f) CornerRadius.Zero else CornerRadius(rx, ry)
        }
        return RoundedBox(r, BoxCorners(
            corner(corners.topLeft, bands.left, bands.top),
            corner(corners.topRight, bands.right, bands.top),
            corner(corners.bottomRight, bands.right, bands.bottom),
            corner(corners.bottomLeft, bands.left, bands.bottom),
        ))
    }

    /** False when two arcs of one side are together longer than that side. */
    val arcsFit: Boolean
        get() = corners.topLeft.x + corners.topRight.x <= rect.width + SLACK &&
            corners.bottomLeft.x + corners.bottomRight.x <= rect.width + SLACK &&
            corners.topLeft.y + corners.bottomLeft.y <= rect.height + SLACK &&
            corners.topRight.y + corners.bottomRight.y <= rect.height + SLACK

    fun roundRect(): RoundRect =
        RoundRect(rect, corners.topLeft, corners.topRight, corners.bottomRight, corners.bottomLeft)

    /**
     * Shapes whose common area is this box. One, unless the arcs do not fit: the inner edge of
     * a large radius keeps its arcs (§4.2) and the rectangle merely cuts them off, but a round
     * rect with radii that large is scaled down by the painter. So each arc then gets a box of
     * its own that is wide enough for it.
     */
    fun parts(): List<RoundRect> {
        if (corners.isSquare || arcsFit) return listOf(roundRect())
        fun wide(c: CornerRadius) = max(rect.width, c.x)
        fun tall(c: CornerRadius) = max(rect.height, c.y)
        val (tl, tr, br, bl) = corners
        return listOf(
            RoundRect(rect),
            RoundRect(Rect(rect.left, rect.top, rect.left + wide(tl), rect.top + tall(tl)), topLeft = tl),
            RoundRect(Rect(rect.right - wide(tr), rect.top, rect.right, rect.top + tall(tr)), topRight = tr),
            RoundRect(Rect(rect.right - wide(br), rect.bottom - tall(br), rect.right, rect.bottom), bottomRight = br),
            RoundRect(Rect(rect.left, rect.bottom - tall(bl), rect.left + wide(bl), rect.bottom), bottomLeft = bl),
        )
    }

    companion object {
        private const val SLACK = 0.01f

        /** A radius after its edge moved [band] in, or out when negative. */
        private fun moved(radius: Float, band: Float, coverage: Float): Float =
            if (band < 0f) grown(radius, -band, coverage) else max(0f, radius - band)

        /** How much of its box a corner takes up: 1 when the arcs of a side meet. */
        fun coverage(corner: CornerRadius, box: Rect): Float =
            if (box.width <= 0f || box.height <= 0f) 0f
            else 2f * min(corner.x / box.width, corner.y / box.height)

        /**
         * The radius of an edge [by] px outside a corner of [radius]: the shadow spread rule of
         * css-backgrounds-3 §6.1.1, also used for `overflow-clip-margin`. A sharp corner stays
         * sharp and a small radius grows slowly, so that the shape does not jump from square to
         * round; a corner that fills its box keeps the shape of the box.
         */
        fun grown(radius: Float, by: Float, coverage: Float): Float {
            if (radius <= 0f) return 0f
            if (radius >= by || coverage >= 1f) return radius + by
            val missing = 1f - radius / by
            return radius + by * (1f - missing * missing * missing * (1f - coverage * coverage * coverage))
        }

        /** One corner of a shadow with spread [by] cast by [box]; a negative spread shrinks it. */
        fun spread(corner: CornerRadius, by: Float, box: Rect): CornerRadius {
            val coverage = coverage(corner, box)
            return CornerRadius(moved(corner.x, -by, coverage), moved(corner.y, -by, coverage))
        }

        /**
         * The border box of a [size] element. Percentages refer to its own width and height
         * (§4.1) and radii that overlap shrink together by one factor (§4.5).
         */
        fun borderBox(
            size: Size, radius: BorderRadiusConfig, density: Density, direction: LayoutDirection,
        ): RoundedBox {
            fun resolve(dp: Pair<Dp, Dp>, fraction: Pair<SideShare?, SideShare?>) = with(density) {
                CornerRadius(
                    fraction.first?.size(size.width, this.density) ?: dp.first.toPx(),
                    fraction.second?.size(size.height, this.density) ?: dp.second.toPx(),
                )
            }
            val ts = resolve(radius.topStart, radius.topStartFraction)
            val te = resolve(radius.topEnd, radius.topEndFraction)
            val be = resolve(radius.bottomEnd, radius.bottomEndFraction)
            val bs = resolve(radius.bottomStart, radius.bottomStartFraction)
            val ltr = radius.startIsLeft(direction == LayoutDirection.Ltr)
            val c = if (ltr) BoxCorners(ts, te, be, bs) else BoxCorners(te, ts, bs, be)
            val f = min(1f, minOf(
                ratio(size.width, c.topLeft.x + c.topRight.x),
                ratio(size.width, c.bottomLeft.x + c.bottomRight.x),
                ratio(size.height, c.topLeft.y + c.bottomLeft.y),
                ratio(size.height, c.topRight.y + c.bottomRight.y),
            ))
            fun scaled(r: CornerRadius) = CornerRadius(r.x * f, r.y * f)
            return RoundedBox(
                Rect(0f, 0f, size.width, size.height),
                if (f == 1f) c else BoxCorners(
                    scaled(c.topLeft), scaled(c.topRight), scaled(c.bottomRight), scaled(c.bottomLeft)),
            )
        }

        private fun ratio(side: Float, sum: Float): Float = if (sum > 0f) side / sum else Float.MAX_VALUE
    }
}

/** The common area of [parts] (see [RoundedBox.parts]) as one path. */
internal fun commonPath(parts: List<RoundRect>): Path =
    commonShape(parts.map { part -> Path().apply { addRoundRect(part) } }) { common, next ->
        Path().takeIf { it.op(common, next, PathOperation.Intersect) }
    }

/**
 * [shapes] cut with each other in turn. A null from [intersect] is a cut the platform could not
 * compute (`Path.op` then answers false and leaves an empty path, which would fill the whole
 * box with the border): that one cut is left out, so what remains is at worst the first shape,
 * the plain inner box.
 */
internal fun <T : Any> commonShape(shapes: List<T>, intersect: (T, T) -> T?): T =
    shapes.reduce { common, next -> intersect(common, next) ?: common }

/** Runs [block] with everything outside [box] cut away. */
internal fun DrawScope.clipToBox(box: RoundedBox, block: DrawScope.() -> Unit) {
    if (box.corners.isSquare) {
        clipRect(box.rect.left, box.rect.top, box.rect.right, box.rect.bottom) { block() }
        return
    }
    clipToAll(box.parts(), block)
}

private fun DrawScope.clipToAll(parts: List<RoundRect>, block: DrawScope.() -> Unit) {
    if (parts.isEmpty()) return block()
    clipPath(Path().apply { addRoundRect(parts.first()) }) { clipToAll(parts.drop(1), block) }
}
