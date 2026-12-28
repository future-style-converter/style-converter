package com.styleconverter.runtime.borders.image

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.images.ImageCache
import com.styleconverter.runtime.core.images.rememberCachedImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * Applies CSS border-image using custom Canvas drawing.
 *
 * ## CSS Property
 * ```css
 * .decorative-border {
 *     border-image-source: url('border.png');
 *     border-image-slice: 30;
 *     border-image-width: 20px;
 *     border-image-outset: 5px;
 *     border-image-repeat: round;
 * }
 * ```
 *
 * ## Compose Limitation
 *
 * Compose's `Modifier.border()` only supports:
 * - Solid colors
 * - Basic shapes (rectangle, rounded rectangle, circle)
 * - No image-based borders
 *
 * ## Implementation Strategy
 *
 * CSS border-image uses a 9-slice scaling approach:
 * ```
 * ┌─────┬─────────┬─────┐
 * │  1  │    2    │  3  │  ← top slice
 * ├─────┼─────────┼─────┤
 * │  4  │    5    │  6  │  ← middle (fill if sliceFill=true)
 * ├─────┼─────────┼─────┤
 * │  7  │    8    │  9  │  ← bottom slice
 * └─────┴─────────┴─────┘
 *   ↑        ↑        ↑
 * left    middle   right
 * slice            slice
 * ```
 *
 * - Corners (1, 3, 7, 9): Drawn without scaling
 * - Edges (2, 4, 6, 8): Stretched, repeated, or rounded based on repeat value
 * - Center (5): Filled only if sliceFill is true
 *
 * ## Usage
 * ```kotlin
 * BorderImageApplier.BorderImageBox(
 *     config = borderImageConfig,
 *     modifier = Modifier.size(200.dp)
 * ) {
 *     // Content
 * }
 * ```
 *
 * ## Limitations
 * - Network images loaded asynchronously
 * - Performance: Custom drawing for each frame
 * (Retro P2e, finding A6#15: "Gradient sources require separate
 * implementation" used to head this list and has been false for a long
 * time — `BorderImageSourceValue.Gradient` is rasterised by
 * [BorderImageGradient], covering linear / radial / conic and their repeating
 * forms. What IS still true is narrower and lives at the parser:
 * `BorderImageGradient.parse` returns null for a syntax it cannot read, and a null
 * bitmap paints no border image at all.)
 */
object BorderImageApplier {

