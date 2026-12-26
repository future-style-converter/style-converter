package com.styleconverter.runtime.borders.outline

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.styleconverter.runtime.borders.sides.BlinkDashRhythm

/**
 * A `dashed` outline. Chrome paints it like a dashed border: four sides, each
 * fitted to its own length of the outer outline rectangle, so every side starts
 * and ends on a dash (css-ui-4 §3; measured on Chrome 155, see
 * [BlinkDashRhythm]). One loop round the box would let the pattern run through
 * the corners.
 *
 * Twin: `OutlineDashedSides.swift`.
 */
internal object OutlineDashedSides {

    /** Centre lines of the four sides of a ring [width] wide, [offset] outside a [w] by [h] box. */
    fun lines(w: Float, h: Float, width: Float, offset: Float): List<Pair<Offset, Offset>> {
        val outer = offset + width      // the ring's outer edge, outside the box
        val mid = offset + width / 2f   // the stroke centre
        return listOf(
            Offset(-outer, -mid) to Offset(w + outer, -mid),
            Offset(w + mid, -outer) to Offset(w + mid, h + outer),
            Offset(-outer, h + mid) to Offset(w + outer, h + mid),
            Offset(-mid, -outer) to Offset(-mid, h + outer),
        )
    }

    fun DrawScope.drawDashedOutline(config: OutlineConfig, zoom: Float = 1f) {
        val width = config.width.toPx()
        for ((a, b) in lines(size.width, size.height, width, config.offset.toPx())) {
            val len = kotlin.math.abs(b.x - a.x) + kotlin.math.abs(b.y - a.y)
            // A negative offset larger than the box leaves no side to draw.
            if (b.x - a.x < 0f || b.y - a.y < 0f || len <= 0f) continue
            // The 3px threshold is one of CSS px: device px over density, times zoom.
            val dash = BlinkDashRhythm.fitted(len, width, zoom / density)
            drawLine(
                color = config.color, start = a, end = b, strokeWidth = width,
                pathEffect = if (dash[1] <= 0f) null else PathEffect.dashPathEffect(dash),
            )
        }
    }
}
