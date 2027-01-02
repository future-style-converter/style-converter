// StylePage.kt
// Page — wave 60: a whole document as a page of an app. It finds its size,
// owns the scroller, keeps `fixed` boxes on screen and takes back what the app
// round it would leak into the page. All drawing is StylePageCanvas's, the
// sheet the test pictures are taken of. Twin: SwiftUI StylePage.swift.
package com.styleconverter.runtime.page

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.color.LocalPageWindow
import com.styleconverter.runtime.color.PageWindow
import com.styleconverter.runtime.layout.position.PagePlacement

/**
 * Shows a whole document as a browser would show the page.
 *
 * ```kotlin
 * // Outside composition and off the main thread; a broken document throws IllegalArgumentException.
 * val page = withContext(Dispatchers.Default) { runCatching { StylePageDocument.parse(json) } }.getOrNull()
 * StylePage(page, Modifier.fillMaxSize().background(page.canvasColor).systemBarsPadding())
 * ```
 *
 * The page draws in the room it is given and never reads the safe area.
 *
 * Limits, each also said once in the log (`page.*`):
 *  - **The text size of the phone's settings is not followed.** Letters would
 *    grow while lines and boxes would not. Offer another way to read a long text
 *    to people who need larger letters.
 *  - `position: sticky` sticks when the page scrolls itself. In a scroller of the app
 *    ([StylePageScrolling.Host]) the box stays at its normal place, as it does in a few
 *    layouts the log names. `backdrop-filter` is not drawn.
 *  - Form controls are drawn, they take no input. Links lead nowhere.
 *  - Only one page with fonts or pictures of its own can be on screen at a time.
 *  - Nothing sideways of the page can be reached. What hangs out below it can (PageReach).
 *
 * @param document parsed once ([StylePageDocument.parse]) and kept.
 * @param scrolling [StylePageScrolling.Page] needs a bounded height. Inside a
 *   scroller of the app use [StylePageScrolling.Host].
 * @param colorScheme what `prefers-color-scheme` and `light-dark()` answer.
 */
@Composable
fun StylePage(
    document: StylePageDocument,
    modifier: Modifier = Modifier,
    scrolling: StylePageScrolling = StylePageScrolling.Page,
    colorScheme: StyleColorScheme = StyleColorScheme.System,
) {
    when (scrolling) {
        is StylePageScrolling.Host -> Box(modifier) {
            Sheet(document, scrolling.width, scrolling.viewportHeight, pinsFixed = false, colorScheme)
        }
        StylePageScrolling.Page -> BoxWithConstraints(modifier) {
            check(constraints.hasBoundedHeight) { NEEDS_A_HEIGHT }
            Sheet(document, maxWidth, maxHeight, pinsFixed = true, colorScheme)
        }
    }
}

internal const val NEEDS_A_HEIGHT =
    "StylePage needs a bounded height. Use StylePageScrolling.Host inside a scrolling parent."

/** The page's size in both modes: a width to lay out in, and a height that `vh` can count from. */
internal fun isPageSize(width: Dp, viewportHeight: Dp): Boolean =
    width.value.isFinite() && width.value > 0f && viewportHeight.value.isFinite() && viewportHeight.value >= 0f

@Composable
private fun Sheet(document: StylePageDocument, width: Dp, height: Dp, pinsFixed: Boolean, colorScheme: StyleColorScheme) {
    if (!isPageSize(width, height)) {
        document.logOnce(StylePageRefusal.NO_SIZE, "nothing is drawn at $width x $height")
        return
    }
    // A new document starts at its top; one that gets its files back stays where it is.
    val scroll = if (pinsFixed) key(document) { rememberScrollState() } else null
    val density = LocalDensity.current
    val window = remember(width, height, scroll, density) { with(density) { PageWindow(width.toPx(), height.toPx(), scroll) } }
    WithAssets(document) {
        AsAPage(width, height, colorScheme) {
            // Of the tree that StylePageCanvas draws: a media block can fix a box to the screen, or free it.
            val dark = androidx.compose.foundation.isSystemInDarkTheme()
            remember(document, pinsFixed, width, height, dark) {
                val geometry = if (pinsFixed) StylePageGeometry.page(width, height) else StylePageGeometry.host(width, height)
                val surface = com.styleconverter.runtime.core.renderer.composedIcbExtentDp(geometry.width.value, geometry.frame.value)
                // With the late lengths: without them an inset in em looks unreadable.
                val drawn = PagePlacement.rewrite(com.styleconverter.runtime.layout.position.PlacedInForce.page(
                    com.styleconverter.runtime.core.renderer.LateLengths.page(document.roots), surface, dark), document.mayStick)
                StylePageRefusal.of(drawn, pinsFixed, stickyPlan(document, drawn, geometry, dark))
                    .forEach { (key, line) -> document.logOnce(key, line) }
            }
            CompositionLocalProvider(LocalPageWindow provides window) {
                if (scroll == null) {
                    Box(window.here) { StylePageCanvas(document, StylePageGeometry.host(width, height)) }
                } else {
                    // The sheet scrolls; the pinned boxes lie over it and are cut at the visible area.
                    Box(Modifier.fillMaxSize().clipToBounds().then(window.here)) {
                        StylePageCanvas(document, StylePageGeometry.page(width, height), scroller = Modifier.verticalScroll(scroll))
                    }
                }
            }
        }
    }
}

/** The document's files are there before its text is measured; and again when another page took their place. */
@Composable
private fun WithAssets(document: StylePageDocument, content: @Composable () -> Unit) {
    remember(document) { StylePageAssetOwner.install(document) }
    DisposableEffect(document) {
        StylePageAssetOwner.enter(document)
        onDispose { StylePageAssetOwner.leave(document) }
    }
    // Also a new page for a new document: it starts at its top.
    key(document, if (document.hasOwnAssets) StylePageAssetOwner.returns else 0) { content() }
}

/**
 * Takes back what the app round the page has set for its own text and layout:
 * a page reads from the left and has black text of its own size (rule 6 of
 * tools/titan/results/wave60-plan/design/DESIGN-page.md). `isSystemInDarkTheme`
 * and the width that media queries fall back to come from the configuration, so
 * the page gets a changed copy.
 */
@Composable
private fun AsAPage(width: Dp, height: Dp, colorScheme: StyleColorScheme, content: @Composable () -> Unit) {
    val system = LocalConfiguration.current
    val configuration = remember(system, width, height, colorScheme) {
        Configuration(system).apply {
            uiMode = pageUiMode(uiMode, colorScheme)
            screenWidthDp = width.value.toInt()
            screenHeightDp = height.value.toInt()
        }
    }
    CompositionLocalProvider(
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f),
        // List markers without a colour take this one; in a dark theme they were white on white.
        LocalContentColor provides Color.Black,
        content = content,
    )
}

/** [uiMode] with the night bits that [colorScheme] asks for. */
internal fun pageUiMode(uiMode: Int, colorScheme: StyleColorScheme): Int {
    val night = when (colorScheme) {
        StyleColorScheme.System -> return uiMode
        StyleColorScheme.Light -> Configuration.UI_MODE_NIGHT_NO
        StyleColorScheme.Dark -> Configuration.UI_MODE_NIGHT_YES
    }
    return uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
}
