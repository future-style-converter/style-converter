package com.styleconverter.runtime.typography

import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The two last rows of css-text-decor/text-decoration-color, in the converter's own words. TWIN: GlyphInkTests.swift. */
class GlyphInkTest {

    private fun generic(vararg declarations: Pair<String, String>) = declarations.map { (name, value) ->
        IRProperty("Generic", Json.parseToJsonElement("""{"propertyName":"$name","rawValue":"$value","_unmapped":true}"""))
    }

    @Test
    fun `transparent letters with a black outline`() {
        val ink = GlyphInk.of(generic(
            "-webkit-text-fill-color" to "transparent", "-webkit-text-stroke-width" to "1px", "-webkit-text-stroke-color" to "black"), 16f)!!
        assertEquals(0f, ink.fill!!.alpha, 0f)
        assertEquals(1f, ink.strokePx, 0f)
        assertEquals(Color.Black, ink.stroke)
    }

    @Test
    fun `the underline of outlined letters has the colour of the outline`() {
        val ink = GlyphInk.of(generic("-webkit-text-stroke-width" to "thin", "-webkit-text-stroke-color" to "LinkText"), 48f)!!
        assertNull(ink.fill)
        assertEquals(1f, ink.strokePx, 0f)
        // Chrome 155: rgb(0 0 238) under black letters.
        assertEquals(Color(0f, 0f, 238f / 255), ink.lineColor(Color.Black))
        // Without an outline it is the fill's, else the text's.
        assertEquals(Color.Red, GlyphInk(Color.Red, 0f, Color.Blue).lineColor(Color.Black))
        assertEquals(Color.Black, GlyphInk(null, 0f, Color.Blue).lineColor(Color.Black))
    }

    @Test
    fun `the width keywords are parts of the font size`() {
        fun px(width: String, size: Float) = GlyphInk.of(generic("-webkit-text-stroke-width" to width), size)!!.strokePx
        // getComputedStyle in Chrome 155.
        assertEquals(0.333333f, px("thin", 16f), 1e-4f)
        assertEquals(1f, px("medium", 16f), 1e-4f)
        assertEquals(1.66667f, px("thick", 16f), 1e-4f)
        assertEquals(3.2f, px(".1em", 32f), 1e-5f)
    }

    @Test
    fun `the shorthand names both in either order`() {
        val ink = GlyphInk(null, 2f, Color(1f, 0f, 0f))
        assertEquals(ink, GlyphInk.of(generic("-webkit-text-stroke" to "2px red"), 16f))
        assertEquals(ink, GlyphInk.of(generic("-webkit-text-stroke" to "rgb(255, 0, 0) 2px"), 16f))
    }

    @Test
    fun `other untyped declarations say nothing`() {
        assertNull(GlyphInk.of(generic("-webkit-text-decoration" to "dotted red underline"), 16f))
        assertNull(GlyphInk.of(emptyList(), 16f))
    }
}
