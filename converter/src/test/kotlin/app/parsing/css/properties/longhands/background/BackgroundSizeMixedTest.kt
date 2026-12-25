package app.parsing.css.properties.longhands.background

// Wave 57 (L14 U7): `background-size` pairs whose axes differ in kind. `auto 50%` dropped its
// layer, and `100px 50%` wrote the percentage as `{"original":…}`, which no runtime reads for a
// size axis. No new key: a bare number, a px object, or nothing for `auto`.

import app.irmodels.properties.background.BackgroundSizeProperty
import app.irmodels.properties.background.BackgroundSizeSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackgroundSizeMixedTest {

    /** Every layer of [css] as the wire carries it; null when the declaration drops. */
    private fun wire(css: String): List<String>? =
        (BackgroundSizePropertyParser.parse(css) as BackgroundSizeProperty?)?.sizes
            ?.map { Json.encodeToString(BackgroundSizeSerializer, it) }

    @Test
    fun `each axis is written in its own kind`() {
        assertEquals(listOf("""{"h":50.0}"""), wire("auto 50%"))
        assertEquals(listOf("""{"h":{"px":40.0}}"""), wire("auto 40px"))
        assertEquals(listOf("""{"w":{"px":100.0},"h":50.0}"""), wire("100px 50%"))
        assertEquals(listOf("""{"w":50.0,"h":{"px":40.0}}"""), wire("50% 40px"))
        assertEquals(listOf("\"auto\""), wire("auto auto"))
    }

    @Test
    fun `a layer keeps its place in the list`() {
        // The dropped first layer used to hand its image the second layer's size.
        assertEquals(listOf("""{"h":50.0}""", "\"cover\""), wire("auto 50%, cover"))
    }

    @Test
    fun `the other forms are written as before`() {
        assertEquals(listOf("""{"w":100.0}"""), wire("100% auto"))
        assertEquals(listOf("""{"w":100.0,"h":75.0}"""), wire("100% 75%"))
        assertEquals(listOf("""{"w":{"px":10.0},"h":{"px":20.0}}"""), wire("10px 20px"))
        assertNull(wire("auto foo"))
    }

    @Test
    fun `a mixed pair survives a round trip`() {
        for (css in listOf("auto 50%", "auto 40px", "100px 50%", "50% 40px")) {
            val size = (BackgroundSizePropertyParser.parse(css) as BackgroundSizeProperty).sizes.single()
            val text = Json.encodeToString(BackgroundSizeSerializer, size)
            assertEquals(size, Json.decodeFromString(BackgroundSizeSerializer, text), css)
        }
    }
}
