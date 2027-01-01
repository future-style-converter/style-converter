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
 * The element is drawn ONCE, into a layer that is then used twice. Drawing it once for the shadow and once for itself
 * doubled the work with every drop-shadow on the way down (four of them, the usual outline trick, drew it 16 times), and
 * a filter inside, which has one layer of its own, moved that layer between the two passes: its shadow slid.
 *
 * The recording follows [BlurLayerNode]: as large as the visible part, so that ink outside of the box casts its shadow
 * too. RenderEffect needs API 31; before it, [ofBox] draws the box's shadow as it always did.
 */
internal object DropShadowLayerNode {

    /** [reach]: the out-of-flow boxes in it, which may stand outside of what the canvas shows. */
    fun apply(modifier: Modifier, shadow: FilterFunction.DropShadow, reach: PlacedReach? = null, ofBox: DrawScope.() -> Unit): Modifier =
        modifier.drawWithCache {
            val ink = obtainGraphicsLayer()
            val shade = obtainGraphicsLayer()
            onDrawWithContent {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    ofBox()
                    drawContent()
                    return@onDrawWithContent
                }
                val dx = shadow.offsetX.toPx()
                val dy = shadow.offsetY.toPx()
                // §6.1: the third length is the standard deviation itself, not box-shadow's radius.
                val sigma = shadow.blurRadius.toPx()
                val clipRect = ClipRect()
                val cut = if (drawContext.canvas.nativeCanvas.getClipBounds(clipRect)) {
                    Rect(clipRect.left.toFloat(), clipRect.top.toFloat(), clipRect.right.toFloat(), clipRect.bottom.toFloat())
                } else null
                // Inside a layer (a sticky or a transformed box) the canvas is as large as the box, and what leaves it has no shadow.
                val clip = if (reach == null) cut else android.content.res.Resources.getSystem().displayMetrics.let {
                    BlurLayerGeometry.withPlaced(size.width, size.height, it.widthPixels.toFloat(), it.heightPixels.toFloat(), cut, reach.rects(density))
                }
                // Ink that is itself out of sight can still throw a shadow into view: reach as far as the offset too.
                val bounds = BlurLayerGeometry.layerBounds(size.width, size.height, clip, sigma + max(abs(dx), abs(dy)) / 3f)
                if (!bounds.coversClip) {
                    // As in BlurLayerNode: disclosed, never silent.
                    android.util.Log.w("FilterApplier",
                        "filter: drop-shadow() layer fell back to the node box (clip=$clip) — the shadow of overflow ink is cropped")
                }
                val layerSize = IntSize(bounds.width, bounds.height)
                ink.clip = false
                ink.record(size = layerSize) {
                    translate(-bounds.left, -bounds.top) { this@onDrawWithContent.drawContent() }
                }
                val radius = FilterApplier.blurSigmaToSkiaRadius(sigma)
                // Below half a pixel Skia has no blur (blurSigmaToSkiaRadius).
                shade.renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
                // The colour everywhere the element has ink, as strong as the ink is.
                shade.colorFilter = ColorFilter.tint(shadow.color)
                shade.clip = false
                shade.record(size = layerSize) { drawLayer(ink) }
                translate(bounds.left + dx, bounds.top + dy) { drawLayer(shade) }
                translate(bounds.left, bounds.top) { drawLayer(ink) }
            }
        }
}
