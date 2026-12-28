package app.parsing.css.properties.shorthands

import app.parsing.css.properties.longhands.background.BackgroundPositionPropertyParser
import app.irmodels.properties.background.BackgroundPositionProperty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Wave 60: every layer of a background has its own entry in the lists (css-backgrounds-3 §2.1). */
class BackgroundLayerListsTest {

    @Test
    fun aLayerThatSaysNothingHasTheInitialValue() {
        val out = BackgroundExpander.expand("url(a) no-repeat 10px 10px, linear-gradient(red, blue)")
        assertEquals("10px 10px, 0% 0%", out["background-position"])
        assertEquals("no-repeat, repeat", out["background-repeat"])
        assertNull(out["background-size"])
        assertNull(out["background-attachment"])
    }

    @Test
    fun theSecondLayerKeepsItsOwnPlaceAndAttachment() {
        val out = BackgroundExpander.expand("linear-gradient(red, blue), url(b.png) fixed center/cover")
        assertEquals("0% 0%, center", out["background-position"])
        assertEquals("auto, cover", out["background-size"])
        assertEquals("scroll, fixed", out["background-attachment"])
    }

    @Test
    fun oneImageKeepsWhatItWrote() {
        val colourBelow = BackgroundExpander.expand("url(a) no-repeat 10px 10px, #fff")
        assertEquals("10px 10px", colourBelow["background-position"])
        assertEquals("no-repeat", colourBelow["background-repeat"])
        val one = BackgroundExpander.expand("url(a) no-repeat 10px 10px")
        assertEquals(mapOf("background-image" to "url(a)", "background-position" to "10px 10px",
            "background-repeat" to "no-repeat"), one)
        assertNull(BackgroundExpander.expand("url(a), url(b)")["background-position"])
    }

    @Test
    fun aColourWithAClipOfItsOwnIsALayerOfTheLists() {
        val out = BackgroundExpander.expand("linear-gradient(red, blue) 5px 5px padding-box, #09c")
        assertEquals("linear-gradient(red, blue), none", out["background-image"])
        assertEquals("5px 5px, 0% 0%", out["background-position"])
        assertEquals("padding-box, border-box", out["background-clip"])
    }

    /** The usual checkers: four gradients, each with its place. */
    @Test
    fun theLonghandListGoesOnWhole() {
        val list = "0 0, 0 10px, 10px -10px, -10px 0"
        assertEquals(mapOf("background-position" to list), BackgroundPositionExpander.expand(list))
        val parsed = BackgroundPositionPropertyParser.parse(list) as BackgroundPositionProperty
        assertEquals(4, parsed.positions.size)
        // One place for all layers stays the two axes.
        assertEquals(mapOf("background-position-x" to "0", "background-position-y" to "5px"),
            BackgroundPositionExpander.expand("0 5px, 0 5px"))
    }
}
