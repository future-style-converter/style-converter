package com.styleconverter.runtime.images

// ── Wave 60 (U8, replaced-content-ignores-radius) ────────────────────────
//
// css-backgrounds-3 §5.3: the content of a replaced element is always trimmed to the
// curve of its content edge, whatever `overflow` says. The runtime drew the picture as
// a plain rectangle over its round background. The content edge lies border and padding
// inside the border edge, and its radii are smaller by the same amount.
//
// Twin: ComponentStyle.isReplaced on SwiftUI.

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.core.variables.SideShare

/** The bands around the content, in CSS px: left, top, right, bottom. */
internal data class ReplacedCorners(val radius: BorderRadiusConfig, val bands: List<Float>) : Shape {

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val (l, t, r, b) = bands.map { it * density.density }
        val box = Size(size.width + l + r, size.height + t + b)
        fun px(dp: Pair<Dp, Dp>, share: Pair<SideShare?, SideShare?>) = with(density) {
            CornerRadius(share.first?.size(box.width, this.density) ?: dp.first.toPx(), share.second?.size(box.height, this.density) ?: dp.second.toPx())
        }
        val start = listOf(px(radius.topStart, radius.topStartFraction), px(radius.topEnd, radius.topEndFraction),
            px(radius.bottomEnd, radius.bottomEndFraction), px(radius.bottomStart, radius.bottomStartFraction))
        val corners = if (radius.startIsLeft(layoutDirection == LayoutDirection.Ltr)) start
            else listOf(start[1], start[0], start[3], start[2])
        // §5.5: radii that meet are made smaller together, on the border box.
        val f = listOf(box.width / (corners[0].x + corners[1].x), box.width / (corners[3].x + corners[2].x),
            box.height / (corners[0].y + corners[3].y), box.height / (corners[1].y + corners[2].y))
            .filter { it.isFinite() }.minOrNull()?.coerceAtMost(1f) ?: 1f
        fun inner(c: CornerRadius, x: Float, y: Float) =
            CornerRadius((c.x * f - x).coerceAtLeast(0f), (c.y * f - y).coerceAtLeast(0f))
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, inner(corners[0], l, t), inner(corners[1], r, t),
            inner(corners[2], r, b), inner(corners[3], l, b)))
    }
}