    /**
     * Composable that renders content with a border image.
     *
     * @param config Border image configuration
     * @param modifier Modifier for the container
     * @param fallbackBorderWidth Fallback width if not specified in config
     * @param content Content to render inside the border
     */
    @Composable
    fun BorderImageBox(
        config: BorderImageConfig,
        modifier: Modifier = Modifier,
        fallbackBorderWidth: Dp = 8.dp,
        content: @Composable BoxScope.() -> Unit
    ) {
        if (!config.hasBorderImage) {
            // No border image, just render content
            Box(modifier = modifier, content = content)
            return
        }

        val density = LocalDensity.current

        // Resolve the four border-image-width values against the element's
        // COMPUTED border widths (css-backgrounds-3 §5.3). When every side
        // resolves to 0 — the spec outcome for the initial `1` (or any
        // `<number>`) multiplier on a border-less element — the border
        // image paints NOTHING and must not inset the content either.
        // Browsers render Borders_C06 (`border-image-width: 2`, no border)
        // as a plain background box; the old 8dp fallback painted a thick
        // gradient frame here (Android-web SSIM 0.5861).
        val resolvedTop = config.widthTop.resolve(config.computedBorderTop, config.sliceTop)
        val resolvedRight = config.widthRight.resolve(config.computedBorderRight, config.sliceRight)
        val resolvedBottom = config.widthBottom.resolve(config.computedBorderBottom, config.sliceBottom)
        val resolvedLeft = config.widthLeft.resolve(config.computedBorderLeft, config.sliceLeft)
        if (resolvedTop <= 0.dp && resolvedRight <= 0.dp &&
            resolvedBottom <= 0.dp && resolvedLeft <= 0.dp
        ) {
            // Zero-width border image area — nothing to paint, no inset.
            Box(modifier = modifier, content = content)
            return
        }

        // Use cached image loading
        val urlBitmap = when (val source = config.source) {
            is BorderImageSourceValue.Url -> rememberCachedImage(source.url)
            else -> null
        }

        // A gradient takes the size of the area, which only the drawing knows (BorderImageGradient).
        val gradient = (config.source as? BorderImageSourceValue.Gradient)?.gradient

        // Border widths resolved above against the computed border-widths.
        val borderTop = resolvedTop
        val borderRight = resolvedRight
        val borderBottom = resolvedBottom
        val borderLeft = resolvedLeft

        // Calculate outsets. css-backgrounds-3 §5.4: <length> is literal,
        // <number> is a multiple of the computed border-width, initial 0.
        val outsetTop = config.outsetTop.resolveOutset(config.computedBorderTop)
        val outsetRight = config.outsetRight.resolveOutset(config.computedBorderRight)
        val outsetBottom = config.outsetBottom.resolveOutset(config.computedBorderBottom)
        val outsetLeft = config.outsetLeft.resolveOutset(config.computedBorderLeft)

        Box(
            modifier = modifier
                // Outset is deliberately NOT a layout modifier: css-backgrounds-3
                // §5.4 — "the border image area ... can extend outside the border
                // box" and the outset region "does not trigger scrolling" nor
                // "affect layout". Painting outward is safe here because
                // Modifier.drawBehind draws with an UNCLIPPED DrawScope — Compose
                // only clips a node's drawing when an explicit clip modifier
                // (Modifier.clip / clipToBounds / graphicsLayer(clip = true)) is
                // present, and neither this chain nor the harness's CaptureCanvas
                // wraps components in one (its 16dp canvas padding gives the
                // overdraw room inside the captured rect). The pre-fix code
                // applied outset as an inward .padding(), i.e. the exact INVERSE
                // of the spec: it shrank the border box and pulled the image in.
                .drawWithCache {
                    // Expand the destination geometry outward: outset
                    // (§5.4) PLUS the computed border band PLUS the
                    // resolved CSS padding. The compensation exists
                    // because this drawBehind sits AFTER the
                    // component's own modifier chain, which already
                    // contains StyleApplier.borderContentInset AND
                    // LayoutFacade's padding modifier — so the
                    // DrawScope's (0,0)..(w,h) is the padded CONTENT
                    // box, not the border box. Without adding both
                    // insets back, the 9-slice frame painted inset
                    // inside the content area (the wave-3 device gate
                    // showed the amber frame floating ~20px inside the
                    // perimeter; the skeptic repro showed padding 20px
                    // + border 4px pulling it a further 20px in).
                    // §5.3/§5.4: the border image area IS the border box (+
                    // outset) — reconstruct it by expanding each side
                    // by exactly what the chain inset (destExpansion).
                    val left = destExpansion(outsetLeft.toPx(), config.computedBorderLeft.toPx(), config.resolvedPaddingLeft.toPx())
                    val top = destExpansion(outsetTop.toPx(), config.computedBorderTop.toPx(), config.resolvedPaddingTop.toPx())
                    val right = destExpansion(outsetRight.toPx(), config.computedBorderRight.toPx(), config.resolvedPaddingRight.toPx())
                    val bottom = destExpansion(outsetBottom.toPx(), config.computedBorderBottom.toPx(), config.resolvedPaddingBottom.toPx())
                    val area = outsetDestRect(size.width, size.height, top, right, bottom, left)
                    // In css px: a slice without a unit is a pixel of the image (§5.2).
                    val picture = urlBitmap ?: gradient?.let {
                        BorderImageGradient.picture(it, Size(area.width / this.density, area.height / this.density)) }
                    onDrawBehind {
                        picture?.let { drawBorderImage(it, config, borderTop.toPx(), borderRight.toPx(), borderBottom.toPx(), borderLeft.toPx(),
                            outsetTop = top, outsetRight = right, outsetBottom = bottom, outsetLeft = left) }
                    }
                },
            // NO content padding here — deliberately. css-backgrounds-3 §5:
            // the border-image properties "do not affect layout"; content is
            // inset by border-width ONLY, and ComponentRenderer already
            // chains StyleApplier.borderContentInset (the computed border
            // widths) into `modifier` before wrapping in this Box. The
            // previous extraContentInset padding reserved the part of the
            // resolved border-image-width exceeding the border band, which
            // Chromium never does — skeptic repro: border 10px +
            // border-image-width 15px leaves the web content inset at 10px,
            // while the extra 5px padding here shrank the Android content
            // box and diverged from both web and iOS.
            content = content
        )
    }

