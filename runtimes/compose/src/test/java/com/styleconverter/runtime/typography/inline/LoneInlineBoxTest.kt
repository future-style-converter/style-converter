package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U5) — CSS 2.1 §10.6.1: an inline box is painted around its font, not its line.
// Twin: LoneInlineBoxTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.FirstLetterLaneDocs as Docs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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
}
