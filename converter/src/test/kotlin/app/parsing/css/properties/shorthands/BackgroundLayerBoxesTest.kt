package app.parsing.css.properties.shorthands

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Wave 60: the box words of a background with several layers. */
class BackgroundLayerBoxesTest {

    private fun boxes(value: String) = BackgroundExpander.expand(value).let { it["background-origin"] to it["background-clip"] }

    @Test
    fun theGradientBorder() {
        val out = BackgroundExpander.expand(
            "linear-gradient(#fff, #fff) padding-box, linear-gradient(90deg, #c00, #fc0) border-box")
        assertEquals("linear-gradient(#fff, #fff), linear-gradient(90deg, #c00, #fc0)", out["background-image"])
        assertEquals("padding-box, border-box", out["background-origin"])
        assertEquals("padding-box, border-box", out["background-clip"])
    }

    @Test
    fun twoWordsAreOriginThenClipAndALayerWithoutOneTakesTheInitialValues() {
        assertEquals("content-box, padding-box" to "border-box, border-box",
            boxes("url(a.png) no-repeat content-box border-box, url(b.png)"))
    }

    @Test
    fun textIsAPaintingAreaOnly() {
        assertEquals("padding-box, padding-box" to "text, border-box", boxes("linear-gradient(red, blue) text, url(b.png)"))
        assertEquals(null to "text", boxes("linear-gradient(red, blue) text"))
    }

    @Test
    fun theColourKeepsTheClipOfItsOwnLayer() {
        val out = BackgroundExpander.expand("linear-gradient(#fff, #fff) padding-box, #09c")
        assertEquals("linear-gradient(#fff, #fff), none", out["background-image"])
        assertEquals("padding-box, border-box", out["background-clip"])
        assertEquals("#09c", out["background-color"])
        // Equal clips: the colour is no layer of its own, as before.
        assertEquals("url(a.png)", BackgroundExpander.expand("url(a.png), #09c")["background-image"])
    }

    @Test
    fun withoutABoxWordThereAreNoLists() {
        assertNull(BackgroundExpander.expand("url(a.png) no-repeat, url(b.png)")["background-clip"])
        assertNull(BackgroundExpander.expand("url(a.png), url(b.png)")["background-origin"])
    }
}