    /**
     * Per-side outward expansion of the drawBehind destination: the §5.4
     * outset (the only spec'd growth beyond the border box) plus the two
     * insets the component's modifier chain already applied BEFORE this
     * drawBehind — the computed border band (StyleApplier
     * .borderContentInset) and the resolved CSS padding (LayoutFacade /
     * PaddingApplier). Summing them reconstructs the border box (+outset)
     * from the DrawScope's padded content box. Skeptic repro pinned in
     * BorderImageSpecFixesTest: padding 20px + border 4px + outset 0 on a
     * 200px box → 24px per side, so the dest spans the full 200px.
     * Pure arithmetic, internal for JVM tests.
     */
    internal fun destExpansion(
        outsetPx: Float,
        computedBorderPx: Float,
        resolvedPaddingPx: Float
    ): Float = outsetPx + computedBorderPx + resolvedPaddingPx

    /**
     * The four slice offsets in image pixels AFTER the overlap fix. css-backgrounds-3
     * §5.2 empties the edges of overlapping slices ("if the sum of the right and
     * left widths is equal to or greater than the width of the image"); both
     * natives instead apply §5.3's rule for overlapping WIDTHS ("proportionally
     * reduced until they no longer overlap") to the slices, so the degenerate
     * case still paints (reduceSlices). Plain holder so the reduction stays a
     * pure, JVM-testable function.
     */
    internal data class ReducedSlices(
        val top: Float,
        val right: Float,
        val bottom: Float,
        val left: Float
    )

    /**
     * Apply the proportional slice reduction (css-backgrounds-3 §5.3's
     * width-overlap rule, used here on §5.2 slices — see ReducedSlices): when
     * left+right exceeds the image width (or top+bottom its height) BOTH
     * sides scale by extent/sum, so opposing slice lines never cross.
     * Without this, any slice ≥ 50% (e.g. `border-image-slice: 60%` on a
     * 30×30 source → 18+18 = 36 > 30) produces a NEGATIVE center-column
     * width and inverted src rects downstream. Mirrors the iOS
     * BorderImageMath.nineGrid overlap branch exactly (same clamp, same
     * factor) so both natives paint the identical degenerate geometry.
     * Negative inputs are clamped to 0 first — negative slices are
     * invalid per the §5.2 grammar, matching iOS slicePx's clamp.
     * Pure arithmetic, internal for JVM tests.
     */
    internal fun reduceSlices(
        top: Float,
        right: Float,
        bottom: Float,
        left: Float,
        imageWidth: Float,
        imageHeight: Float
    ): ReducedSlices {
        // Clamp invalid negative inputs before the overlap check (§5.2
        // grammar: slice values are non-negative).
        var t = kotlin.math.max(top, 0f)
        var r = kotlin.math.max(right, 0f)
        var b = kotlin.math.max(bottom, 0f)
        var l = kotlin.math.max(left, 0f)
        // Horizontal overlap: left+right may not exceed the image width.
        // The sum > 0 guard avoids 0/0 on a degenerate zero-width image.
        if (l + r > imageWidth && l + r > 0f) {
            // §5.3-style factor — both sides shrink by the SAME ratio.
            val f = imageWidth / (l + r)
            l *= f
            r *= f
        }
        // Vertical overlap: top+bottom may not exceed the image height.
        if (t + b > imageHeight && t + b > 0f) {
            // Same proportional factor on the vertical axis.
            val f = imageHeight / (t + b)
            t *= f
            b *= f
        }
        // Reduced offsets — center extents are now non-negative.
        return ReducedSlices(top = t, right = r, bottom = b, left = l)
    }

