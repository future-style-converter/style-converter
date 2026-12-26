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
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.CornerShapeOutline
import com.styleconverter.runtime.borders.sides.BlinkDashRhythm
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

    /** `[on, off]` for a closed ring [length] px long: Chrome's dashes, fitted (BlinkDashRhythm);
     *  dots keep the 1:1 of OutlineApplier's square ring. [cssScale]: used CSS px per device px. */
    fun rhythm(style: OutlineStyle, length: Float, width: Float, cssScale: Float): FloatArray =
        if (style == OutlineStyle.DASHED) BlinkDashRhythm.closed(length, width, cssScale)
        else floatArrayOf(width, width)

    /** The corners in the order TL/TR/BR/BL: flow-relative names turn with a right-to-left box, as on its fill. */
    fun physical(radii: Array<CornerRadius>, startIsLeft: Boolean): Array<CornerRadius> =
        if (startIsLeft) radii else arrayOf(radii[1], radii[0], radii[3], radii[2])

    /** Paint the ring of [config] around the node, whose corners are [radius]; [zoom] is the CSS zoom around it. */
    fun DrawScope.drawRoundedRing(config: OutlineConfig, radius: BorderRadiusConfig, zoom: Float = 1f) {
        val box = Rect(0f, 0f, size.width, size.height)
        val radii = physical(ClipReferenceBox.borderRadii(radius, box, this), radius.startIsLeft(layoutDirection == LayoutDirection.Ltr))
        val offset = config.offset.toPx()
        val width = config.width.toPx()
        when (config.style) {
            // Along the band's middle.
            OutlineStyle.DASHED, OutlineStyle.DOTTED -> {
                val line = Path().apply { addRoundRect(grown(box, radii, offset + width / 2f)) }
                val length = PathMeasure().apply { setPath(line, false) }.length
                // `zoom / density`: the 3px rhythm threshold is one of CSS px.
                val dash = rhythm(config.style, length, width, zoom / density)
                drawPath(line, config.color, style = Stroke(width, pathEffect = PathEffect.dashPathEffect(dash, 0f)))
            }
            // `double` is one full band here, as in the square ring.
            else -> drawPath(Path().apply {
                fillType = PathFillType.EvenOdd
                if (radius.isShaped) {
                    // css-borders-4 corner shapes: the ring follows them, as CornerShapeBand does on iOS.
                    val ltr = layoutDirection == LayoutDirection.Ltr
                    CornerShapeOutline.addTo(this, radius, box, -(offset + width), this@drawRoundedRing, ltr)
                    CornerShapeOutline.addTo(this, radius, box, -offset, this@drawRoundedRing, ltr)
                } else {
                    addRoundRect(grown(box, radii, offset + width))
                    addRoundRect(grown(box, radii, offset))
                }
            }, config.color)
        }
    }
}
