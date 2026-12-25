package app.parsing.css.properties.longhands.background

import app.irmodels.IRColor.ColorRepresentation
import app.irmodels.properties.background.BackgroundImageProperty
import app.irmodels.properties.background.BackgroundImageProperty.BackgroundImage
import app.irmodels.properties.background.BackgroundImageProperty.ColorStop
import app.parsing.css.properties.primitiveParsers.ColorParser
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `none` in gradient stops (css-color-4 §13.2). The first tests are the bars of WPT css-images
 * gradient/gradient-none-interpolation.html, each against what its reference page writes out.
 */
class GradientMissingComponentsTest {

    /** The stops one declaration puts on the wire. */
    private fun stops(css: String): List<ColorStop> {
        val image = (BackgroundImagePropertyParser.parse(css) as BackgroundImageProperty).images.single()
        return when (image) {
            is BackgroundImage.LinearGradient -> image.colorStops
            is BackgroundImage.RadialGradient -> image.colorStops
            is BackgroundImage.ConicGradient -> image.colorStops
            else -> error("not a gradient: $image")
        }
    }

    /** Red, green, blue rounded to 1/1000 and the position, for a readable comparison. */
    private fun row(s: ColorStop): List<Double?> {
        val c = s.color.srgb!!
        return listOf(c.r, c.g, c.b).map { Math.round(it * 1000) / 1000.0 } + s.position?.value
    }

    /** The bar of the test page paints like the bar of the reference page. */
    private fun assertSameBar(reference: String, test: String) =
        assertEquals(stops(reference).map(::row), stops(test).map(::row))

    @Test
    fun `a middle none splits into one colour per neighbour`() = assertSameBar(   // #basic
        "linear-gradient(to right in srgb, color(srgb 0.5 0 0), color(srgb 0.5 0.5 0.5) 50%, color(srgb 1 0.5 0.5) 50%, color(srgb 1 1 1))",
        "linear-gradient(to right in srgb, color(srgb 0.5 0 0), color(srgb none 0.5 0.5), color(srgb 1 1 1))",
    )

    @Test
    fun `two missing neighbours give zero`() {
        assertSameBar(                                                            // #multipleNone
            "linear-gradient(to right in srgb, color(srgb 0 0 0), color(srgb 0.0 0.5 0.5) 50%, color(srgb 1 0.5 0.5) 50%, color(srgb 1 1 1))",
            "linear-gradient(to right in srgb, color(srgb none 0 0), color(srgb none 0.5 0.5), color(srgb 1 1 1))",
        )
        assertSameBar(                                                            // #allNone
            "linear-gradient(to right in srgb, color(srgb 0 0 0), color(srgb 0 1 1))",
            "linear-gradient(to right in srgb, color(srgb none 0 0), color(srgb none 1 1))",
        )
    }

    @Test
    fun `a missing hue comes from both sides`() {
        // The runtimes read the typed oklch() numbers, so those are compared, not only sRGB.
        val got = stops("linear-gradient(to right in oklch, oklch(0.2 0.1 90), oklch(0.8 0.4 none), oklch(0.3 0.2 180))") // #noneHue
        assertEquals(
            listOf(
                ColorRepresentation.OKLCH(0.2, 0.1, 90.0), ColorRepresentation.OKLCH(0.8, 0.4, 90.0),
                ColorRepresentation.OKLCH(0.8, 0.4, 180.0), ColorRepresentation.OKLCH(0.3, 0.2, 180.0),
            ),
            got.map { it.color.representation },
        )
        assertEquals(listOf(null, 50.0, 50.0, null), got.map { it.position?.value })
        assertSameBar(                                                            // #noneHueLonger
            "linear-gradient(to right in oklch longer hue, oklch(0.2 0.1 90), oklch(0.5 0.3 90) 50%, oklch(0.5 0.3 180) 50%, oklch(0.8 0.4 180))",
            "linear-gradient(to right in oklch longer hue, oklch(0.2 0.1 90), oklch(0.5 0.3 none), oklch(0.8 0.4 180))",
        )
    }

    @Test
    fun `an end stop borrows from its only neighbour`() = assertSameBar(         // #srgb-mixing-with-named-color
        "linear-gradient(90deg in srgb, yellow, yellow)",
        "linear-gradient(90deg in srgb, rgb(none 255 none), yellow)",
    )

    @Test
    fun `a none without a counterpart in the blend space stays zero`() {
        // gradient-analogous-missing-components-001.html: hsl saturation has no place in sRGB.
        val one = stops("linear-gradient(90deg in srgb, hsl(60deg none 50%), yellow)")
        assertEquals(ColorRepresentation.HSL(60.0, 0.0, 50.0), one[0].color.representation)
        // …-004.html .test3: red, green and blue have none in Oklab, the default space here.
        val four = stops("linear-gradient(to right, rgb(none 255 0), rgb(255 none 0) )")
        assertEquals(ColorRepresentation.RGB(0, 255, 0), four[0].color.representation)
        assertNull(four[0].position)
    }

