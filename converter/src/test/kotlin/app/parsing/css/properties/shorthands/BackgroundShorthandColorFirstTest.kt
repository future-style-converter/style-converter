package app.parsing.css.properties.shorthands

// Wave 56, lane L8 U5: a `background` value that STARTS like a colour but has more components,
// and position keyword pairs written vertical-first. The two real values are the declarations
// of WPT css-backgrounds/background-334 and background-attachment-350.

import app.irmodels.IRPropertySerializer
import app.parsing.css.properties.longhands.background.BackgroundPositionPropertyParser
import app.parsing.css.properties.longhands.background.BackgroundSizePropertyParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class BackgroundShorthandColorFirstTest {

    @Test
    fun `background-334 keeps its image, position, size and repeat behind the hex colour`() {
        val url = "url(data:image/png,%89%50%4e%47)" // shape of the inlined 60x60-green.png
        assertEquals(
            mapOf(
                "background-image" to url,
                "background-position" to "top left",
                "background-size" to "100% auto",
                "background-repeat" to "no-repeat",
                "background-color" to "#CCC"
            ),
            BackgroundExpander.expand("#CCC $url top left / 100% auto no-repeat")
        )
    }

    @Test
    fun `a colour function followed by an image is split too`() {
        assertEquals(
            mapOf("background-image" to "url(a.png)", "background-color" to "rgb(1, 2, 3)"),
            BackgroundExpander.expand("rgb(1, 2, 3) url(a.png)")
        )
    }

    @Test
    fun `spaces, commas and slashes inside one colour function do not split it`() {
        listOf("rgb( 0 0 0 / 50% )", "color-mix(in srgb, red, blue)", "#CCC").forEach {
            assertEquals(mapOf("background-color" to it), BackgroundExpander.expand(it), it)
        }
    }

    @Test
    fun `the background shorthand route names the axes the same way`() {
        // `background` hands `background-position` to its own parser, not to the expander.
        fun wire(css: String) = Json.encodeToJsonElement(
            IRPropertySerializer, BackgroundPositionPropertyParser.parse(css)!!
        ).jsonObject["data"].toString()
        assertEquals("""[{"type":"two-value","x":{"type":"left"},"y":{"type":"top"}}]""", wire("top left"))
        assertEquals(wire("right bottom"), wire("bottom right"))
        assertEquals(wire("left center"), wire("center left"))
    }

    @Test
    fun `a percent width with an auto height reads as the one-value form`() {
        fun wire(css: String) = Json.encodeToJsonElement(
            IRPropertySerializer, BackgroundSizePropertyParser.parse(css)!!
        ).jsonObject["data"].toString()
        assertEquals("""[{"w":100.0}]""", wire("100% auto"))   // background-334
        assertEquals(wire("100%"), wire("100% auto"))
        assertEquals("""[{"w":50.0,"h":25.0}]""", wire("50% 25%"))
        assertEquals("""[{"w":{"px":20.0}}]""", wire("20px"))
    }

    private fun xy(css: String): Pair<String?, String?> = BackgroundPositionExpander.expand(css)
        .let { it["background-position-x"] to it["background-position-y"] }

    @Test
    fun `vertical-first keyword pairs land on the right axis`() {
        assertEquals("right" to "bottom", xy("bottom right"))  // background-attachment-350
        assertEquals("left" to "top", xy("top left"))          // background-334
        assertEquals("center" to "top", xy("top center"))
        assertEquals("left" to "center", xy("center left"))
        assertEquals("right 10px" to "bottom 20px", xy("bottom 20px right 10px"))
    }

    @Test
    fun `horizontal-first pairs and pairs with a length keep their order`() {
        assertEquals("right" to "bottom", xy("right bottom"))
        assertEquals("center" to "bottom", xy("center bottom"))
        assertEquals("center" to "center", xy("center center"))
        assertEquals("10px" to "bottom", xy("10px bottom"))
        assertEquals("right 10px" to "bottom 20px", xy("right 10px bottom 20px"))
        // Invalid CSS (a length fixes the order): untouched, so the longhand still rejects it.
        assertEquals("bottom" to "10px", xy("bottom 10px"))
    }
}
