// StylePageValues.kt
// Page — wave 60: the values a page hands down to its boxes. The sheet and the
// layer of boxes that stay on screen both stand in them. Twin: SwiftUI
// StylePageValues.swift.
package com.styleconverter.runtime.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRKeyframeStop
import com.styleconverter.runtime.core.renderer.ComposedViewport

/**
 * The width of the page in css px, null outside a page. What a text remembers of
 * its first layout holds for this width only; in a test picture it is constant.
 */
val LocalStylePageWidth = compositionLocalOf<Float?> { null }

@Composable
internal fun StylePageValues(
    layout: StylePageLayout,
    roots: List<IRComponent>,
    keyframes: Map<String, List<IRKeyframeStop>>,
    viewportHeight: Dp,
    sticky: com.styleconverter.runtime.layout.position.StickyPage?,
    content: @Composable () -> Unit,
) {
    val canvasDensity = LocalDensity.current
    // Wave 63: a page without a sticky box gives nothing down.
    if (sticky != null) {
        CompositionLocalProvider(com.styleconverter.runtime.layout.position.StickyPage.Local provides sticky) {
            StylePageValues(layout, roots, keyframes, viewportHeight, null, content)
        }
        return
    }
    // Same dynamic-value channels as the test app's CaptureCanvas, so %/calc,
    // media buckets and keyframes resolve identically. Forced states and
    // the animation time are the test app's; it sets them around the page.
    CompositionLocalProvider(
        com.styleconverter.runtime.core.variables.LocalContainingBlock provides
            com.styleconverter.runtime.core.variables.ContainingBlock(
                // Content box = canvas width − the RESOLVED horizontal
                // pad (358dp at the 16dp default), the same containing
                // block the ref's padded body gives. wave-24 B-RC5: reads
                // the resolved pad, not the constant, so a ref that zeroes
                // its body padding hands % widths the full 390dp — the
                // same number Chromium gives that ref's body content box.
                // wave-52 L2 (M1): minus the body's positive horizontal
                // margin as well — the ref's body content box is
                // 358 − margins (027: 158), which is what its children's
                // percentages resolve against.
                // Wave 57 (L7 U1): or the width the body declares.
                widthPx = layout.flowWidth.value
            ),
        // wave-26 (lane RES residual 2): the runtime-v1 media width basis
        // is the ref's RENDER viewport (358 at the 390 default), not the
        // framed 390 image. capture-browser-ref.mjs lays the ref page out
        // in a REF_RENDER_WIDTH viewport and memcpy's the 16px frame onto
        // the finished PNG, where no media query can observe it — so a
        // `(max-width: 380px)` bucket is ACTIVE in the ref and was
        // INACTIVE here. Composed capture only (this canvas), so the
        // per-component 390 basis and the dark stage are untouched.
        com.styleconverter.runtime.core.media.MediaBucketEvaluator.LocalRenderSurfaceWidthPx provides
            layout.icbWidth.value,
        // wave-26 (lane RES residual 2): the SAME viewport for vw/vh —
        // the runtime's DynamicValueResolver rewrites vw/vh/vmin/vmax
        // against this channel when it is non-null and keeps its
        // historical LocalConfiguration screen-dp basis when it is null
        // (every non-composed path), so the 327 dark-stage baselines
        // never see it. Height is the frozen measured ICB extent, which
        // is what the ref's second-pass viewport is.
        com.styleconverter.runtime.core.renderer.LocalComposedViewport provides
            ComposedViewport(widthPx = layout.icbWidth.value, heightPx = viewportHeight.value),
        // Wave 58 (L2 U4): whole-pixel edges for fractional heights.
        com.styleconverter.runtime.layout.FractionalStack.LocalSlots provides
            remember(roots, canvasDensity) {
                com.styleconverter.runtime.layout.FractionalStack.slots(roots, canvasDensity.density)
            },
        com.styleconverter.runtime.animations.KeyframeAnimationDriver.LocalDocumentKeyframes provides
            keyframes,
        LocalStylePageWidth provides layout.geometry.width.value,
        content = content,
    )
}
