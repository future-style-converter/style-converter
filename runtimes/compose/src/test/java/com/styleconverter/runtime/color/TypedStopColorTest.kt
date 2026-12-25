package com.styleconverter.runtime.color

// Wave 56, lane L8 U6 — lab()/lch()/oklab()/oklch() stops interpolate the colour the author
// wrote, not its clipped sRGB copy (css-color-4 §13).
//
// Wire: the eight bands of WPT css-images/gradient/gradient-{decreasing,increasing}-hue-lch,
// verbatim from the per-test IR. Expected values: pixels 0, 50, 100, 150 and 199 of each
// 200px band in the frozen Chrome reference picture of the same tests.

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TypedStopColorTest {

    /** The chords of the baked ramp turn a channel leaving the 0..255 clip a few units early (6
     *  at worst here). Starting from clipped stops misses by up to 134. */
    private val SLACK = 7

    private val H0 = """{"srgb":{"r":1,"g":0,"b":0.5031698370440254},"original":{"type":"lch","l":50,"c":150,"h":0}}"""
    private val H80 = """{"srgb":{"r":0.6957805061528027,"g":0.38969469287320746,"b":0},"original":{"type":"lch","l":50,"c":150,"h":80}}"""
    private val H270 = """{"srgb":{"r":0,"g":0.5295569217749966,"b":1},"original":{"type":"lch","l":50,"c":150,"h":270}}"""

    private fun gradient(from: String, to: String, hue: String): BackgroundImageConfig.LinearGradient {
        val wire = """[{"type":"linear-gradient","angle":{"deg":90},"stops":[
            {"color":$from,"position":null},{"color":$to,"position":null}],"interp":"in lch $hue hue"}]"""
        return ColorExtractor.extractColorConfig(listOf("BackgroundImage" to Json.parseToJsonElement(wire)))
            .backgroundImages.single() as BackgroundImageConfig.LinearGradient
    }

    /** The painted 0..255 colour at gradient position [t]: what a Skia ramp shows there. */
    private fun paintedAt(ramp: List<GradientStopResolver.RGBAStop>, t: Double): List<Int> {
        val i = (0 until ramp.size - 1).first { t <= ramp[it + 1].loc }
        val a = ramp[i]; val b = ramp[i + 1]
        val f = (t - a.loc) / (b.loc - a.loc)
        fun ch(x: Double, y: Double) = ((x + (y - x) * f) * 255 + 0.5).toInt()
        return listOf(ch(a.r, b.r), ch(a.g, b.g), ch(a.b, b.b))
    }

    private fun assertBand(from: String, to: String, hue: String, vararg expected: List<Int>) {
        val g = gradient(from, to, hue)
        val ramp = GradientStopResolver.resolvedRamp(g.colorStops, 200f, false, g.interp)
        listOf(0, 50, 100, 150, 199).forEachIndexed { i, px ->
            val got = paintedAt(ramp, (px + 0.5) / 200)
            assertTrue("$hue band, pixel $px: expected ${expected[i]}, got $got",
                got.zip(expected[i]).all { (x, y) -> abs(x - y) <= SLACK })
        }
    }

    private fun c(r: Int, g: Int, b: Int) = listOf(r, g, b)

    @Test
    fun `gradient-decreasing-hue-lch matches the reference pixels`() {
        assertBand(H0, H80, "decreasing", c(255, 0, 131), c(0, 101, 255), c(0, 159, 255), c(0, 154, 0), c(175, 101, 0))
        assertBand(H80, H0, "decreasing", c(178, 99, 0), c(236, 0, 0), c(255, 0, 0), c(255, 0, 54), c(255, 0, 127))
        assertBand(H0, H270, "decreasing", c(255, 0, 129), c(255, 0, 223), c(203, 0, 255), c(0, 93, 255), c(0, 135, 255))
        assertBand(H270, H0, "decreasing", c(0, 136, 255), c(0, 159, 213), c(0, 151, 0), c(217, 61, 0), c(255, 0, 125))
    }

    @Test
    fun `gradient-increasing-hue-lch matches the reference pixels`() {
        assertBand(H0, H80, "increasing", c(255, 0, 128), c(255, 0, 53), c(255, 0, 0), c(235, 9, 0), c(178, 99, 0))
        assertBand(H80, H0, "increasing", c(175, 101, 0), c(0, 155, 0), c(0, 160, 255), c(0, 97, 255), c(255, 0, 131))
        assertBand(H0, H270, "increasing", c(255, 0, 126), c(213, 66, 0), c(0, 152, 0), c(0, 159, 219), c(0, 136, 255))
        assertBand(H270, H0, "increasing", c(0, 135, 255), c(0, 91, 255), c(205, 0, 255), c(255, 0, 221), c(255, 0, 129))
    }

    @Test
    fun `a stop sampled at the unit boundary stays unclipped`() {
        // -50%..150% clips to the unit range at both ends; each boundary colour starts a segment.
        val g = gradient(H0, H270, "increasing")
        val spread = g.colorStops.mapIndexed { i, s -> s.copy(position = -0.5f + 2f * i, declaredPosition = -0.5f + 2f * i) }
        val ramp = GradientStopResolver.resolvedRamp(spread, 200f, false, g.interp)
        // t=0.25 of the unit range is t=0.375 of the authored ramp: hue 101.25, chroma 150.
        val want = GradientColorMath.toSrgb(GradientColorMath.Triple3(50.0, 150.0, 101.25), GradientInterpolation.Space.LCH)
        val got = paintedAt(ramp, 0.25)
        listOf(want.c0, want.c1, want.c2).forEachIndexed { i, w ->
            assertEquals("channel $i", w * 255, got[i].toDouble(), SLACK.toDouble())
        }
    }

    @Test
    fun `a gradient without an interpolation clause never uses the typed components`() {
        val stops = gradient(H0, H80, "increasing").colorStops
        assertNotNull(stops[0].typed)
        assertTrue(GradientStopResolver.fixup(stops, 200f).all { it.comps == null })
    }

    @Test
    fun `only usable lab-family originals are typed`() {
        fun typed(s: String) = TypedStopColor.fromWire(Json.parseToJsonElement(s))
        assertNull(typed("""{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"""))
        assertNull(typed("""{"srgb":{"r":1,"g":0,"b":0},"original":{"type":"hsl","h":0,"s":100,"l":50}}"""))
        assertNull(typed("""{"original":{"type":"lch","l":50,"c":"none","h":0}}"""))
        // 0..100 lightness on an OK space is the pre-wave-48 scale: keep the sRGB value.
        assertNull(typed("""{"original":{"type":"oklch","l":70,"c":0.1,"h":20}}"""))
        assertEquals(TypedStopColor(GradientInterpolation.Space.OKLAB, 0.7, 0.1, -0.2),
            typed("""{"original":{"type":"oklab","l":0.7,"a":0.1,"b":-0.2}}"""))
    }
}
