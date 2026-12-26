package com.styleconverter.runtime.layout.position

// Wave 56 (lane L15, U1) — a painted inline text leaf hugs its glyphs. The
// documents are per-test IR of the wave-56 opening run, verbatim: css-values/
// attr-style-sharing-1's green <span> (no declared display) and css-pseudo/
// first-line-inherited-with-transition (display pinned INLINE, one <br>).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineTagShrinkToFitTest {

    /** Decode + compose a captured v2 document through the production path; its first root. */
    private fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** One property from its wire JSON. */
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** ComponentRenderer.kt, found by walking up to the repo root (the SeamReachabilityTest idiom:
     *  a @Composable seam cannot execute in this module's plain JVM tests). */
    private fun rendererSource(): String {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, anchor).readText()
    }

    /** The gate as the renderer asks it, in horizontal flow. */
    private fun hugs(c: IRComponent, inherited: List<IRProperty> = emptyList()) =
        InlineTagShrinkToFit.hugs(c, inherited + c.properties, verticalWritingMode = false)

    @Test
    fun `a painted span hugs by tag and by declaration`() {
        assertTrue(hugs(root(BY_TAG)))
        // The <br> child splits lines; it is not a box resolved against the span.
        assertTrue(hugs(root(BY_DISPLAY).children!!.single()))
        // The paragraph around it is block-level and keeps the fill.
        assertFalse(hugs(root(BY_DISPLAY)))
    }

    @Test
    fun `boxes whose width is invisible or unprovable keep the fill`() {
        val span = root(BY_TAG)
        // No ink of its own: an unresolved background (attr-style-sharing-1's second span) paints nothing.
        assertFalse(hugs(span.copy(properties = listOf(prop("BackgroundColor", """{"original":"unset"}""")))))
        // A transparent border is a spacer, not ink (boundary-shaping-005).
        val clear = """{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}"""
        assertFalse(hugs(span.copy(properties = listOf(
            prop("BorderLeftStyle", "\"SOLID\""), prop("BorderLeftColor", clear)))))
        // Collapsible spaces only: no glyph, no width.
        assertFalse(hugs(span.copy(_text = "   ")))
        // A box around another box (static-inside-inline-002).
        assertFalse(hugs(span.copy(children = listOf(span))))
        // A display the converter could not map (display-flow-root-list-item-001).
        assertFalse(hugs(span.copy(properties = span.properties +
            prop("Generic", """{"propertyName":"display","rawValue":"flow-root list-item","_unmapped":true}"""))))
    }

    @Test
    fun `a line that does not start at the left keeps the fill`() {
        val span = root(BY_TAG)
        assertFalse(hugs(span, listOf(prop("TextAlign", "\"CENTER\""))))
        assertFalse(hugs(span, listOf(prop("Direction", "\"RTL\""))))
        assertFalse(InlineTagShrinkToFit.hugs(span, span.properties, verticalWritingMode = true))
    }

    @Test
    fun `the block fill consults the gate`() {
        val source = rendererSource().replace(Regex("\\s+"), "")
        // Wave 57 (L4 U3): named once, because the overflow clause reads it too.
        assertTrue(source.contains(
            "valhugsText=com.styleconverter.runtime.layout.position.InlineTagShrinkToFit.hugs(component,effectiveProperties,verticalWm)"))
        // Wave 59 (L8 U2): the fill it guards stops at `max-width`; a comment stands between the two.
        assertTrue(Regex("!hugsText\\)//[^!]*?com\\.styleconverter\\.runtime\\.sizing\\.BlockFillMaxWidth\\.modifier\\(propertyPairs\\)\\.fillMaxWidth\\(\\)").containsMatchIn(source))
    }

    private companion object {
        val BY_TAG = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-values__attr-style-sharing-1__0-048","name":"wpt__css-values__attr-style-sharing-1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"text":"green","meta":{"sourceTag":"span","role":"ws-after"}}]}
""".trim()
        val BY_DISPLAY = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-pseudo__first-line-inherited-with-transition__0-203","name":"wpt__css-pseudo__first-line-inherited-with-transition__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"sourceTag":"p"}},
{"id":"first-line-inherited-with-transition__0__0-204","name":"first-line-inherited-with-transition__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"TransitionProperty","data":[{"type":"property-name","name":"background-color"}]},{"type":"TransitionDuration","data":[{"ms":1000000,"original":{"v":1000,"u":"S"}}]},{"type":"TransitionTimingFunction","data":[{"steps":{"n":2,"pos":"start"},"original":{"steps":2,"pos":"start"}}]},{"type":"TransitionDelay","data":[{"ms":0,"original":{"v":0,"u":"S"}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-pseudo__first-line-inherited-with-transition__0-203"},"text":"Orange on greenBlack on green","meta":{"sourceTag":"span","runs":[{"text":"Orange on green"},{"child":"first-line-inherited-with-transition__0__0__0"},{"text":"Black on green"}]}},
{"id":"first-line-inherited-with-transition__0__0__0-205","name":"first-line-inherited-with-transition__0__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"first-line-inherited-with-transition__0__0-204"},"meta":{"sourceTag":"br","role":"line-break"}}]}
""".trim()
    }
}