    /**
     * Border-image destination rectangle in the draw scope's local
     * coordinates: the element's border box ([width] × [height] at origin
     * 0,0) EXPANDED outward by the four resolved outsets — css-backgrounds-3
     * §5.4: "The border-image-outset properties specify the amount by which
     * the border image area extends beyond the border box." Origin moves to
     * (−outsetLeft, −outsetTop); size grows by the per-axis outset sums.
     * Pure Compose-geometry math (no DrawScope), internal for JVM tests.
     */
    internal fun outsetDestRect(
        width: Float,
        height: Float,
        outsetTop: Float,
        outsetRight: Float,
        outsetBottom: Float,
        outsetLeft: Float
    ): Rect = Rect(
        // Left/top edges shift OUTWARD (negative local coords) by their outset.
        // `0f - x` instead of unary `-x`: IEEE-754 negation of +0.0 yields
        // −0.0, and Compose Rect's equals compares Floats BITWISE (via
        // Float.equals), so Rect(−0.0,…) != Rect(0.0,…) even though they
        // print identically — a zero outset must produce exactly +0.0.
        left = 0f - outsetLeft,
        top = 0f - outsetTop,
        // Right/bottom edges extend past the border box by their outset.
        right = width + outsetRight,
        bottom = height + outsetBottom
    )

