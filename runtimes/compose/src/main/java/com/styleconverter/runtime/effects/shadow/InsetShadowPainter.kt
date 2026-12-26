package com.styleconverter.runtime.effects.shadow

// Draw-time half of the INSET box-shadow painter — carved out of ShadowApplier
// in retro round 2 (lane F1) under the file-size rule, the way retro R6 carved
// out OutsetShadowPainter: ShadowApplier had crept back over the ~300-line
// split threshold (324) before the margin-box threading added its lines. The
// body is the private `applyInsetShadows` that lived there, with ONE geometry
// change — the border box now comes from ShadowGeometry.borderBoxRect with the
// margin bands subtracted (see paint). Deliberately NOT named `*Applier`:
// coverage-audit.mjs / doc-staleness-check count dedicated property appliers
// by that suffix, and this is a helper of the BoxShadow applier.
import androidx.compose.ui.Modifier
// Content first, then the shadow ON TOP of it (an inset shadow is inside the
// box, css-backgrounds-3 §6.1.1: "drawn inside the padding edge only").
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
// One canvas transform shifts the whole clip+hole block — see paint.
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpOffset
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.borders.radius.clipToBox
// The resolved margin bands ride in as a value (retro round-2 F1) — see paint.
import com.styleconverter.runtime.spacing.MarginInsets

/**
 * Paints every INSET `box-shadow` layer of one element, over its content and
 * clipped to its border box (css-backgrounds-3 §6.1.1). Entered only from
 * [ShadowApplier.applyFullShadow]. The chain shape is unchanged by the
 * carve-out — one `drawWithContent` node, which ShadowPositionOffsetTest /
 * ShadowMarginBoxTest pin.
 */
internal object InsetShadowPainter {

