package com.styleconverter.runtime.typography.inline

// Wave 57 (lane L2, U1) — a member that holds only empty boxes must not
// split its line. The document is the "Selectively ignored" paragraph of
// selectors/invalidation/nth-child-of-has from the wave-57 opening run
// (per-test IR; the paragraph and its three nested spans verbatim, its
// dangling slot removed).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InertMemberSubtreeTest {

    /** The paragraph, decoded and composed through the production path. */
    private val host: IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(SELECTIVELY)).first()

    /** Resolve the host's runs plan (production resolver), then fold. */
    private fun fold(host: IRComponent) = InlineRunFold.fold(
        entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
        children = host.children!!, hostProperties = host.properties, hostEffectiveLang = host.lang,
    )

    /** The host with [change] applied to its INNERMOST nested span. */
    private fun withInnermost(change: (IRComponent) -> IRComponent): IRComponent {
        fun walk(c: IRComponent): IRComponent =
            if (c.children.isNullOrEmpty()) change(c) else c.copy(children = c.children!!.map(::walk))
        return walk(host)
    }

    /** One declaration added to the innermost span, as the cascade would. */
    private fun withInnermost(type: String, json: String) =
        withInnermost { it.copy(properties = it.properties + IRProperty(type, Json.parseToJsonElement(json))) }

    @Test
    fun `three nested empty spans leave one paragraph`() {
        val folded = fold(host) as InlineRunFold.Outcome.Folded
        // One line: Android used to lose "ignored", iOS to put it on line 2.
        assertEquals("Selectively ignored", folded.text)
        // The skipped member is reported, not silent.
        assertEquals(1, folded.droppedEmptyMembers)
    }

    @Test
    fun `a nested box that paints or takes space still refuses`() {
        for ((type, json) in listOf(
            "BackgroundColor" to """{"srgb":{"r":1,"g":0,"b":0},"original":"red"}""",
            "Height" to """{"type":"length","px":10}""",
            "PaddingLeft" to """{"px":4}""",
            "BorderTopStyle" to "\"SOLID\"",
            "ColumnSpan" to "\"ALL\"",
            "Display" to "\"BLOCK\"",
            // `border: inherit` paints the parent's border.
            "BorderTopColor" to """{"original":"inherit"}""",
        )) assertTrue(type, fold(withInnermost(type, json)) is InlineRunFold.Outcome.Bailed)
    }

    @Test
    fun `nested content of any kind still refuses`() {
        val member = { c: IRComponent -> c.children!!.single() }
        // Text, a line break, an untagged `<div>` and generated content.
        assertFalse(InertMemberSubtree.holds(member(withInnermost { it.copy(_text = "x") })))
        assertFalse(InertMemberSubtree.holds(member(withInnermost { it.copy(_tag = "br") })))
        assertFalse(InertMemberSubtree.holds(member(withInnermost { it.copy(_tag = null) })))
        val generated = Json.parseToJsonElement("{}") as kotlinx.serialization.json.JsonObject
        assertFalse(InertMemberSubtree.holds(member(withInnermost { it.copy(pseudos = generated) })))
        // A member without nested boxes belongs to the flat empty arm.
        assertFalse(InertMemberSubtree.holds(member(host).copy(children = null)))
    }

    private companion object {
        val SELECTIVELY = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"invalidation__nth-child-of-has__0__3-601","name":"invalidation__nth-child-of-has__0__3","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Selectively ignored","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Selectively "},{"child":"invalidation__nth-child-of-has__0__3__0"},{"text":"ignored"}]}},
{"id":"invalidation__nth-child-of-has__0__3__0-602","name":"invalidation__nth-child-of-has__0__3__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-has__0__3-601"},"meta":{"sourceTag":"span"}},
{"id":"invalidation__nth-child-of-has__0__3__0__0-603","name":"invalidation__nth-child-of-has__0__3__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-has__0__3__0-602"},"meta":{"sourceTag":"span"}},
{"id":"invalidation__nth-child-of-has__0__3__0__0__0-604","name":"invalidation__nth-child-of-has__0__3__0__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-has__0__3__0__0-603"},"meta":{"sourceTag":"span"}}]}
""".trim()
    }
}