    /**
     * Draw the 9-slice border image into the outset-expanded destination
     * rect (border box grown per css-backgrounds-3 §5.4 — outsets default
     * to 0, keeping the destination exactly the border box).
     */
    private fun DrawScope.drawBorderImage(
        bitmap: ImageBitmap,
        config: BorderImageConfig,
        borderTop: Float,
        borderRight: Float,
        borderBottom: Float,
        borderLeft: Float,
        outsetTop: Float = 0f,
        outsetRight: Float = 0f,
        outsetBottom: Float = 0f,
        outsetLeft: Float = 0f
    ) {
        val imageWidth = bitmap.width.toFloat()
        val imageHeight = bitmap.height.toFloat()

        // Calculate slice sizes in image pixels, then apply the §5.3-style
        // proportional reduction (ReducedSlices): opposing slices whose sum exceeds the
        // image extent scale down by extent/sum — without it, slice ≥ 50%
        // makes (imageWidth − sliceRight) < sliceLeft and the center/edge
        // source rects below get NEGATIVE widths (drawImage crash / garbage
        // geometry). Mirrors the iOS BorderImageMath.nineGrid overlap fix
        // so the two natives agree on the degenerate range.
        val slices = reduceSlices(
            top = config.sliceTop.toPixels(imageHeight),
            right = config.sliceRight.toPixels(imageWidth),
            bottom = config.sliceBottom.toPixels(imageHeight),
            left = config.sliceLeft.toPixels(imageWidth),
            imageWidth = imageWidth,
            imageHeight = imageHeight
        )
        // Reduced per-side slice px — every src rect below uses these.
        val sliceTop = slices.top
        val sliceRight = slices.right
        val sliceBottom = slices.bottom
        val sliceLeft = slices.left

        // Destination area: the border box (`size`) expanded by the outsets
        // (§5.4). drawBehind's DrawScope is unclipped, so the negative /
        // past-size coordinates below paint outside the layout bounds as the
        // spec requires (see the BorderImageBox comment for the clip audit).
        val dest = outsetDestRect(
            width = size.width,
            height = size.height,
            outsetTop = outsetTop,
            outsetRight = outsetRight,
            outsetBottom = outsetBottom,
            outsetLeft = outsetLeft
        )
        // Integer dest edges — drawImage takes IntRect geometry; truncation
        // matches the pre-existing rounding of the border-band edges below.
        val destLeft = dest.left.toInt()
        val destTop = dest.top.toInt()
        val destRight = dest.right.toInt()
        val destBottom = dest.bottom.toInt()

        // Source rectangles (from the image)
        val srcTopLeft = IntRect(0, 0, sliceLeft.toInt(), sliceTop.toInt())
        val srcTopCenter = IntRect(sliceLeft.toInt(), 0, (imageWidth - sliceRight).toInt(), sliceTop.toInt())
        val srcTopRight = IntRect((imageWidth - sliceRight).toInt(), 0, imageWidth.toInt(), sliceTop.toInt())

        val srcMiddleLeft = IntRect(0, sliceTop.toInt(), sliceLeft.toInt(), (imageHeight - sliceBottom).toInt())
        val srcMiddleCenter = IntRect(sliceLeft.toInt(), sliceTop.toInt(), (imageWidth - sliceRight).toInt(), (imageHeight - sliceBottom).toInt())
        val srcMiddleRight = IntRect((imageWidth - sliceRight).toInt(), sliceTop.toInt(), imageWidth.toInt(), (imageHeight - sliceBottom).toInt())

        val srcBottomLeft = IntRect(0, (imageHeight - sliceBottom).toInt(), sliceLeft.toInt(), imageHeight.toInt())
        val srcBottomCenter = IntRect(sliceLeft.toInt(), (imageHeight - sliceBottom).toInt(), (imageWidth - sliceRight).toInt(), imageHeight.toInt())
        val srcBottomRight = IntRect((imageWidth - sliceRight).toInt(), (imageHeight - sliceBottom).toInt(), imageWidth.toInt(), imageHeight.toInt())

        // Destination rectangles — the 9-slice grid of the OUTSET-EXPANDED
        // dest rect (§5.4: "the [border-image] widths ... are measured from
        // the border image area's boundary", i.e. the border bands hug the
        // expanded rect's edges, not the border box's).
        val dstTopLeft = IntRect(destLeft, destTop, destLeft + borderLeft.toInt(), destTop + borderTop.toInt())
        val dstTopCenter = IntRect(destLeft + borderLeft.toInt(), destTop, destRight - borderRight.toInt(), destTop + borderTop.toInt())
        val dstTopRight = IntRect(destRight - borderRight.toInt(), destTop, destRight, destTop + borderTop.toInt())

        val dstMiddleLeft = IntRect(destLeft, destTop + borderTop.toInt(), destLeft + borderLeft.toInt(), destBottom - borderBottom.toInt())
        val dstMiddleCenter = IntRect(destLeft + borderLeft.toInt(), destTop + borderTop.toInt(), destRight - borderRight.toInt(), destBottom - borderBottom.toInt())
        val dstMiddleRight = IntRect(destRight - borderRight.toInt(), destTop + borderTop.toInt(), destRight, destBottom - borderBottom.toInt())

        val dstBottomLeft = IntRect(destLeft, destBottom - borderBottom.toInt(), destLeft + borderLeft.toInt(), destBottom)
        val dstBottomCenter = IntRect(destLeft + borderLeft.toInt(), destBottom - borderBottom.toInt(), destRight - borderRight.toInt(), destBottom)
        val dstBottomRight = IntRect(destRight - borderRight.toInt(), destBottom - borderBottom.toInt(), destRight, destBottom)

        // Draw corners (no scaling needed for repeat, just stretch)
        drawImageRect(bitmap, srcTopLeft, dstTopLeft)
        drawImageRect(bitmap, srcTopRight, dstTopRight)
        drawImageRect(bitmap, srcBottomLeft, dstBottomLeft)
        drawImageRect(bitmap, srcBottomRight, dstBottomRight)

        // Draw edges based on repeat mode
        drawEdge(bitmap, srcTopCenter, dstTopCenter, config.repeatHorizontal, isHorizontal = true)
        drawEdge(bitmap, srcBottomCenter, dstBottomCenter, config.repeatHorizontal, isHorizontal = true)
        drawEdge(bitmap, srcMiddleLeft, dstMiddleLeft, config.repeatVertical, isHorizontal = false)
        drawEdge(bitmap, srcMiddleRight, dstMiddleRight, config.repeatVertical, isHorizontal = false)

        // Draw center if fill is enabled
        if (config.sliceFill) {
            drawImageRect(bitmap, srcMiddleCenter, dstMiddleCenter)
        }
    }

    /**
     * Helper function to draw an image from source rect to destination rect.
     */
    private fun DrawScope.drawImageRect(
        bitmap: ImageBitmap,
        srcRect: IntRect,
        dstRect: IntRect
    ) {
        drawImage(
            image = bitmap,
            srcOffset = IntOffset(srcRect.left, srcRect.top),
            srcSize = IntSize(srcRect.width, srcRect.height),
            dstOffset = IntOffset(dstRect.left, dstRect.top),
            dstSize = IntSize(dstRect.width, dstRect.height)
        )
    }

