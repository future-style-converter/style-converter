package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U4) — css-overflow-4 §5: "…" behind line N of a clamped element, nothing after it.
// Twin: ClampCutTests.swift.

import com.styleconverter.runtime.typography.inline.FirstLetterLaneDocs as Docs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ClampCutTest {

    private fun cut(doc: String) = ClampCut.resolve(Docs.root(doc), emptyList(), 358f)

    @Test fun `the marker stands behind line N in the block that holds it`() {
        val c = cut(Docs.blockEllipsis003)
        assertEquals("Line 1 [Line 2 | Line 3…]", Docs.drawn(c))
        // The lines are gone from the document, so no height cap may cut them again.
        assertTrue(c.properties.none { it.type == "LineClamp" })
        assertEquals("Line 1\nLine 2[Line 3\nLine 4]Line 5…", Docs.drawn(cut(Docs.lineClamp006)))
    }

    @Test fun `behind a first letter or line the marker has the style of the block`() {
        assertEquals("<Line 1>…", Docs.drawn(cut(Docs.blockEllipsis007)))
        assertEquals("Line 1| Line 2 [<Line 3>…]", Docs.drawn(cut(Docs.blockEllipsis009)))
    }

    @Test fun `line N may end at a break inside an inline element`() {
        assertEquals("Line 1| Line 2| <Line 3>…", Docs.drawn(cut(Docs.blockEllipsis004)))
    }

    @Test fun `continue collapse hides the lines behind max-height without a marker`() {
        assertEquals("Line 1\nLine 2\nLine 3", Docs.drawn(cut(Docs.continue001)))
    }

    @Test fun `text makes room for the marker at a place where the line may break`() {
        // 38 characters and "…" in 38.1ch: the last word goes.
        assertEquals("[This line should have an ellipsis…]", Docs.drawn(cut(Docs.blockEllipsis012)))
        // The renderer runs ClampHandoff first; the clamp it gives to the first block would draw a second marker.
        val handed = ClampCut.resolve(ClampHandoff.resolve(Docs.root(Docs.blockEllipsis012)), emptyList(), null)
        assertTrue((listOf(handed) + handed.children.orEmpty()).none { c -> c.properties.any { it.type == "LineClamp" } })
        // Preserved lines break nowhere: the whole of line 2 goes.
        assertEquals("This time, Mark, who had always been the center of attention in\n…", Docs.drawn(cut(Docs.blockEllipsis013)))
        // The only word of line 3 goes: the marker stands on that line alone.
        assertEquals("This time, Mark walked in |…", Docs.drawn(cut(Docs.blockEllipsis016)))
        assertEquals("This time, Mark, who had always been the center of attention in any social gathering, walked…",
            Docs.drawn(cut(Docs.blockEllipsis027)))
    }

    @Test fun `preserved spaces stay inside a line and hang behind it`() {
        assertEquals("This time, Mark, who had always been the center of attention in any social gathering, " +
            "<walked\u00A0into\u00A0the\u00A0room\u00A0\u00A0>…", Docs.drawn(cut(Docs.blockEllipsis031)))
        // The visible space of the Ogham script hangs as well.
        assertEquals("123…", Docs.drawn(cut(Docs.blockEllipsis030)))
        // §4.2: spaces in front of the place where the line breaks are removed, and their red band with them.
        assertEquals("This text is <left-aligned>…", Docs.drawn(cut(Docs.blockEllipsis032)))
    }

    @Test fun `a document that does not prove its lines keeps the height cap`() {
        val c = Docs.root(Docs.blockEllipsis012.replace("\"CH\"", "\"VW\""))
        assertTrue(c.toString().contains("VW"))
        assertSame(c, ClampCut.resolve(c, emptyList(), 358f))
        // No line behind line N: no marker either.
        val short = Docs.root(Docs.blockEllipsis003.replace("\"count\":3", "\"count\":4"))
        assertSame(short, ClampCut.resolve(short, emptyList(), 358f))
    }
}
