package com.styleconverter.runtime.page

// Wave 60, round 5: what stands in one line, and where it may end. Every document is one of Check4Rows;
// each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.typography.inline.LinePieces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinesOnPagesTest {

    private fun row(doc: String) = PageExcerpts.root(doc)
    private fun first(doc: String) = row(doc).children!!.first()
    private fun pieces(c: IRComponent) = LinePieces.of(c.runs, c.children, c.properties)
    private fun word(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()?.trim('"')

    /** css-display-3 §2.6: `display: none` makes no box, so its neighbours share a line. */
    @Test fun aHiddenSiblingIsNotInTheLine() {
        val box = row(Check4Rows.hiddenSibling)
        assertEquals(2, box.children!!.size)
        assertEquals(1, box.runs!!.count { it.text == " " })
    }

    /** `a { position: relative } a::after { position: absolute }`: the link is one piece of the line. */
    @Test fun aLinkWithAPlacedBarStaysInItsLine() {
        val parts = pieces(row(Check4Rows.tabWithBar))!!
        assertTrue(parts.first().isAtom)
        assertEquals("INLINE_BLOCK", word(parts.first().box!!, "Display"))
    }

    /** css-text-3 §5.2: `word-break: break-all` ends a line between any two letters. */
    @Test fun aLineEndsBetweenAnyTwoLetters() {
        val parts = pieces(first(Check4Rows.breakAll))!!
        val letters = parts.filter { it.box?.id?.contains("__11__0__0") == true }
        assertEquals(57, letters.size)
        // Between two letters; a sign stays with the letter before it.
        assertEquals(44, letters.count { !it.glued })
    }

    /** css-text-3 §3: `pre-wrap` keeps spaces and line feeds, `pre-line` line feeds. */
    @Test fun keptWhiteSpaceBesideABadge() {
        val kept = pieces(first(Check4Rows.keptSpaces))!!
        assertEquals(1, kept.count { it.breaks })
        assertTrue(kept.any { it.text.endsWith("\u00A0\u00A0\u00A0") })
        val lines = pieces(first(Check4Rows.keptLines))!!
        assertEquals(1, lines.count { it.breaks })
        assertTrue(lines.none { "\u00A0\u00A0" in it.text })
    }
}
