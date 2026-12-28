package com.styleconverter.runtime.typography.inline

// Wave 57 (lane L1, U2) — a first letter arrives as a small element in front of its text (tools/titan/first-fragment-
// bake.mjs), and the line must stay ONE paragraph. The documents are the hosts of four css-pseudo / css-overflow tests and
// their children, from the per-test IR of the converter with that pass on, verbatim. Before, each of them was refused for
// a declaration that cannot change the line, and the letter stood on a line of its own.
// Twin: FirstFragmentFoldTests.swift (same documents, same answers).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

class FirstFragmentFoldTest {

    /** The production path of a host with runs: decode, compose, plan, fold. */
    private fun fold(doc: String, edit: (IRComponent) -> IRComponent = { it }): InlineRunFold.Outcome {
        val host = edit(SlotComposer.compose(IRDocumentDecoder.decode(doc)).single())
        return InlineRunFold.fold(
            entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
            children = host.children!!, hostProperties = host.properties, hostEffectiveLang = host.lang,
        )
    }

    /** `text@start-end` of every span, and its ink as a CSS-like triple. */
    private fun spans(o: InlineRunFold.Outcome) = (o as InlineRunFold.Outcome.Folded).spans.map {
        val ink = it.style.ink!!
        o.text.substring(it.start, it.end) + "@" + listOf(ink.r, ink.g, ink.b).joinToString(",") { c -> "%.1f".format(c) }
    }

    @Test
    fun `list-style on an element inside a list item keeps the line whole`() {
        val o = fold(SKIP_MARKER)
        assertEquals("item", (o as InlineRunFold.Outcome.Folded).text)
        assertEquals(listOf("i@0.0,0.5,0.0"), spans(o))
    }

    @Test
    fun `a member that is a list item itself still refuses`() {
        // css-display-3 §2.4: it is a block with a marker of its own, not a piece of this line.
        val o = fold(SKIP_MARKER) { host ->
            val item = host.properties.first { it.type == "Display" }
            host.copy(children = host.children!!.map { c ->
                c.copy(properties = c.properties.filterNot { it.type == "Display" } + item)
            })
        }
        assertEquals("member-prop:Display", (o as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `an image of one pixel behind the letter is a coloured box`() {
        val o = fold(BACKGROUND_IMAGE)
        assertEquals("A letter", (o as InlineRunFold.Outcome.Folded).text)
        assertEquals(listOf("A@0.0,1.0,0.0"), spans(o))
        // Wave 58 (L11 U7): a repeated picture of one pixel is a lime box.
        assertEquals(InlineSpanRing.Ink(0f, 1f, 0f, 1f), o.spans.single().style.background)
        assertEquals(emptyList<String>(), o.spans.single().statedLossTypes)
        val once = fold(BACKGROUND_IMAGE.replace("{\"type\":\"Color\"", "{\"type\":\"BackgroundRepeat\",\"data\":[\"no-repeat\"]},{\"type\":\"Color\""))
        assertEquals("member-prop:BackgroundRepeat", (once as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `text-transform none on the host rewrites nothing`() {
        assertEquals("\uD835\uDC00bc Def", (fold(CAPITALIZE) as InlineRunFold.Outcome.Folded).text)
        // Wave 60: the fold writes capitals itself (MemberCase), the boundaries stay.
        val upper = fold(CAPITALIZE) { host ->
            host.copy(properties = host.properties.map {
                if (it.type == "TextTransform") it.copy(data = kotlinx.serialization.json.JsonPrimitive("UPPERCASE")) else it
            })
        }
        assertEquals("\uD835\uDC00BC DEF", (upper as InlineRunFold.Outcome.Folded).text)
    }

    @Test
    fun `a numeric font weight is read like the keyword`() {
        val o = fold(CLAMPED_LINE) as InlineRunFold.Outcome.Folded
        assertEquals("Line 1\nLine 2", o.text)
        val line = o.spans.single().style
        assertEquals(listOf(700, true, 24f), listOf(line.fontWeight, line.italic, line.fontSizePx))
    }

    private companion object {
        val SKIP_MARKER = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"first-letter-skip-marker__0__0-185","name":"first-letter-skip-marker__0__0","properties":[{"type":"ListStylePosition","data":"INSIDE"},{"type":"ListStyleType","data":"\"::marker \""},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":218}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"LIST_ITEM"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"tem","meta":{"sourceTag":"li","role":"ws-after","runs":[{"child":"first-letter-skip-marker__0__0__0"},{"text":"tem"}]}},
{"id":"first-letter-skip-marker__0__0__0-186","name":"first-letter-skip-marker__0__0__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"\"::marker \""},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"first-letter-skip-marker__0__0-185"},"text":"i","meta":{"sourceTag":"span"}}]}
""".trim()
        val BACKGROUND_IMAGE = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-pseudo__first-letter-background-image__0-037","name":"wpt__css-pseudo__first-letter-background-image__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"letter","meta":{"runs":[{"child":"first-letter-background-image__0__0"},{"text":" letter"}]}},
{"id":"first-letter-background-image__0__0-038","name":"first-letter-background-image__0__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}}},{"type":"BackgroundImage","data":[{"url":"data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M/wHwAEBgIApD5fRAAAAABJRU5ErkJggg==","data":true}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-pseudo__first-letter-background-image__0-037"},"text":"A","meta":{"sourceTag":"span"}}]}
""".trim()
        val CAPITALIZE = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-pseudo__first-letter-capitalize-supplementary-char__0-041","name":"wpt__css-pseudo__first-letter-capitalize-supplementary-char__0","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"TextTransform","data":"NONE"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":45}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"bc Def","meta":{"runs":[{"child":"first-letter-capitalize-supplementary-char__0__0"},{"text":"bc Def"}]}},
{"id":"first-letter-capitalize-supplementary-char__0__0-042","name":"first-letter-capitalize-supplementary-char__0__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-pseudo__first-letter-capitalize-supplementary-char__0-041"},"text":"𝐀","meta":{"sourceTag":"span"}}]}
""".trim()
        val CLAMPED_LINE = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-overflow__line-clamp__block-ellipsis-007__0-001","name":"wpt__css-overflow__line-clamp__block-ellipsis-007__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Line 2","meta":{"runs":[{"child":"line-clamp__block-ellipsis-007__0__0"},{"child":"line-clamp__block-ellipsis-007__0__1"},{"text":" Line 2"}]}},
{"id":"line-clamp__block-ellipsis-007__0__0-002","name":"line-clamp__block-ellipsis-007__0__0","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"FontWeight","data":700},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-007__0-001"},"text":"Line 1","meta":{"sourceTag":"span"}},
{"id":"line-clamp__block-ellipsis-007__0__1-003","name":"line-clamp__block-ellipsis-007__0__1","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-007__0-001"},"meta":{"sourceTag":"br","role":"line-break"}}]}
""".trim()
    }
}
