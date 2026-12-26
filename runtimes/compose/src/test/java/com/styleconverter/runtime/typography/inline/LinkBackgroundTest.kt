package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 (lane L4, unit U4) — a painted link around a painted span is one
 * line of text with both backgrounds, and its box hugs that line. Pinned on
 * the first and the sixth row of css-cascade/scope-visited. Twin:
 * LinkBackgroundTests, which also rasterizes both rows.
 */
class LinkBackgroundTest {

    private val rows = SlotComposer.compose(IRDocumentDecoder.decode(ROWS))

    /** The production path the renderer takes: plan, then fold. */
    private fun foldOf(host: IRComponent): InlineRunFold.Outcome {
        val plan = InlineRunPlan.resolve(host.runs, host.children)!!
        return InlineRunFold.fold(plan.entries, host.children!!, host.properties, host.lang)
    }

    @Test
    fun `the span's own background rides behind its letters only`() {
        val folded = foldOf(rows[0].children!!.single()) as InlineRunFold.Outcome.Folded
        assertEquals("Visited Span", folded.text)
        val span = folded.spans.single { it.style.background != null }
        assertEquals("Span", folded.text.substring(span.start, span.end))
        // White, as the document declares it, on the coral link box.
        assertEquals(InlineSpanRing.Ink(1f, 1f, 1f, 1f), span.style.background)
    }

    @Test
    fun `a link inside a line keeps its background behind its own words`() {
        val folded = foldOf(rows[1].children!!.single()) as InlineRunFold.Outcome.Folded
        assertEquals("Main Unvisited Span", folded.text)
        // Two ranges, and neither lost its box: link, then the span in it.
        val painted = folded.spans.filter { it.style.background != null }
            .associate { folded.text.substring(it.start, it.end).trim() to it.style }
        assertEquals(setOf("Unvisited", "Span"), painted.keys)
        // The link's wire colour and underline reach both.
        assertTrue(painted.values.all { it.underline && it.ink == InlineSpanRing.Ink(0f, 0f, 0.93333334f, 1f) })
        // skyblue on the link's own words, white on the span in it.
        assertEquals(0.5294118f, painted.getValue("Unvisited").background!!.r, 1e-4f)
        assertEquals(1f, painted.getValue("Span").background!!.r, 1e-4f)
    }

    @Test
    fun `an unpainted nested member shows the outer box behind it`() {
        val outer = InlineSpanRing.Style(background = InlineSpanRing.Ink(1f, 0f, 0f, 1f))
        // CSS 2.1 Appendix E: the outer inline box spans its members.
        assertEquals(outer.background, InlineSpanRing.composeNested(outer, InlineSpanRing.Style())!!.background)
        // Half-transparent blue over red: css-color-4 source-over.
        val half = InlineSpanRing.Style(background = InlineSpanRing.Ink(0f, 0f, 1f, 0.5f))
        assertEquals(InlineSpanRing.Ink(0.5f, 0f, 0.5f, 1f), InlineSpanRing.composeNested(outer, half)!!.background)
    }

    @Test
    fun `the painted link hugs its line and the block around a line does not`() {
        val link = rows[0].children!!.single()
        assertTrue(InlineTagShrinkToFit.hugs(link, link.properties, verticalWritingMode = false))
        // `<main>` is a block: its white box stays as wide as the page.
        val main = rows[1].children!!.single()
        assertFalse(InlineTagShrinkToFit.hugs(main, main.properties, verticalWritingMode = false))
    }

    private companion object {
        const val ROWS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-cascade__scope-visited__0-155","name":"wpt__css-cascade__scope-visited__0","properties":[],"meta":{"role":"ws-after"}},{"id":"scope-visited__0__0-156","name":"scope-visited__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4980392156862745,"b":0.3137254901960784},"original":{"r":255,"g":127,"b":80}}},{"type":"Color","data":{"srgb":{"r":0.3333333333333333,"g":0.10196078431372549,"b":0.5450980392156862},"original":{"r":85,"g":26,"b":139}}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"wpt__css-cascade__scope-visited__0-155"},"text":"Visited","meta":{"sourceTag":"a","runs":[{"text":"Visited "},{"child":"scope-visited__0__0__0"}]}},{"id":"scope-visited__0__0__0-157","name":"scope-visited__0__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}}],"slot":{"parent":"scope-visited__0__0-156"},"text":"Span","meta":{"sourceTag":"span"}},{"id":"wpt__css-cascade__scope-visited__5-171","name":"wpt__css-cascade__scope-visited__5","properties":[],"meta":{"role":"ws-after"}},{"id":"scope-visited__5__0-172","name":"scope-visited__5__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}}],"slot":{"parent":"wpt__css-cascade__scope-visited__5-171"},"text":"Main","meta":{"sourceTag":"main","runs":[{"text":"Main "},{"child":"scope-visited__5__0__0"}]}},{"id":"scope-visited__5__0__0-173","name":"scope-visited__5__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.5294117647058824,"g":0.807843137254902,"b":0.9215686274509803},"original":{"r":135,"g":206,"b":235}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0.9333333333333333},"original":"#0000EE"}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"scope-visited__5__0-172"},"text":"Unvisited","meta":{"sourceTag":"a","runs":[{"text":"Unvisited "},{"child":"scope-visited__5__0__0__0"}]}},{"id":"scope-visited__5__0__0__0-174","name":"scope-visited__5__0__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}}],"slot":{"parent":"scope-visited__5__0__0-173"},"text":"Span","meta":{"sourceTag":"span"}}]}"""
    }
}
