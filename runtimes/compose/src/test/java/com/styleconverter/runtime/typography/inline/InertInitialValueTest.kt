package com.styleconverter.runtime.typography.inline

// Wave 56 (lane L15, U2) — pinned initial values must not refuse the inline
// fold. The two documents are single paragraphs of selectors/invalidation/
// nth-child-of-in-ancestor from the wave-56 opening run (per-test IR; the
// paragraph and its descendants verbatim, its dangling slot removed).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InertInitialValueTest {

    /** Decode + compose a captured v2 document through the production path; its first root. */
    private fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** One property from its wire JSON. */
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** Resolve the host's runs plan (production resolver), then fold. */
    private fun fold(host: IRComponent) = InlineRunFold.fold(
        entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
        children = host.children!!, hostProperties = host.properties, hostEffectiveLang = host.lang,
    )

    @Test
    fun `a span whose box properties are all initial folds and keeps its colour`() {
        val folded = fold(root(COLOURED)) as InlineRunFold.Outcome.Folded
        // One paragraph: Android used to lose "ignored", iOS to wrap it.
        assertEquals("Not ignored", folded.text)
        // The green ink of the member rides as a span over its own glyphs.
        assertEquals(1, folded.spans.size)
        assertEquals("ignored", folded.text.substring(folded.spans[0].start, folded.spans[0].end))
    }

    @Test
    fun `an empty pinned span nested in the member folds away`() {
        // <p>Selectively <span>ignored<span></span></span></p>
        assertEquals("Selectively ignored", (fold(root(NESTED_EMPTY)) as InlineRunFold.Outcome.Folded).text)
    }

    @Test
    fun `a value that paints or moves still refuses by name`() {
        val host = root(COLOURED)
        // Append the LAST declaration, as the cascade would, and re-fold.
        fun with(p: IRProperty) = fold(host.copy(children = host.children!!.map { it.copy(properties = it.properties + p) }))
        for (p in listOf(
            prop("Position", "\"RELATIVE\""),
            prop("Display", "\"BLOCK\""),
        )) {
            assertFalse(p.type, InertInitialValue.holds(p))
            assertTrue(p.type, with(p) is InlineRunFold.Outcome.Bailed)
        }
        // Nor is a side margin, but since wave 58 (L10) the fold keeps it as space in the line.
        val margin = prop("MarginLeft", """{"type":"length","px":1}""")
        assertFalse(InertInitialValue.holds(margin))
        assertTrue(with(margin) is InlineRunFold.Outcome.Folded)
        // A painted background is not inert either, but since lane L19 a member without nested members keeps it: the
        // fold succeeds and the red band rides behind the member's own glyphs.
        val red = prop("BackgroundColor", """{"srgb":{"r":1,"g":0,"b":0},"original":"red"}""")
        assertFalse(InertInitialValue.holds(red))
        val span = (with(red) as InlineRunFold.Outcome.Folded).spans.single()
        assertEquals("ignored", "Not ignored".substring(span.start, span.end))
        assertEquals(1.0, span.style.background!!.r.toDouble(), 0.0)
        // Unreadable values are never assumed inert: an em, and a colour with no resolved channels.
        assertFalse(InertInitialValue.holds(prop("PaddingLeft", """{"original":{"v":0.5,"u":"EM"}}""")))
        assertFalse(InertInitialValue.holds(prop("BackgroundColor", """{"original":"currentcolor"}""")))
    }

    private companion object {
        val COLOURED = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"invalidation__nth-child-of-in-ancestor__0__0-607","name":"invalidation__nth-child-of-in-ancestor__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Not","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Not "},{"child":"invalidation__nth-child-of-in-ancestor__0__0__0"}]}},
{"id":"invalidation__nth-child-of-in-ancestor__0__0__0-608","name":"invalidation__nth-child-of-in-ancestor__0__0__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-in-ancestor__0__0-607"},"text":"ignored","meta":{"sourceTag":"span"}}]}
""".trim()
        val NESTED_EMPTY = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"invalidation__nth-child-of-in-ancestor__0__1-609","name":"invalidation__nth-child-of-in-ancestor__0__1","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Selectively","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Selectively "},{"child":"invalidation__nth-child-of-in-ancestor__0__1__0"}]}},
{"id":"invalidation__nth-child-of-in-ancestor__0__1__0-610","name":"invalidation__nth-child-of-in-ancestor__0__1__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-in-ancestor__0__1-609"},"text":"ignored","meta":{"sourceTag":"span","runs":[{"text":"ignored"},{"child":"invalidation__nth-child-of-in-ancestor__0__1__0__0"}]}},
{"id":"invalidation__nth-child-of-in-ancestor__0__1__0__0-611","name":"invalidation__nth-child-of-in-ancestor__0__1__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-in-ancestor__0__1__0-610"},"meta":{"sourceTag":"span"}}]}
""".trim()
    }
}
