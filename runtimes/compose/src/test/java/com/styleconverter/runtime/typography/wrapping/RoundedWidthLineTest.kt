package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 — a line of text that only its box's whole-pixel width made too long
 * ([RoundedWidthLine]). The two components are the wave57-probe per-test IR,
 * verbatim but for the second one's slot; both wrapped on Android and stand on
 * one line in Chrome.
 */
class RoundedWidthLineTest {

    /** Decode + slot-compose as the harness does; the first root. */
    private fun root(componentsJson: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).first()

    private fun fits(c: IRComponent, wrap: Int, advance: Float) =
        RoundedWidthLine.fits(c.properties, c._text!!, wrap, density = 1f) { advance }

    @Test
    fun `Filler Text stays on one line in its 73 px box`() {
        // css-pseudo/first-letter-text-and-display-change: Chrome took the width
        // from the text, so the width IS the text's advance. The capture device
        // reports that advance as 74.0 (logcat), a shaper without rounding as 73.2656.
        val c = root(FILLER)
        assertTrue(fits(c, wrap = 73, advance = 74f))
        assertTrue(fits(c, wrap = 73, advance = 73.2656f))
        // css-anchor-position/anchor-center-safe, the same bake; the device says 260.0.
        assertTrue(fits(root(ANCHORED), wrap = 259, advance = 260f))
    }

    @Test
    fun `a text too long for the declared width still wraps`() {
        val c = root(FILLER)
        assertFalse(fits(c, wrap = 73, advance = 74.1f))
        assertFalse(fits(c, wrap = 73, advance = 75f))
        assertFalse(fits(c, wrap = 73, advance = 320f))
        // Nothing was lost: the text fits the rounded box too.
        assertFalse(fits(c, wrap = 73, advance = 70f))
    }

    @Test
    fun `only a box that was rounded down from the text's own width counts`() {
        val c = root(FILLER)
        // Before the first layout pass, and in a narrower parent.
        assertFalse(fits(c, wrap = -1, advance = 73.2656f))
        assertFalse(fits(c, wrap = 60, advance = 73.2656f))
        // Whole and rounded-up widths lose nothing (first-letter…'s "filler Text": 69.6).
        fun width(px: String) = root(FILLER.replace("73.2656", px))
        assertFalse(fits(width("73"), wrap = 73, advance = 73.3f))
        assertFalse(fits(width("72.6"), wrap = 73, advance = 73.05f))
        // No width of its own, or an author's line break.
        assertFalse(fits(c.copy(properties = c.properties.filter { it.type != "Width" }), 73, 73.2656f))
        assertFalse(fits(c.copy(_text = "Filler\nText"), wrap = 73, advance = 73.2656f))
    }

    @Test
    fun `the density scales the declared width before it is compared`() {
        // 73.2656 dp at 2x is 146.53 px, which rounds UP: nothing to repair.
        assertFalse(RoundedWidthLine.fits(root(FILLER).properties, "Filler Text", 147, 2f) { 147.2f })
        // At 1.5x it is 109.9 px (up again); at 3x 219.8 (up); at 4x 293.06 (down).
        assertTrue(RoundedWidthLine.fits(root(FILLER).properties, "Filler Text", 293, 4f) { 293.06f })
    }

    @Test
    fun `the renderer turns the soft wrap off for such a line`() {
        assertTrue(renderer.contains("val ruleBSoftWrap = effectiveSoftWrap && !preBroken.fired && !lostToRounding"))
        assertTrue(renderer.contains("RoundedWidthLine.fits("))
    }

    /** The renderer's text: a composable cannot run in this module's JVM tests. */
    private val renderer: String by lazy {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        val FILLER = """
            {"id":"wpt__css-pseudo__first-letter-text-and-display-change__1-227","name":"wpt__css-pseudo__first-letter-text-and-display-change__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":73.2656}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Filler Text"}
        """.trimIndent()
        val ANCHORED = """
            {"id":"anchor-center-safe__1__0-488","name":"anchor-center-safe__1__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":259.406}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Anchored element with justify-self","meta":{"sourceTag":"p"}},
            {"id":"anchor-center-safe__3__0-491","name":"anchor-center-safe__3__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":73.5781}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0.5450980392156862},"original":{"r":0,"g":0,"b":139}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Anchored element with align-self","meta":{"sourceTag":"p"}}
        """.trimIndent()
    }
}