    /**
     * Draw an edge region with the specified repeat mode.
     */
    private fun DrawScope.drawEdge(
        bitmap: ImageBitmap,
        srcRect: IntRect,
        dstRect: IntRect,
        repeatMode: BorderImageRepeatValue,
        isHorizontal: Boolean
    ) {
        when (repeatMode) {
            BorderImageRepeatValue.STRETCH -> {
                // Simple stretch
                drawImageRect(bitmap, srcRect, dstRect)
            }
            BorderImageRepeatValue.REPEAT, BorderImageRepeatValue.ROUND, BorderImageRepeatValue.SPACE ->
                drawTiledEdge(bitmap, srcRect, dstRect, isHorizontal, repeatMode)
        }
    }

    /**
     * The tiles of an edge that is not stretched. css-backgrounds-3 §5.5: the slice is first scaled to the thickness of
     * the edge, keeping its ratio; then it is repeated from the middle (`repeat`), resized so that a whole number fits
     * (`round`), or set apart evenly with whole tiles only (`space`). BorderImageTiles says where; this paints.
     */
    private fun DrawScope.drawTiledEdge(
        bitmap: ImageBitmap, srcRect: IntRect, dstRect: IntRect, isHorizontal: Boolean, mode: BorderImageRepeatValue,
    ) {
        if (srcRect.width <= 0 || srcRect.height <= 0 || dstRect.width <= 0 || dstRect.height <= 0) return
        val length = if (isHorizontal) dstRect.width else dstRect.height
        val natural = if (isHorizontal) srcRect.width.toFloat() * dstRect.height / srcRect.height
            else srcRect.height.toFloat() * dstRect.width / srcRect.width
        clipRect(dstRect.left.toFloat(), dstRect.top.toFloat(), dstRect.right.toFloat(), dstRect.bottom.toFloat()) {
            for (tile in BorderImageTiles.along(length.toFloat(), natural, mode)) {
                val from = tile.start.roundToInt()
                val to = tile.endInclusive.roundToInt()
                if (to > from) drawImageRect(bitmap, srcRect,
                    if (isHorizontal) IntRect(dstRect.left + from, dstRect.top, dstRect.left + to, dstRect.bottom)
                    else IntRect(dstRect.left, dstRect.top + from, dstRect.right, dstRect.top + to))
            }
        }
    }

    /**
     * Load an image from a URL with caching.
     */
    private suspend fun loadImageFromUrl(urlString: String): ImageBitmap? {
        // Use ImageCache for cached loading
        return ImageCache.loadImage(urlString)
    }

