package app.parsing.css.properties.longhands.background

import app.irmodels.properties.background.BackgroundImageProperty
import app.irmodels.properties.background.BackgroundImageProperty.BackgroundImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * css-color-4 §13: a gradient without an `in <space>` clause blends in Oklab once a stop is
 * written in a modern colour syntax, in sRGB (no `interp` key) otherwise. The declarations are
 * the WPT css-images pages', byte for byte.
 */
class GradientDefaultSpaceTest {

    /** The blend space the converter writes for one gradient declaration. */
    private fun interpOf(css: String): String? {
        val image = (BackgroundImagePropertyParser.parse(css) as BackgroundImageProperty).images.single()
        return when (image) {
            is BackgroundImage.LinearGradient -> image.interp
            is BackgroundImage.RadialGradient -> image.interp
            is BackgroundImage.ConicGradient -> image.interp
            else -> error("not a gradient: $image")
        }
    }

    @Test
    fun `a color() stop makes the default space oklab`() {
        // gradient/css-color-4-colors-default-to-oklab-gradient.html
        assertEquals("in oklab", interpOf("linear-gradient(to right, rgb(255, 0, 0), color(srgb 0 1 0))"))
    }

    @Test
    fun `an rgb() stop holding none makes the default space oklab`() {
        // gradient/gradient-analogous-missing-components-004.html, .test3 and .test4
        assertEquals("in oklab", interpOf("linear-gradient(to right, rgb(none 255 0), rgb(255 none 0) )"))
        assertEquals("in oklab", interpOf("linear-gradient(to right, rgb(none 255 0), rgb(255, 0, 0) )"))
    }

    @Test
    fun `every gradient flavour and every modern function takes the default`() {
        assertEquals("in oklab", interpOf("radial-gradient(circle, red, oklch(0.7 0.15 180))"))
        assertEquals("in oklab", interpOf("conic-gradient(from 45deg, lab(50% 25 -25), blue)"))
        assertEquals("in oklab", interpOf("linear-gradient(red, rgb(from blue r g b))"))
    }

    @Test
    fun `an authored clause always wins`() {
        // gradient/gradient-analogous-missing-components-001.html, .test3
        assertEquals("in srgb", interpOf("linear-gradient(90deg in srgb, hsl(60deg none 50%), yellow)"))
        assertEquals("in oklch", interpOf("linear-gradient(to right in oklch, red, transparent, blue)"))
    }

    @Test
    fun `legacy colours keep the key absent in both spellings`() {
        // The space-separated form of rgb() is still a legacy colour (css-color-4 §4.1 note).
        assertNull(interpOf("linear-gradient(to right, rgb(0 255 0), rgb(255 0 0 / 50%))"))
        assertNull(interpOf("linear-gradient(red, #00f 30%, hwb(120 0% 0%), hsl(20deg, 100%, 50%))"))
        // Not knowable here, so the historical blend stays.
        assertNull(interpOf("linear-gradient(currentcolor, transparent)"))
    }
}
