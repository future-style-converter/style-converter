package com.styleconverter.runtime.effects.backdrop

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Wave 59 (L4) — the backdrop of a box that is turned, scaled or skewed.
 *
 * The page is read under the upright bounds of the turned box and filtered as
 * it stands; the picture is then drawn through the inverse of the box's
 * mapping, so the transform around this draw node puts every pixel back where
 * it was on the page. The caller has already clipped to the border box.
 * See [BackdropMapping]; twin of `BackdropApplier.warped` in the SwiftUI runtime.
 */
internal object BackdropWarp {

    /** The page rectangle under the turned box, cut at the page; null when nothing of it shows. */
    fun sample(mapping: BackdropMapping, box: BackdropBorderBox, srcWidth: Int, srcHeight: Int, framePx: Int): BackdropSample? {
        val b = mapping.bounds(
            box.localLeft.toDouble(), box.localTop.toDouble(),
            (box.localLeft + box.width).toDouble(), (box.localTop + box.height).toDouble(),
        ) ?: return null
        // Outward to whole pixels: the clip of the turned box cuts the rest.
        val left = floor(b[0] + SNAP).toInt()
        val top = floor(b[1] + SNAP).toInt()
        return BackdropSampleGeometry.sample(
            elemLeft = left, elemTop = top,
            elemWidth = ceil(b[2] - SNAP).toInt() - left, elemHeight = ceil(b[3] - SNAP).toInt() - top,
            srcWidth = srcWidth, srcHeight = srcHeight, framePx = framePx,
        )
    }

    fun draw(
        scope: DrawScope,
        backdrop: ImageBitmap,
        sample: BackdropSample,
        chain: BackdropChain,
        alpha: Float,
        mapping: BackdropMapping,
        box: BackdropBorderBox,
        colorFilter: ColorFilter?,
    ) = with(scope) {
        // Edge-on: the box has no area on the page, so there is nothing to draw.
        val back = mapping.inverse() ?: return@with
        // A blur length belongs to the box, so it grows with the box on the page.
        val scale = mapping.lengthScale(
            box.localLeft.toDouble(), box.localTop.toDouble(),
            (box.localLeft + box.width).toDouble(), (box.localTop + box.height).toDouble(),
        ).toFloat()
        val blurred = BackdropImageOps.render(backdrop, sample, chain) { it.toPx() * scale }
        val canvas = drawContext.canvas
        canvas.save()
        // The nine slots android.graphics.Matrix.setFrom reads, as in TransformMatrixPathApplier.
        val cm = Matrix()
        val v = back.m
        cm.values[Matrix.ScaleX] = v[0].toFloat(); cm.values[Matrix.SkewX] = v[1].toFloat(); cm.values[Matrix.TranslateX] = v[2].toFloat()
        cm.values[Matrix.SkewY] = v[3].toFloat(); cm.values[Matrix.ScaleY] = v[4].toFloat(); cm.values[Matrix.TranslateY] = v[5].toFloat()
        cm.values[Matrix.Perspective0] = v[6].toFloat(); cm.values[Matrix.Perspective1] = v[7].toFloat(); cm.values[Matrix.Perspective2] = v[8].toFloat()
        canvas.concat(cm)
        val at = IntOffset(sample.srcLeft, sample.srcTop)
        val size = IntSize(sample.width, sample.height)
        // A chain without a blur is a colour matrix, which a plain picture draw applies exactly.
        if (blurred != null) drawImage(blurred, dstOffset = at, dstSize = size, alpha = alpha)
        else drawImage(backdrop, srcOffset = at, srcSize = size, dstOffset = at, dstSize = size, alpha = alpha, colorFilter = colorFilter)
        canvas.restore()
    }

    /** A bound that is a pixel edge up to float rounding stays that edge. */
    private const val SNAP = 0.01
}
