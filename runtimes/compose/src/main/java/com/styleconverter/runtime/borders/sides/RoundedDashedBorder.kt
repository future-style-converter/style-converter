package com.styleconverter.runtime.borders.sides

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.CornerShapeOutline
import com.styleconverter.runtime.core.types.ValueExtractors.LineStyle
import com.styleconverter.runtime.core.variables.SideShare

/**
 * A uniform `dashed` border on a rounded box: ONE closed line along the rounded
 * middle of the band, as Chrome strokes it (css-backgrounds-3 §5: the border
 * follows the curve). The four straight sides used before were cut by the radius
 * clip, leaving bare corners. iOS does the same in `usesRoundedDashPerimeter`.
 */
internal object RoundedDashedBorder {

    /** True for a uniform declared-dashed border on a box with any radius. */
    fun applies(config: AllBordersConfig, radius: BorderRadiusConfig?): Boolean =
        radius?.hasRadius == true && config.isUniform &&
            config.top.hasBorder && config.top.style == LineStyle.DASHED

    fun DrawScope.strokeRing(width: Float, color: Color, radius: BorderRadiusConfig, zoom: Float) {
        // A corner shape bends the middle line as it bends the box (BorderRadiusShape on iOS).
        val path = if (radius.isShaped)
            CornerShapeOutline.path(radius, Rect(Offset.Zero, size), width / 2, this, layoutDirection == LayoutDirection.Ltr)
            else Path().apply { addRoundRect(middleLine(width, radius)) }
        val measure = PathMeasure().apply { setPath(path, false) }
        // `zoom / density`: the 3px rhythm threshold is one of CSS px.
        val dash = BlinkDashRhythm.closed(measure.length, width, zoom / density)
        drawPath(path, color, style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(dash)))
    }

    /** The rounded rectangle half a width inside the border box, radii shrunk with it. */
    private fun DrawScope.middleLine(width: Float, radius: BorderRadiusConfig): RoundRect {
        fun corner(pair: Pair<Dp, Dp>, fraction: Pair<SideShare?, SideShare?>) = CornerRadius(
            fraction.first?.size(size.width, density) ?: pair.first.toPx(),
            fraction.second?.size(size.height, density) ?: pair.second.toPx(),
        )
        val ts = corner(radius.topStart, radius.topStartFraction)
        val te = corner(radius.topEnd, radius.topEndFraction)
        val be = corner(radius.bottomEnd, radius.bottomEndFraction)
        val bs = corner(radius.bottomStart, radius.bottomStartFraction)
        val ltr = radius.startIsLeft(layoutDirection == LayoutDirection.Ltr)
        val outer = listOf(if (ltr) ts else te, if (ltr) te else ts, if (ltr) be else bs, if (ltr) bs else be)
        // css-backgrounds-3 §5.5: corners that overlap shrink together.
        fun ratio(side: Float, sum: Float) = if (sum > side && sum > 0f) side / sum else 1f
        val f = minOf(
            ratio(size.width, outer[0].x + outer[1].x), ratio(size.width, outer[3].x + outer[2].x),
            ratio(size.height, outer[0].y + outer[3].y), ratio(size.height, outer[1].y + outer[2].y),
        )
        val inner = outer.map {
            CornerRadius((it.x * f - width / 2).coerceAtLeast(0f), (it.y * f - width / 2).coerceAtLeast(0f))
        }
        return RoundRect(
            rect = Rect(width / 2, width / 2, size.width - width / 2, size.height - width / 2),
            topLeft = inner[0], topRight = inner[1], bottomRight = inner[2], bottomLeft = inner[3],
        )
    }
}