    @Test
    fun `the neighbour may be written in another syntax`() {
        // css-color-4's own numbers for red in oklch: 0.628 0.2577 29.23.
        val hue = stops("linear-gradient(in oklch, red, oklch(0.8 0.4 none))")[1].color.representation
        assertTrue(abs((hue as ColorRepresentation.OKLCH).h - 29.23) < 0.01, "hue of red: ${hue.h}")
        // A grey neighbour has no hue to give (§13.2: powerless after a conversion).
        val grey = stops("linear-gradient(in oklch, white, oklch(0.8 0.4 none))")[1].color.representation
        assertEquals(0.0, (grey as ColorRepresentation.OKLCH).h)
        // A missing hsl hue stays missing on the way into oklch.
        val carried = stops("linear-gradient(in oklch, oklch(0.5 0.2 200), hsl(none 100% 50%))")[1].color.representation
        assertEquals(200.0, (carried as ColorRepresentation.OKLCH).h)
    }

    @Test
    fun `every conversion comes back to the colour it left`() {
        // SrgbToGradientSpace against ColorConversion's opposite direction, on a colour whose
        // three channels all differ.
        val c = ColorParser.parse("rgb(200 90 30)")!!.srgb!!
        for (space in listOf("hsl", "hwb", "lab", "lch", "oklab", "oklch", "srgb-linear")) {
            val v = SrgbToGradientSpace.convert(c, space)!!.map { java.math.BigDecimal(it!!).toPlainString() }
            val text = when (space) {
                "hsl", "hwb" -> "$space(${v[0]} ${v[1]}% ${v[2]}%)"
                "srgb-linear" -> "color($space ${v[0]} ${v[1]} ${v[2]})"
                else -> "$space(${v[0]} ${v[1]} ${v[2]})"
            }
            val back = ColorParser.parse(text)!!.srgb!!
            for ((x, y) in listOf(c.r to back.r, c.g to back.g, c.b to back.b))
                assertTrue(abs(x - y) < 0.002, "$space: $x came back as $y")
        }
    }

    @Test
    fun `positions follow the fixup of the stop list`() {
        // Five stops, one placed behind an earlier one: 0, 60, 60 (moved up), 80, 100. The last
        // but one splits, and both halves carry the 80 it would have had.
        val got = stops("linear-gradient(in srgb, color(srgb 1 0 0), blue 60%, blue 20%, color(srgb none 0 0), color(srgb 1 0 1))")
        assertEquals(listOf(null, 60.0, 20.0, 80.0, 80.0, null), got.map { it.position?.value })
        // Between lengths the place is unknown here: one stop, `none` as 0, still automatic.
        val px = stops("linear-gradient(in srgb, color(srgb 1 0 0) 10px, color(srgb none 1 0), color(srgb 0.5 0 1) 40px)")
        assertEquals(3, px.size)
        assertEquals(listOf(0.0, 1.0, 0.0, null), row(px[1]))
        // An authored length is copied to both halves.
        val at = stops("linear-gradient(in srgb, color(srgb 1 0 0), color(srgb none 1 0) 10px, color(srgb 0.5 0 1))")
        assertEquals(listOf(10.0, 10.0), at.subList(1, 3).map { it.positionLength?.pixels })
    }

    @Test
    fun `a none that cannot be borrowed is logged`() {
        /** The converter's "read as 0" lines for one declaration. */
        fun log(css: String): List<String> {
            val before = System.out
            val caught = java.io.ByteArrayOutputStream()
            System.setOut(java.io.PrintStream(caught, true, "UTF-8"))
            try { stops(css) } finally { System.setOut(before) }
            return caught.toString("UTF-8").lines().filter { "'none' read as 0" in it }
        }
        // The neighbour is sRGB and the blend space has no formula in SrgbToGradientSpace.
        assertTrue("'red' has no value in display-p3" in log("linear-gradient(in display-p3, color(display-p3 none 0 0), red)").single())
        assertTrue("'white' has no value in xyz-d65" in log("linear-gradient(in xyz, color(xyz none 0.2 0.2), white)").single())
        // The stop itself is the one without a value there.
        assertTrue("the colour has no value in display-p3" in log("linear-gradient(in display-p3, rgb(none 0 0), color(display-p3 1 0 0))").single())
        // A blend hint between the stops, which the stop list does not model.
        assertTrue("'30%' in the same gradient" in log("linear-gradient(in srgb, rgb(none 0 0), 30%, red)").single())
        // Borrowed, or 0 by the rule itself: nothing to report.
        assertEquals(emptyList(), log("linear-gradient(in srgb, rgb(none 0 0), red)"))
        assertEquals(emptyList(), log("linear-gradient(in srgb, hsl(60deg none 50%), yellow)"))
        // 0 by the rule itself, so the hint beside it costs nothing either...
        assertEquals(emptyList(), log("linear-gradient(in srgb, hsl(60deg none 50%), 30%, yellow)"))
        // ...and the stop that does lose something is the one that is named.
        assertTrue("stop 'rgb(none 0 0)'" in log("linear-gradient(in srgb, hsl(60deg none 50%), 30%, rgb(none 0 0))").single())
    }

    @Test
    fun `color() accepts none outside a gradient`() {
        val c = ColorParser.parse("color(srgb none 0.5 0.5 / 0.5)")!!
        assertEquals(listOf(0.0, 0.5, 0.5, 0.5), c.srgb!!.let { listOf(it.r, it.g, it.b, it.a) })
    }
}
