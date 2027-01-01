package com.styleconverter.runtime.color

// Wave 60, round 8 (lane android): css-backgrounds-3 §2.4 `background-attachment: fixed` — the image is placed in the
// viewport, not in the box: the box is a window on it. Inside a transformed ancestor it counts as `scroll`
// (css-transforms-1 §3), and so it does where no page canvas reports its place. Twin: FixedBackground.swift.
// Round 9: in a page of an app the viewport is the visible window (PageWindow), not the whole sheet.

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import com.styleconverter.runtime.effects.backdrop.BackdropPassCoordinator
import com.styleconverter.runtime.layout.position.CanvasRootHoist

/**
 * The part of a page that an app shows: [width] x [height] px, and how far the page is scrolled in it.
 * [scroll] is null in a scroller of the app: nobody tells how far that is, so the window is the top of the page, as it is for `position: fixed`.
 */
class PageWindow(private val width: Float, private val height: Float, private val scroll: ScrollState?) {

    private var place: LayoutCoordinates? = null

    /** What is visible at once, in px. */
    internal val size: Size get() = Size(width, height)

    /** How far the page is scrolled, in px. For the placement or the drawing: read there, the page is not composed again. */
    internal fun scrolled(): Int = scroll?.value ?: 0

    /** Goes on the box that has the window's size, outside the scroller. */
    val here: Modifier = Modifier.onPlaced { place = it }

    /** The corner of [box] on the whole sheet: scrolling does not change it. Null before the page is placed. */
    internal fun onSheet(box: LayoutCoordinates): Offset? =
        place?.takeIf { it.isAttached }?.let { onSheet(it.localPositionOf(box, Offset.Zero), scroll?.value ?: 0) }

    /** Where the window lies, seen from a box at [corner] of the sheet. Reads the scroll place: the box is painted again, no more. */
    internal fun area(corner: Offset): BackgroundArea = area(corner, Size(width, height), scroll?.value ?: 0)

    companion object {
        internal fun onSheet(inWindow: Offset, scrolled: Int) = inWindow + Offset(0f, scrolled.toFloat())
        internal fun area(corner: Offset, window: Size, scrolled: Int) = BackgroundArea(Offset(0f, scrolled.toFloat()) - corner, window)
    }
}

/** The window of the page around; null in a test picture, whose sheet is the viewport. */
val LocalPageWindow = staticCompositionLocalOf<PageWindow?> { null }

/** Where the viewport lies, seen from one box. */
class FixedBackground {

    /** The box's corner in the window, or on the sheet of a page; null until it is laid out, and inside a transform. */
    private var corner by mutableStateOf<Offset?>(null)
    private var page: PageWindow? = null

    /** Reads the place of the box at this point of its chain. */
    fun probe(chain: Modifier): Modifier = chain.composed {
        val moved = CanvasRootHoist.LocalHasTransformedAncestor.current
        val window = LocalPageWindow.current
        page = window
        Modifier.onGloballyPositioned { corner = if (moved) null else if (window != null) window.onSheet(it) else it.positionInWindow() }
    }

    /** The positioning area of a fixed layer: the page's window, or the canvas without its frame. */
    internal fun area(): BackgroundArea? {
        page?.let { window -> return corner?.let(window::area) }
        val pass = BackdropPassCoordinator.current
        return corner?.let { area(it, pass.canvasOriginInWindow, Size(pass.canvasSize.width.toFloat(), pass.canvasSize.height.toFloat()), pass.framePx.toFloat()) }
    }

    companion object {
        internal fun area(corner: Offset, canvas: Offset, size: Size, frame: Float): BackgroundArea? =
            if (size.width <= 2 * frame || size.height <= 2 * frame) null
            else BackgroundArea(canvas + Offset(frame, frame) - corner, Size(size.width - 2 * frame, size.height - 2 * frame))
    }
}
