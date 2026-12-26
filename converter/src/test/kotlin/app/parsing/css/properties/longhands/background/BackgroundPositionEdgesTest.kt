package app.parsing.css.properties.longhands.background

// Wave 59 (L9 U1): a position counted from the right or bottom edge. `right 10px top` (three or
// four values, css-backgrounds-3 §2.6) dropped the whole declaration, so the image stood top left.

import app.irmodels.IRPropertySerializer
import app.parsing.css.properties.shorthands.BackgroundExpander
import app.parsing.css.properties.shorthands.BackgroundPositionExpander
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class BackgroundPositionEdgesTest {

    private fun shorthand(css: String) = Json.encodeToJsonElement(
        IRPropertySerializer, BackgroundPositionPropertyParser.parse(css)!!
    ).jsonObject["data"].toString()

    private fun horizontal(css: String) = Json.encodeToJsonElement(
        IRPropertySerializer, BackgroundPositionXPropertyParser.parse(css)!!
    ).jsonObject["data"].toString()

    @Test
    fun `three and four values name an edge and a distance from it`() {
        assertEquals(mapOf("background-position-x" to "right 10px", "background-position-y" to "top"),
            BackgroundPositionExpander.expand("right 10px top"))
        assertEquals(mapOf("background-position-x" to "right 10px", "background-position-y" to "bottom 5px"),
            BackgroundPositionExpander.expand("bottom 5px right 10px"))
        assertEquals(mapOf("background-position-x" to "center", "background-position-y" to "bottom 5px"),
            BackgroundPositionExpander.expand("center bottom 5px"))
    }

    @Test
    fun `the far edge is written with its distance and every other form as before`() {
        val far = """{"type":"edge-offset","edge":"RIGHT","offset":{"px":10.0}}"""
        assertEquals(far, horizontal("right 10px"))
        assertEquals(far, horizontal("calc(100% - 10px)"))
        assertEquals(horizontal("90%"), horizontal("right 10%"))
        assertEquals(horizontal("10px"), horizontal("left 10px"))
    }

    @Test
    fun `the background shorthand uses the same words`() {
        assertEquals(
            """[{"type":"two-value","x":{"type":"edge-offset","edge":"RIGHT","offset":{"px":10.0}},"y":{"type":"top"}}]""",
            shorthand("right 10px top")
        )
    }

    @Test
    fun `one length leaves the other axis centred`() {
        // css-backgrounds-3 §2.6: "If only one value is specified, the second value is assumed to be center."
        assertEquals(mapOf("background-position-x" to "30px", "background-position-y" to "center"),
            BackgroundPositionExpander.expand("30px"))
    }

    @Test
    fun `a layer that names no repeat or size keeps the initial one, and the colour stays`() {
        val out = BackgroundExpander.expand("url(a.png) right 10px top no-repeat, url(b.png) #eee")
        assertEquals("no-repeat, repeat", out["background-repeat"])
        assertEquals("#eee", out["background-color"])
    }
}
