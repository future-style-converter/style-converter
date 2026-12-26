package com.styleconverter.runtime.borders.outline

// Wave 58 (lane L25, U8) — the outline of a box with a border radius.
//
// css-ui-4 §3: the outline "should follow the border edge's curvature", as
// Chrome does: the ring is the area between two rounded rectangles, the border
// box grown by the offset and that one grown by the outline width.
// OutlineApplier drew a square ring, so the white square of the ring's hole
// showed inside the round box (WPT css-masking/clip-path-marginBox-1c, -1d).
// The corner curves grow by the css-backgrounds-3 §6.1.1 spread rule, which
// ClipReferenceBox already has for the margin box.

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.effects.clip.ClipReferenceBox

internal object OutlineRoundedRing {

    /** The styles one colour can paint; the shaded ones keep the square painter
     *  (four sides in two shades: no rounded painter exists yet). */
    fun paints(style: OutlineStyle): Boolean = when (style) {
        OutlineStyle.SOLID, OutlineStyle.DOUBLE, OutlineStyle.DASHED, OutlineStyle.DOTTED -> true
        else -> false
    }

    /** [box] grown by [by] px on every side, its [radii] (TL/TR/BR/BL) with it. */
    fun grown(box: Rect, radii: Array<CornerRadius>, by: Float): RoundRect {
        fun r(c: CornerRadius) = CornerRadius(
            ClipReferenceBox.marginOutsetRadius(c.x, by), ClipReferenceBox.marginOutsetRadius(c.y, by))
        // A square corner stays square: the rule gives 0 for a radius of 0.
        return RoundRect(box.inflate(by), r(radii[0]), r(radii[1]), r(radii[2]), r(radii[3]))
    }

    /** Paint the ring of [config] around the node, whose corners are [radius]. */
    fun DrawScope.drawRoundedRing(config: OutlineConfig, radius: BorderRadiusConfig) {
        val box = Rect(0f, 0f, size.width, size.height)
        val radii = ClipReferenceBox.borderRadii(radius, box, this)
        val offset = config.offset.toPx()
        val width = config.width.toPx()
        when (config.style) {
            // The dash ratios of OutlineApplier's square ring, along the band's middle.
            OutlineStyle.DASHED, OutlineStyle.DOTTED -> {
                val dash = if (config.style == OutlineStyle.DASHED) floatArrayOf(width * 3, width * 2)
                    else floatArrayOf(width, width)
                drawPath(Path().apply { addRoundRect(grown(box, radii, offset + width / 2f)) }, config.color,
                    style = Stroke(width, pathEffect = PathEffect.dashPathEffect(dash, 0f)))
            }
            // `double` is one full band here, as in the square ring.
            else -> drawPath(Path().apply {
                fillType = PathFillType.EvenOdd
                addRoundRect(grown(box, radii, offset + width))
                addRoundRect(grown(box, radii, offset))
            }, config.color)
        }
    }
}
