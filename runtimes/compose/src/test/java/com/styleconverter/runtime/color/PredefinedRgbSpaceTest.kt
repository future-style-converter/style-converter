package com.styleconverter.runtime.color

// Wave 57, lane L13 U1 — a gradient can blend in display-p3, display-p3-linear, a98-rgb,
// prophoto-rgb and rec2020 (css-color-4 §10).
//
// Wire: verbatim converter output for WPT css-images/gradient/gradient-eval-predefined-color-spaces
// and display-p3-linear-gradient. Expected values: pixels of the frozen Chrome reference pictures.

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PredefinedRgbSpaceTest {

    /** The ramp a Skia shader gets for one gradient over a line of [lengthPx]. */
    private fun ramp(wire: String, lengthPx: Float): List<GradientStopResolver.RGBAStop> {
        val g = ColorExtractor.extractColorConfig(listOf("BackgroundImage" to Json.parseToJsonElement(wire)))
            .backgroundImages.single() as BackgroundImageConfig.LinearGradient
        return GradientStopResolver.resolvedRamp(g.colorStops, lengthPx, g.repeating, g.interp)
    }

    /** The painted 0..255 colour at gradient position [t]. */
    private fun painted(ramp: List<GradientStopResolver.RGBAStop>, t: Double): List<Int> {
        val i = (0 until ramp.size - 1).first { t <= ramp[it + 1].loc }
        val a = ramp[i]; val b = ramp[i + 1]
        val f = (t - a.loc) / (b.loc - a.loc)
        fun ch(x: Double, y: Double) = ((x + (y - x) * f) * 255 + 0.5).toInt()
        return listOf(ch(a.r, b.r), ch(a.g, b.g), ch(a.b, b.b))
    }

    private fun assertNear(label: String, want: List<Int>, got: List<Int>, slack: Int) =
        assertTrue("$label: want $want, got $got", want.zip(got).all { (x, y) -> abs(x - y) <= slack })

    @Test
    fun `gradient-eval-predefined-color-spaces paints the six reference swatches`() {
        val swatches = listOf(
            "srgb" to listOf(128, 128, 0), "srgb-linear" to listOf(188, 188, 0),
            "display-p3" to listOf(180, 150, 26), "a98-rgb" to listOf(200, 128, 0),
            "prophoto-rgb" to listOf(196, 169, 5), "rec2020" to listOf(197, 160, 16))
        for ((space, want) in swatches) {
            val wire = """[{"type":"linear-gradient","stops":[
                {"color":{"srgb":{"r":1.0,"g":0.0,"b":0.0},"original":{"type":"color","colorSpace":"srgb","values":[1.0,0.0,0.0]}},"position":null,"positionLength":{"px":-33554400.0}},
                {"color":{"srgb":{"r":0.0,"g":1.0,"b":0.0},"original":{"type":"color","colorSpace":"srgb","values":[0.0,1.0,0.0]}},"position":null,"positionLength":{"px":33554400.0}}],"interp":"in $space"}]"""
            val r = ramp(wire, 50f)
            // The stops lie 33 million px outside a 50px box: one flat colour from edge to edge.
            for (t in listOf(0.0, 0.5, 1.0)) assertNear("$space at $t", want, painted(r, t), 1)
        }
    }

    @Test
    fun `display-p3-linear-gradient follows the reference bar`() {
        val wire = """[{"type":"linear-gradient","angle":{"deg":90},"stops":[
            {"color":{"srgb":{"r":1.0,"g":0.0,"b":0.0},"original":{"r":255,"g":0,"b":0}},"position":null},
            {"color":{"srgb":{"r":0.0,"g":1.0,"b":0.0},"original":{"r":0,"g":255,"b":0}},"position":null}],"interp":"in display-p3-linear"}]"""
        val r = ramp(wire, 480f)
        // Column of the 480px bar → its colour. The sRGB blend is (212,43,0) at column 80.
        val bar = mapOf(80 to listOf(235, 114, 0), 160 to listOf(213, 156, 0), 240 to listOf(187, 188, 0), 280 to listOf(173, 201, 0))
        for ((x, want) in bar) assertNear("column $x", want, painted(r, (x + 0.5) / 480), 3)
    }

    @Test
    fun `every space returns the colour it was given`() {
        val spaces = listOf("display-p3", "display-p3-linear", "a98-rgb", "prophoto-rgb", "rec2020")
        // Black and dark values run through the straight pieces of the curves near zero.
        val colours = listOf(listOf(0.0, 0.0, 0.0), listOf(0.01, 0.002, 0.03), listOf(1.0, 0.5, 0.25), listOf(1.0, 1.0, 1.0))
        for (name in spaces) for ((r, g, b) in colours) {
            val space = GradientInterpolation.parse("in $name").space
            val back = GradientColorMath.toSrgb(
                GradientColorMath.fromSrgb(GradientColorMath.Triple3(r, g, b), space), space, clipped = false)
            assertEquals("$name r", r, back.c0, 1e-6)
            assertEquals("$name g", g, back.c1, 1e-6)
            assertEquals("$name b", b, back.c2, 1e-6)
        }
    }
}
