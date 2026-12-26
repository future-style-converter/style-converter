package app.parsing.css.properties.shorthands

import kotlin.test.Test
import kotlin.test.assertEquals

/** Wave 58 L19: one box keyword in the background shorthand. */
class Wave58BackgroundBoxTest {
    @Test
    fun oneBackgroundBoxKeywordSetsOriginAndClip() {
        // WPT css-backgrounds attachment-local-clipping-color-3
        val out = BackgroundExpander.expand("green content-box")
        assertEquals("content-box", out["background-origin"])
        assertEquals("content-box", out["background-clip"])
        val two = BackgroundExpander.expand("url(a.png) padding-box content-box")
        assertEquals("padding-box", two["background-origin"])
        assertEquals("content-box", two["background-clip"])
    }
}
