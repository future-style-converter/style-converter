// StylePageSticky.kt
// Page — wave 63: which boxes of a document stick, and the page that moves them.
package com.styleconverter.runtime.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.styleconverter.runtime.color.LocalPageWindow
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.media.MediaBucketEvaluator
import com.styleconverter.runtime.core.renderer.LateLengths
import com.styleconverter.runtime.core.renderer.composedIcbExtentDp
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.layout.position.PlacedInForce
import com.styleconverter.runtime.layout.position.StickyPage
import com.styleconverter.runtime.layout.position.StickyPlan
import com.styleconverter.runtime.layout.position.StickyRefusal

/** The plan of [document] on this sheet; [drawn]: its roots as PagePlacement leaves them. Null without a sticky box. */
internal fun stickyPlan(document: StylePageDocument, drawn: List<IRComponent>, geometry: StylePageGeometry, dark: Boolean): StickyPlan? {
    if (!document.mayStick) return null
    val surface = composedIcbExtentDp(geometry.width.value, geometry.frame.value)
    val height = (geometry.viewport as? StylePageGeometry.Viewport.Fixed)?.height ?: return null
    // Before PagePlacement: that takes the insets away, which are no offsets (StickyInFlow).
    return StickyPlan.of(PlacedInForce.page(LateLengths.page(document.roots), surface, dark), drawn,
        LengthShare.Page(geometry.width.value, height.value), scrolls = geometry.pinsFixed, document.keyframes) { MediaBucketEvaluator.evaluate(it, surface, dark) }
}

/** Is a box of the document sticky, or in one of its media blocks or states? Asked once (StylePageDocument.mayStick). */
internal fun mayStick(c: IRComponent): Boolean =
    (c.properties + c.media.flatMap { it.properties } + c.selectors.flatMap { it.properties }).any { it.type == "Position" && "sticky" in it.data.toString().lowercase() } ||
        c.children.orEmpty().any(::mayStick)

/** What moves the sticky boxes of a page; null in a test picture, in an app's scroller and for a page without any. */
@Composable
internal fun rememberStickyPage(document: StylePageDocument, drawn: List<IRComponent>, geometry: StylePageGeometry, dark: Boolean): StickyPage? {
    val window = LocalPageWindow.current
    val density = LocalDensity.current.density
    return remember(document, drawn, geometry, window, density, dark) {
        if (window == null || !geometry.pinsFixed) null
        else stickyPlan(document, drawn, geometry, dark)?.takeIf { it.boxes.isNotEmpty() }?.let {
            StickyPage(it, window, density) { StickyRefusal.line(listOf(StickyRefusal.NO_BOX))?.let { line -> document.logOnce(StylePageRefusal.STICKY, line) } } }
    }
}
