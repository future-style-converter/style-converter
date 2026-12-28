// StylePageGeometry.kt
// Page — wave 60: every number that differs between the test pictures and an
// app's page. StylePageCanvas has no second path: what is not here is the same
// for both. Twin: SwiftUI StylePageGeometry.swift.
package com.styleconverter.runtime.page

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.renderer.COMPOSED_CANVAS_MIN_HEIGHT_DP
import com.styleconverter.runtime.core.renderer.COMPOSED_ICB_CLIP_VERTICAL_SLACK_PX
import com.styleconverter.runtime.core.renderer.WPT_CANVAS_FRAME_DP

/**
 * @property width the width of the whole sheet, its frame included.
 * @property frame the white border of the test pictures, on all four sides.
 * @property minHeight the sheet is never lower than this.
 */
@StylePageCaptureApi
@ConsistentCopyVisibility
data class StylePageGeometry internal constructor(
    internal val width: Dp,
    val frame: Dp,
    internal val minHeight: Dp,
    internal val viewport: Viewport,
    internal val bottomEdge: BottomEdge,
    /** `fixed` boxes stay on screen, in a layer over the page's scroller (StylePagePins). */
    internal val pinsFixed: Boolean = false,
    /** Whose pixels and whose system font count (LocalStylePageMetrics). */
    internal val metrics: StylePageMetrics = StylePageMetrics.DEVICE,
) {
    /** Where the viewport's height comes from (`vh`, and the box that boxes lifted out of the flow are placed in). */
    sealed interface Viewport {
        /** The page is measured once and that height stays: the reference pictures are made this way. Wrong for a page whose size can change. */
        data object FollowsContentOnce : Viewport

        /** A given height: what is visible at once. */
        data class Fixed(val height: Dp) : Viewport
    }

    /** What happens to a box that hangs below the page's end. */
    enum class BottomEdge {
        /** It is drawn: the reference pictures are never cropped there. */
        OPEN,

        /** It is cut with the page. */
        CUT,
    }

    /** The lower edge of the content's clip on a sheet [heightPx] high. */
    internal fun clipBottomPx(heightPx: Float, framePx: Float): Float =
        if (bottomEdge == BottomEdge.CUT) heightPx - framePx
        else heightPx + COMPOSED_ICB_CLIP_VERTICAL_SLACK_PX

    companion object {
        /**
         * The test pictures. `tools/titan/capture-browser-ref.mjs` draws the
         * references 390 wide with a 16 px frame and at least 600 high.
         */
        fun capture(width: Dp = 390.dp): StylePageGeometry = StylePageGeometry(
            width, frame = WPT_CANVAS_FRAME_DP.dp, minHeight = COMPOSED_CANVAS_MIN_HEIGHT_DP.dp,
            viewport = Viewport.FollowsContentOnce, bottomEdge = BottomEdge.OPEN, metrics = StylePageMetrics.REFERENCE,
        )

        /** An app's page that scrolls itself: at least as high as what is visible. */
        internal fun page(width: Dp, visibleHeight: Dp): StylePageGeometry = StylePageGeometry(
            width, frame = 0.dp, minHeight = visibleHeight,
            viewport = Viewport.Fixed(visibleHeight), bottomEdge = BottomEdge.CUT, pinsFixed = true,
        )

        /** A page inside a scroller of the app: as high as its content. */
        internal fun host(width: Dp, viewportHeight: Dp): StylePageGeometry = StylePageGeometry(
            width, frame = 0.dp, minHeight = 0.dp,
            viewport = Viewport.Fixed(viewportHeight), bottomEdge = BottomEdge.CUT,
        )
    }
}
