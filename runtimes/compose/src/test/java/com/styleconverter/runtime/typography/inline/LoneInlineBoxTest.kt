package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U5) — CSS 2.1 §10.6.1: an inline box is painted around its font, not its line.
// Twin: LoneInlineBoxTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.FirstLetterLaneDocs as Docs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LoneInlineBoxTest {

    // DejaVu Sans Mono 40 px: round(37.13) + round(9.43) = 46, cell 24.08; Inter 16 px: 15 + 4 = 19.
    private val face = LoneInlineBox.Face { style, px -> if (ClampReads.isMono(style)) 46f to 24.08f else 19f to px * 1.15f }

    private fun px(c: IRComponent, type: String) = ValueExtractors.extractDp(c.properties.last { it.type == type }.data)!!.value

    @Test fun `a first line of 80 px has a 46 px band in its middle`() {
        val c = LoneInlineBox.resolve(Docs.root(Docs.firstLineLineHeight001), emptyList(), 358f, face)
        val line = c.children!!.first()
        assertEquals(17f, px(line, "PaddingTop"))
        assertEquals(17f, px(line, "PaddingBottom"))
        assertEquals(46f, px(line.children!!.single(), "LineHeight"))
        assertEquals("[<Lorem ipsum dolor>]|sit amet", Docs.drawn(c).substringBefore(","))
    }

    @Test fun `borders reach into the line and do not make it higher`() {
        val line = LoneInlineBox.resolve(Docs.root(Docs.currentColor003), emptyList(), 358f, face).children!!.single()
        // 50 = 10 + (5 + 19 + 5) + 11.
        assertEquals(10f, px(line, "PaddingTop"))
        assertEquals(11f, px(line, "PaddingBottom"))
    }

    @Test fun `text that may take two lines is left alone`() {
        val root = Docs.root(Docs.firstLineLineHeight001.replace("433.469", "400"))
        assertSame(root, LoneInlineBox.resolve(root, emptyList(), 358f, face))
    }

    @Test fun `a lone box of several lines becomes the member of a paragraph`() {
        // Wave 59 (lane L3): css-text/hanging-punctuation/hanging-punctuation-inline-bound-001, converter output.
        val root = Docs.root(BOUND_001)
        val line = LoneInlineBox.resolve(root, emptyList(), 358f, face).children!!.single()
        val span = root.children!!.single()
        assertEquals(listOf(span.name), line.runs!!.map { it.child })
        // The span keeps its own declarations: the paragraph draws one box per line around it.
        assertEquals(span.properties, line.children!!.single().properties)
        assertTrue(line.properties.none { it.type.startsWith("Border") || it.type == "BackgroundColor" })
        // Without a border or padding nothing about the block was wrong for this reason.
        val bare = root.copy(children = listOf(span.copy(properties = span.properties.filter { it.type == "BackgroundColor" })))
        assertSame(bare, LoneInlineBox.resolve(bare, emptyList(), 358f, face))
    }

    private companion object {
        private const val BOUND_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-bound-001__0-233","name":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-bound-001__0","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":60,"original":{"type":"length","px":60}}},{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"HangingPunctuation","data":["ALLOW_END"]},{"type":"Width","data":{"type":"length","px":245}}],"meta":{"lang":"ja"}},{"id":"hanging-punctuation__hanging-punctuation-inline-bound-001__0__0-234","name":"hanging-punctuation__hanging-punctuation-inline-bound-001__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":3}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-bound-001__0-233"},"text":"まだよくています。しかし特","meta":{"sourceTag":"span","lang":"ja"}}]}"""
    }
}