    /**
     * Apply inset shadows - drawn inside the element boundary.
     *
     * Inset shadows are implemented by:
     * 1. Clipping to the element boundary
     * 2. Drawing the shadow from outside inward (inverted)
     *
     * @param positionOffset the element's resolved position offset — see
     *   ShadowApplier.applyFullShadow's KDoc.
     * @param marginInsets the element's resolved POSITIVE margin bands
     *   (retro round-2 F1, skeptic S3 must-fix — "the inset painter shares
     *   the defect"). This node is OUTER of step 4's margin `absolutePadding`
     *   so `size` is the MARGIN box (CSS2 §8.1); before F1 the clip box and
     *   the hole were the whole node, so a margined element's inset shadow
     *   hugged its margin edge instead of its border edge. The bands are
     *   folded into the ONE translate below together with the position
     *   offset (ShadowGeometry.borderBoxRect gives both the origin and the
     *   size), so clip, outer rect and hole can never shear apart. Default
     *   NONE keeps every margin-less caller byte-identical. Zero corpus /
     *   dark-stage carriers today (no inset shadow on a margined element).
     */
    fun paint(
        modifier: Modifier,
        shadows: List<ShadowData>,
        radiusConfig: BorderRadiusConfig,
        positionOffset: DpOffset = DpOffset.Zero,
        marginInsets: MarginInsets = MarginInsets.NONE,
        // Wave 58 (L7 U1): the shadow lives inside the PADDING edge, so the
        // border widths come off the box exactly like the margin bands.
        borderBands: MarginInsets = MarginInsets.NONE,
    ): Modifier {
        return modifier.drawWithContent {
            // Draw the content first. NOT translated: the content chain
            // already contains step 4's absoluteOffset and absolutePadding,
            // so it lands in the border box on its own — only OUR shadow
            // geometry below is authored in this node's un-offset,
            // margin-box local space.
            drawContent()

            // The BORDER box in this node's space: its origin is what the block
            // below translates to (Dp→px is only legal inside draw, so the
            // bands convert here, as in OutsetShadowPainter).
            val box = ShadowGeometry.borderBoxRect(
                widthPx = size.width,
                heightPx = size.height,
                positionOffsetXPx = positionOffset.x.toPx(),
                positionOffsetYPx = positionOffset.y.toPx(),
                marginLeftPx = marginInsets.left.toPx(),
                marginTopPx = marginInsets.top.toPx(),
                marginRightPx = marginInsets.right.toPx(),
                marginBottomPx = marginInsets.bottom.toPx(),
            )
            // The PADDING box with its own corners (css-backgrounds-3 §4.2), the
            // edge an inset shadow starts from. Until wave 59 the radius never
            // reached this painter and a rounded box got a square shadow.
            val padding = RoundedBox.borderBox(box.size, radiusConfig, this, layoutDirection).inset(EdgeBands(
                borderBands.top.toPx(), borderBands.right.toPx(), borderBands.bottom.toPx(), borderBands.left.toPx()))

            // One canvas transform shifts the whole inset block — bounds
            // clip, outer rect, and inner hole together — so the clip can
            // never shear away from the hole. Unlike the outset path this
            // can't route each coordinate through the ShadowGeometry rect
            // seam: the hole is an android.graphics.Path (a throwing stub in
            // the JVM unit suite), so the translate keeps all three pieces on
            // one transform instead of hand-offsetting each coordinate.
            // Everything inside is authored in BORDER-box space: (0,0) is the
            // border box's top-left, box.width × box.height its size.
            translate(left = box.left, top = box.top) {

                // Nothing of the shadow may leave the padding box.
                clipToBox(padding) {
                    // §6.1: the first shadow of the list is on top, so it is painted last.
                    for (shadowData in shadows.asReversed()) {
                        drawIntoCanvas { canvas ->
                            // For inset shadows, we draw a large rect with a hole
                            // and apply blur to create the inner shadow effect
                            val offsetX = shadowData.offsetX.toPx()
                            val offsetY = shadowData.offsetY.toPx()
                            val spread = shadowData.spreadRadius.toPx()
                            val blur = shadowData.blurRadius.toPx()
                            val hole = ShadowGeometry.insetHole(padding, spread)
                                .let { it.copy(rect = it.rect.translate(offsetX, offsetY)) }

                            val nativePaint = android.graphics.Paint().apply {
                                isAntiAlias = true
                                color = shadowData.color.toArgb()

                                // Same CSS→Skia radius conversion as the outset
                                // path (derivation in blurMaskRadius) — the raw
                                // CSS radius over-blurred inset shadows by the
                                // same ~2.3× factor. Guard: BlurMaskFilter
                                // throws on radius ≤ 0.
                                val maskRadius = ShadowApplier.blurMaskRadius(blur)
                                if (maskRadius > 0f) {
                                    maskFilter = android.graphics.BlurMaskFilter(
                                        maskRadius,
                                        android.graphics.BlurMaskFilter.Blur.NORMAL
                                    )
                                }
                            }

                            // Create the inset shadow by drawing the negative space
                            // The shadow is drawn at the edges by using a path with a hole
                            val outerPadding = blur + spread.coerceAtLeast(0f) + 50f
                            val path = android.graphics.Path().apply {
                                // Outer rect (large, outside visible area)
                                addRect(
                                    -outerPadding,
                                    -outerPadding,
                                    box.width + outerPadding,
                                    box.height + outerPadding,
                                    android.graphics.Path.Direction.CW
                                )

                                // The hole, where no shadow appears. One the
                                // spread has eaten up is empty: all shadow.
                                if (!hole.rect.isEmpty) {
                                    val c = hole.corners
                                    addRoundRect(
                                        hole.rect.left, hole.rect.top, hole.rect.right, hole.rect.bottom,
                                        floatArrayOf(
                                            c.topLeft.x, c.topLeft.y, c.topRight.x, c.topRight.y,
                                            c.bottomRight.x, c.bottomRight.y, c.bottomLeft.x, c.bottomLeft.y,
                                        ),
                                        android.graphics.Path.Direction.CCW,
                                    )
                                }
                            }

                            canvas.nativeCanvas.drawPath(path, nativePaint)
                        }
                    }
                }
            }
        }
    }
}
