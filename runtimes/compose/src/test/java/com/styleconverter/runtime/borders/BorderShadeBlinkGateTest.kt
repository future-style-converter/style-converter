package com.styleconverter.runtime.borders

// The two shades of groove / ridge / inset / outset, pinned with the SAME table on both
// natives (Swift: BordersTests.testBorderShadesOfChrome). Every row was read from a border
// drawn by Chrome 155 (wave 58, lane L28, A3.15).
//
// The table this replaces held an older rule of the same browser: the light edge was the
// declared colour, and a dark one was lifted when the contrast to its own dark edge fell
// under 1.75. Rows of it that differ now: black (0/84, was the pair of a dark and a lifted
// edge, is 84/168), rgb(26,26,26), rgb(84,84,84), rgb(118,118,118), rgb(0,128,0), crimson
// and rgb(239,100,50), whose light edges are all lighter than the colour.
//
// Proven able to fail: `if (lighten) base` in shade() breaks every row but white-ish ones.

import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.borders.sides.BlinkBorderShade
import com.styleconverter.runtime.borders.sides.BorderSideApplier
import org.junit.Assert.assertEquals
import org.junit.Test

class BorderShadeBlinkGateTest {

    private data class Row(val base: Triple<Int, Int, Int>, val dark: Triple<Int, Int, Int>, val light: Triple<Int, Int, Int>)

    private val chrome = listOf(
        Row(Triple(0, 0, 0), Triple(84, 84, 84), Triple(168, 168, 168)),
        Row(Triple(26, 26, 26), Triple(110, 110, 110), Triple(194, 194, 194)),
        Row(Triple(32, 32, 32), Triple(116, 116, 116), Triple(200, 200, 200)),
        Row(Triple(33, 33, 33), Triple(0, 0, 0), Triple(117, 117, 117)),
        Row(Triple(51, 51, 51), Triple(0, 0, 0), Triple(135, 135, 135)),
        Row(Triple(84, 84, 84), Triple(0, 0, 0), Triple(168, 168, 168)),
        Row(Triple(118, 118, 118), Triple(33, 33, 33), Triple(202, 202, 202)),
        Row(Triple(128, 128, 128), Triple(44, 44, 44), Triple(212, 212, 212)),
        Row(Triple(235, 235, 235), Triple(151, 151, 151), Triple(255, 255, 255)),
        Row(Triple(236, 236, 236), Triple(152, 152, 152), Triple(236, 236, 236)),
        Row(Triple(239, 239, 239), Triple(155, 155, 155), Triple(239, 239, 239)),
        Row(Triple(0, 128, 0), Triple(0, 44, 0), Triple(0, 212, 0)),
        Row(Triple(26, 26, 128), Triple(8, 8, 44), Triple(43, 43, 212)),
        Row(Triple(220, 20, 60), Triple(136, 12, 37), Triple(255, 23, 69)),
        Row(Triple(239, 100, 50), Triple(155, 65, 32), Triple(255, 107, 53)),
        Row(Triple(255, 0, 0), Triple(171, 0, 0), Triple(255, 0, 0)),
        Row(Triple(52, 152, 219), Triple(32, 93, 135), Triple(60, 177, 255)),
        Row(Triple(0, 0, 255), Triple(0, 0, 171), Triple(0, 0, 255))
    )

    private fun assertShade(row: Row, lighten: Boolean) {
        val (r, g, b) = row.base
        val got = BorderSideApplier.shade(Color(r, g, b, 102), lighten)
        val want = if (lighten) row.light else row.dark
        // Chrome cuts channels off, a Compose Color rounds them: one step apart at most.
        val label = "${row.base} ${if (lighten) "light" else "dark"}"
        assertEquals(label, want.first.toFloat(), got.red * 255f, 1.01f)
        assertEquals(label, want.second.toFloat(), got.green * 255f, 1.01f)
        assertEquals(label, want.third.toFloat(), got.blue * 255f, 1.01f)
        assertEquals("alpha of $label", 0.4f, got.alpha, 0.001f)
    }

    @Test
    fun `dark edges are the ones Chrome paints`() = chrome.forEach { assertShade(it, lighten = false) }

    @Test
    fun `light edges are the ones Chrome paints`() = chrome.forEach { assertShade(it, lighten = true) }

    @Test
    fun `pack8 is Compose's round-half-up channel store`() {
        // 0.2137 · 255 = 54.49 -> 54; 0.5 · 255 = 127.5 -> 128 (half UP on both natives).
        assertEquals(54.0 / 255.0, BlinkBorderShade.pack8(0.2137f), 1e-12)
        assertEquals(128.0 / 255.0, BlinkBorderShade.pack8(0.5f), 1e-12)
    }

    @Test
    fun `relative luminance has its knee at 0_04045`() {
        assertEquals(1.0, BlinkBorderShade.relativeLuminance(1.0, 1.0, 1.0), 1e-6)
        assertEquals(0.04 / 12.92, BlinkBorderShade.relativeLuminance(0.04, 0.04, 0.04), 1e-9)
        assertEquals(Math.pow((0.05 + 0.055) / 1.055, 2.4), BlinkBorderShade.relativeLuminance(0.05, 0.05, 0.05), 1e-9)
    }
}
