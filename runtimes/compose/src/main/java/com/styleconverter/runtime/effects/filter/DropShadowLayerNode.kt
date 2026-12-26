package com.styleconverter.runtime.effects.filter

import android.graphics.Rect as ClipRect
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.max

/**
 * `filter: drop-shadow()` cast by the element's INK (wave 58, lane L12).
 *
 * filter-effects-1 §6.1: the shadow is "a blurred, offset version of the input image's alpha mask". Before, Compose drew
 * the shadow of the element's box: a rectangle under a line of text, square corners under a round box. Now the element is
 * recorded, and the recording is drawn once more in the shadow's colour, blurred and moved, under the element itself.
 * iOS has had this from `.shadow()`.
 *
 * The recording follows [BlurLayerNode]: as large as the visible part, so that ink outside of the box casts its shadow
 * too. RenderEffect needs API 31; before it, [ofBox] draws the box's shadow as it always did.
 */
internal object DropShadowLayerNode {

    fun apply(modifier: Modifier, shadow: FilterFunction.DropShadow, ofBox: DrawScope.() -> Unit): Modifier =
        modifier.drawWithCache {
            val layer = obtainGraphicsLayer()
            onDrawWithContent {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    ofBox()
                    drawContent()
                    return@onDrawWithContent
                }
                val dx = shadow.offsetX.toPx()
                val dy = shadow.offsetY.toPx()
                // §6.1: the blur radius is twice the standard deviation.
                val sigma = shadow.blurRadius.toPx() / 2f
                val clipRect = ClipRect()
                val clip = if (drawContext.canvas.nativeCanvas.getClipBounds(clipRect)) {
                    Rect(clipRect.left.toFloat(), clipRect.top.toFloat(), clipRect.right.toFloat(), clipRect.bottom.toFloat())
                } else null
                // Ink that is itself out of sight can still throw a shadow into view: reach as far as the offset too.
                val bounds = BlurLayerGeometry.layerBounds(size.width, size.height, clip, sigma + max(abs(dx), abs(dy)) / 3f)
                val radius = FilterApplier.blurSigmaToSkiaRadius(sigma)
                // Below half a pixel Skia has no blur (blurSigmaToSkiaRadius).
                layer.renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
                // The colour everywhere the element has ink, as strong as the ink is.
                layer.colorFilter = ColorFilter.tint(shadow.color)
                layer.clip = false
                layer.record(size = IntSize(bounds.width, bounds.height)) {
                    translate(-bounds.left, -bounds.top) { this@onDrawWithContent.drawContent() }
                }
                translate(bounds.left + dx, bounds.top + dy) { drawLayer(layer) }
                drawContent()
            }
        }
}
