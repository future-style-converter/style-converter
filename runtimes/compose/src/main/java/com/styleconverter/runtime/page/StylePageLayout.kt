// StylePageLayout.kt
// Page — wave 60: the arithmetic of a page as plain numbers, without drawing.
// StylePageCanvas reads its widths and its viewport here. Its page height is
// what the column comes to; `pageHeight` says the same number for the tests.
// Twin: SwiftUI StylePageLayout.swift. The numbers of both are in
// tools/titan/fixtures/page-view/expected.json.
package com.styleconverter.runtime.page

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.renderer.composedIcbExtentDp
import com.styleconverter.runtime.core.renderer.composedIcbHeightDp

/** The layout of one document's [page] in one [geometry]. */
internal class StylePageLayout(val page: StylePageRoots, val geometry: StylePageGeometry) {
    /** Frame plus the body's own padding per side. */
    val pad: CanvasPadding = page.resolvedPadding

    /** The body's margin; a negative side moves the flow and does not narrow it. */
    val margin: CanvasMargin = page.resolvedMargin

    /** The width the body itself declares, if any (wave 57, L7 U1). */
    val bodyWidthPx: Float? = resolveComposedCanvasBodyWidthPx(page.roots)

    /** The width the page is laid out in: the sheet without its frame. */
    val icbWidth: Dp get() = composedIcbExtentDp(geometry.width.value, geometry.frame.value).dp

    /** The width of the top-level blocks. */
    val flowWidth: Dp get() = bodyWidthPx?.dp ?: (geometry.width - pad.horizontal - margin.insetHorizontal)

    /** Where the first block starts, before its own margin. */
    val flowOrigin: DpOffset get() = DpOffset(pad.left + margin.insetLeft, pad.top + margin.insetTop)

    /** The viewport's height. [measured] is the sheet's height once it is known. */
    fun viewportHeight(measured: Dp): Dp = fixedViewportHeight
        ?: composedIcbHeightDp(measured.value, geometry.minHeight.value, geometry.frame.value).dp

    /** The viewport's height when it is given, null when it follows the content. */
    val fixedViewportHeight: Dp? get() = (geometry.viewport as? StylePageGeometry.Viewport.Fixed)?.height

    private val bodyPaddings: Dp get() = pad.top + pad.bottom - geometry.frame * 2

    /**
     * The least height of the column of blocks, so that the body gets its
     * minimum height; null without one. It counts without the padding under
     * `box-sizing: content-box`.
     */
    val flowMinHeight: Dp? = page.bodyMinHeight(fixedViewportHeight)
        ?.let { if (page.bodyIsContentBox(onPage = fixedViewportHeight != null)) it else maxOf(0.dp, it - bodyPaddings) }

    /** The body's border box around [flowHeight] of blocks. */
    fun bodyHeight(flowHeight: Dp): Dp = bodyPaddings + maxOf(flowMinHeight ?: 0.dp, flowHeight)

    /** The height of the sheet around [flowHeight] of blocks. */
    fun pageHeight(flowHeight: Dp): Dp {
        val outside = geometry.frame * 2 + margin.insetTop + margin.insetBottom
        return maxOf(geometry.minHeight, outside + bodyHeight(flowHeight))
    }
}
