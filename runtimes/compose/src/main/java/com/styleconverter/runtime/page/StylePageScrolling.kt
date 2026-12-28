// StylePageScrolling.kt
// Page — wave 60: the two choices an app makes about a page.
// Twin: SwiftUI StylePageScrolling.swift.
package com.styleconverter.runtime.page

import androidx.compose.ui.unit.Dp

/** Who scrolls a [StylePage]. */
sealed interface StylePageScrolling {
    /** The page fills the room it is given and scrolls inside it. `fixed` boxes stay on screen. */
    data object Page : StylePageScrolling

    /**
     * The page is as high as its content and lies in a scroller of the app.
     * `fixed` boxes scroll with it: the page does not know the app's scroller.
     *
     * @property width the width the page is laid out in.
     * @property viewportHeight what `100vh` means, and the box that `fixed` and
     *   page-anchored `absolute` boxes are placed in: the height of the app's scroller.
     */
    data class Host(val width: Dp, val viewportHeight: Dp) : StylePageScrolling
}

/**
 * What `prefers-color-scheme` and `light-dark()` answer on a page. The page
 * itself stays white with black text unless the document colours it.
 */
enum class StyleColorScheme { System, Light, Dark }
