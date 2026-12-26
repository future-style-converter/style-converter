package com.styleconverter.runtime.borders

// The palette of the 3D border styles, pinned with the SAME table as the Swift
// twin (BordersTests.testBlinkBorderPalette). Wave 58 (lane L7, U5) replaced the
// former table, a port of an older Chromium (contrast gate 1.75): the corpus
// references show the new palette. The rows are pixels of Chrome 155: a 5 px
// `outset` border of each colour, top edge (light) and bottom edge (dark).

import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.borders.sides.BlinkBorderShade
import com.styleconverter.runtime.borders.sides.BorderSideApplier
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BorderShadeBlinkGateTest {

    private fun rgb(r: Int, g: Int, b: Int) = Color(r / 255f, g / 255f, b / 255f)
    private fun channels(c: Color) = listOf(c.red, c.green, c.blue).map { (it * 255).roundToInt() }

    /** colour, light edge, dark edge — measured. */
    private val measured = listOf(
        // css-values/calc-height-table-1: the reference's two greys around `<table border>`.
        Triple(rgb(0, 0, 0), listOf(168, 168, 168), listOf(84, 84, 84)),
        Triple(rgb(40, 0, 0), listOf(208, 0, 0), listOf(124, 0, 0)),
        Triple(rgb(10, 20, 5), listOf(94, 188, 47), listOf(52, 104, 26)),
        Triple(rgb(54, 54, 54), listOf(138, 138, 138), listOf(0, 0, 0)),
        Triple(rgb(25, 25, 128), listOf(41, 41, 212), listOf(8, 8, 44)),
        // css-color/border-color-currentcolor: the reference's two greens.
        Triple(rgb(0, 128, 0), listOf(0, 212, 0), listOf(0, 44, 0)),
        // css-images/gradient/gradient-hue-direction (#eee): the light edge stays.
        Triple(rgb(238, 238, 238), listOf(238, 238, 238), listOf(154, 154, 154)),
        Triple(rgb(255, 0, 0), listOf(255, 0, 0), listOf(171, 0, 0)),
    )

    @Test
    fun `both edges are Chrome's`() {
        for ((colour, light, dark) in measured) {
            val got = channels(BorderSideApplier.shade(colour, lighten = true)) to
                channels(BorderSideApplier.shade(colour, lighten = false))
            // One step of 255: Blink truncates where Compose rounds.
            for ((g, w) in got.first.zip(light) + got.second.zip(dark))
                assertTrue("${channels(colour)}: $got", kotlin.math.abs(g - w) <= 1)
        }
    }

    @Test
    fun `the limits are the luminances of grey 32 and grey 235`() {
        // 32 is still lifted on both edges, 33 darkens to black.
        assertEquals(116, channels(BorderSideApplier.shade(rgb(32, 32, 32), lighten = false)).first())
        assertEquals(0, channels(BorderSideApplier.shade(rgb(33, 33, 33), lighten = false)).first())
        // 235 still gets a lighter edge, 236 keeps its own.
        assertEquals(255, channels(BorderSideApplier.shade(rgb(235, 235, 235), lighten = true)).first())
        assertEquals(236, channels(BorderSideApplier.shade(rgb(236, 236, 236), lighten = true)).first())
    }

    @Test
    fun `alpha is carried over`() {
        assertEquals(0.4f, BorderSideApplier.shade(Color(0.3f, 0.1f, 0.2f, 0.4f), lighten = true).alpha, 0.01f)
        assertEquals(0.4f, BorderSideApplier.shade(Color(0f, 0f, 0f, 0.4f), lighten = false).alpha, 0.01f)
    }

    @Test
    fun `relative luminance follows color_utils`() {
        assertEquals(1.0, BlinkBorderShade.relativeLuminance(1.0, 1.0, 1.0), 1e-6)
        assertEquals(0.0, BlinkBorderShade.relativeLuminance(0.0, 0.0, 0.0), 0.0)
        // The 0.04045 knee: the linear branch below it, the power branch above.
        assertEquals(0.04 / 12.92, BlinkBorderShade.relativeLuminance(0.04, 0.04, 0.04), 1e-9)
        assertEquals(Math.pow((0.05 + 0.055) / 1.055, 2.4), BlinkBorderShade.relativeLuminance(0.05, 0.05, 0.05), 1e-9)
    }
}