    /**
     * Load an image from a URL without caching (legacy fallback).
     */
    private suspend fun loadImageFromUrlDirect(urlString: String): ImageBitmap? {
        return withContext(Dispatchers.IO) {
            try {
                val url = URL(urlString)
                val inputStream = url.openStream()
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream.close()
                bitmap?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }

    // ==================== GRADIENT RENDERING ====================

    /**
     * Convert BorderImageSliceEdge to pixels.
     */
    private fun BorderImageSliceEdge?.toPixels(dimension: Float): Float {
        if (this == null) return 0f
        return if (isPercentage) {
            (value / 100f) * dimension
        } else {
            value
        }
    }

    /**
     * Resolve one border-image-width value per css-backgrounds-3 §5.3.
     *
     * @param computedBorder the side's COMPUTED border-width (0 when the
     *        side has no border-style) — the basis for `<number>` values
     *        and for the initial value `1`.
     * @param slice the side's border-image-slice, used for `auto` (§5.3:
     *        auto = the intrinsic size of the corresponding slice; for our
     *        gradient/bitmap sources the slice's px value is that size).
     */
    internal fun BorderImageDimension?.resolve(
        computedBorder: Dp,
        slice: BorderImageSliceEdge?
    ): Dp {
        return when (this) {
            // Initial value is the NUMBER 1 → 1 × computed border-width.
            null -> computedBorder
            // auto → slice size when it's an absolute px count; percentage
            // slices refer to the source image, whose px size we don't know
            // here, so fall back to the computed border width.
            BorderImageDimension.Auto ->
                if (slice != null && !slice.isPercentage) slice.value.dp else computedBorder
            is BorderImageDimension.Length -> value
            // TODO(spec §5.3): percentages refer to the border image AREA
            // dimension (border box width/height), which is only known at
            // draw time. Approximated against the computed border width —
            // logged as an honest gap rather than silently wrong: the old
            // code multiplied an arbitrary 8dp constant instead.
            is BorderImageDimension.Percentage -> computedBorder * (value / 100f)
            // <number> = multiple of the computed border-width.
            is BorderImageDimension.Number -> computedBorder * value
        }
    }

    /**
     * Resolve one border-image-outset value per css-backgrounds-3 §5.4:
     * lengths are literal, numbers multiply the computed border-width,
     * initial value 0.
     */
    internal fun BorderImageDimension?.resolveOutset(computedBorder: Dp): Dp {
        return when (this) {
            null -> 0.dp
            BorderImageDimension.Auto -> 0.dp // not a valid outset value
            is BorderImageDimension.Length -> value
            is BorderImageDimension.Percentage -> 0.dp // not valid for outset
            is BorderImageDimension.Number -> computedBorder * value
        }
    }

    /**
     * Apply border image as a modifier.
     *
     * Note: This requires the image to be pre-loaded.
     *
     * @param config Border image configuration
     * @param bitmap Pre-loaded image bitmap
     * @param fallbackBorderWidth Fallback border width
     * @return Modifier with border image drawing
     */
    fun applyBorderImage(
        modifier: Modifier,
        config: BorderImageConfig,
        bitmap: ImageBitmap?,
        fallbackBorderWidth: Dp = 8.dp
    ): Modifier {
        if (!config.hasBorderImage || bitmap == null) {
            return modifier
        }

        // Same §5.3 resolution as BorderImageBox — number/initial values
        // multiply the computed border-width, so a border-less element
        // draws nothing here either.
        val borderTop = config.widthTop.resolve(config.computedBorderTop, config.sliceTop)
        val borderRight = config.widthRight.resolve(config.computedBorderRight, config.sliceRight)
        val borderBottom = config.widthBottom.resolve(config.computedBorderBottom, config.sliceBottom)
        val borderLeft = config.widthLeft.resolve(config.computedBorderLeft, config.sliceLeft)
        if (borderTop <= 0.dp && borderRight <= 0.dp &&
            borderBottom <= 0.dp && borderLeft <= 0.dp
        ) {
            return modifier
        }

        return modifier.drawBehind {
            drawBorderImage(
                bitmap = bitmap,
                config = config,
                borderTop = borderTop.toPx(),
                borderRight = borderRight.toPx(),
                borderBottom = borderBottom.toPx(),
                borderLeft = borderLeft.toPx(),
                // §5.4 outward expansion by the outset ONLY — unlike
                // BorderImageBox this variant attaches to an arbitrary
                // caller-supplied modifier position, so it cannot assume a
                // border/padding inset sits before it in the chain and adds
                // no destExpansion compensation. (No current call sites;
                // ComponentRenderer routes through BorderImageBox.)
                outsetTop = config.outsetTop.resolveOutset(config.computedBorderTop).toPx(),
                outsetRight = config.outsetRight.resolveOutset(config.computedBorderRight).toPx(),
                outsetBottom = config.outsetBottom.resolveOutset(config.computedBorderBottom).toPx(),
                outsetLeft = config.outsetLeft.resolveOutset(config.computedBorderLeft).toPx()
            )
        }
    }

    /**
     * CSS border-image property notes.
     */
    object Notes {
        // Retro P2e (finding A6#15): this constant said "Gradient border
        // images are not yet implemented. They would require parsing the
        // gradient string and creating a shader-based image." Both halves
        // are now history — that is exactly what `parseGradient` +
        // `renderGradientToBitmap` do (android.graphics Linear/Radial/Sweep
        // shaders drawn into a 256x256 bitmap, memoised by
        // rememberCachedGradient). The note is kept as a POINTER rather than
        // deleted because nothing reads these constants programmatically and
        // a reader arriving here should land on the implementation.
        const val GRADIENT_SUPPORT = """
            A gradient border image is painted by the runtime's own gradient code
            into a picture of the border image area (BorderImageGradient). A text
            it does not read leaves the border image out.
        """

        const val PERFORMANCE = """
            Border images are drawn every frame using drawBehind.
            For static borders, consider caching the result or
            using a custom CompositionLocal.
        """

        const val NETWORK_IMAGES = """
            Network images are loaded asynchronously.
            The border will not appear until the image loads.
            Consider adding a loading state or placeholder.
        """
    }
}
