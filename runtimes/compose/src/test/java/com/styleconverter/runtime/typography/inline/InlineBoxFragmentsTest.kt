package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.inline.InlineBoxFragments.Companion.contentHeight
import com.styleconverter.runtime.typography.inline.InlineBoxFragments.Companion.pieces
import com.styleconverter.runtime.typography.inline.InlineBoxFragments.Companion.withoutOwnPaint
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 — the rounded background of an inline box is cut at its line ends
 * (css-break-3 §5.4 `slice`). The box is the last span of filter-effects/
 * backdrop-filter-border-radius-change (wave57-final), verbatim: 100px text on
 * two lines, `border-radius: 150px`. Swift twin: InlineBoxFragmentsTests.
 */
class InlineBoxFragmentsTest {

    private fun of(json: String, enabled: Boolean = true) = InlineBoxFragments.of(component(json), enabled)

    private fun component(json: String) =
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[$json]}""").components.first()

    @Test
    fun `the text takes the box's background over`() {
        val taken = of(SPAN)
        assertNotNull(taken)
        assertEquals(0.50196f, taken!!.color.green, 0.001f)
        val left = withoutOwnPaint(component(SPAN).properties).map { it.type }
        assertTrue(left.none { it == "BackgroundColor" || it == "BackdropFilter" || it.endsWith("Radius") })
        assertTrue("FontSize" in left)
    }

    @Test
    fun `the pieces follow each other in the uncut box`() {
        // The two lines Chrome draws, 125 px apart, baselines at 98 and 223.
        assertEquals(
            listOf(InlineBoxFragments.Piece(0f, 1f, 240f, 0f), InlineBoxFragments.Piece(0f, 126f, 278f, 240f)),
            pieces(listOf(0f, 0f), listOf(240f, 278f), listOf(98f, 223f), 100f))
        assertEquals(121f, contentHeight(100f), 0f)
    }

    @Test
    fun `other boxes keep their own paint`() {
        assertNull(of(SPAN, enabled = false))
        assertNull(of(SPAN.replace("\"INLINE\"", "\"BLOCK\"")))
        assertNull(of(SPAN.replace("""{"type":"PaddingLeft","data":{"px":0}}""", """{"type":"PaddingLeft","data":{"px":9}}""")))
        assertNull(of(SPAN.replace(""""BorderLeftStyle","data":"NONE"""", """"BorderLeftStyle","data":"SOLID"""")
            .replace(""""BorderLeftWidth","data":{"px":0}""", """"BorderLeftWidth","data":{"px":3}""")))
    }

    @Test
    fun `the box and its text ask with the same list`() {
        // `body { font-family: Arial }` reaches the text, not the box's own list: then the box keeps its paint.
        val span = component(SPAN)
        val font = IRProperty("FontFamily", Json.parseToJsonElement("""["Arial"]"""))
        assertNull(InlineBoxFragments.of(span, true, span.properties + font))
        assertNull(InlineBoxFragments.of(span.copy(properties = span.properties + font), true))
    }

    @Test
    fun `an item and a floating box are painted as one box`() {
        val pill = """{"id":"s","name":"s","slot":{"parent":"r"},"properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1}}},""" +
            """{"type":"BorderTopLeftRadius","data":{"px":13}}],"text":"Pans","meta":{"sourceTag":"span"}}"""
        fun inside(display: String) = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[""" +
            """{"id":"r","name":"r","properties":[{"type":"Display","data":"$display"}]},$pill]}""")).first().children!!.first()
        assertNotNull(InlineBoxFragments.of(inside("BLOCK"), true))
        for (d in listOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")) assertNull(d, InlineBoxFragments.of(inside(d), true))
        assertNull(of(SPAN.replace("\"STATIC\"", "\"ABSOLUTE\"")))
        assertNull(of(SPAN.replace("""{"type":"Position","data":"STATIC"}""", """{"type":"Float","data":"LEFT"}""")))
    }

    /** The renderer needs a device to run; pin that both halves are wired. */
    @Test
    fun `the renderer drops the box's paint and hands it to the text`() {
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        assertTrue("InlineBoxFragments.withoutOwnPaint(transformable)" in source)
        assertTrue("InlineBoxFragments.of(component, LocalWptCaptureMode.current, effectiveProperties)" in source)
        assertTrue("fragments = InlineBoxFragments.of(component" in source)
        assertTrue("fragments?.behind(layoutResult)" in source)
    }

    private companion object {
        const val SPAN = """{"id":"wpt__filter-effects__backdrop-filter-border-radius-change__3-029","name":"wpt__filter-effects__backdrop-filter-border-radius-change__3","properties":[{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":5}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"BorderTopLeftRadius","data":{"px":150}},{"type":"BorderTopRightRadius","data":{"px":150}},{"type":"BorderBottomRightRadius","data":{"px":150}},{"type":"BorderBottomLeftRadius","data":{"px":150}}],"text":"Hello World","meta":{"sourceTag":"span"}}"""
    }
}
