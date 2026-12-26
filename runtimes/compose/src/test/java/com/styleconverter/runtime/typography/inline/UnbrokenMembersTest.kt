package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.wrapping.DrawnLineClamp
import com.styleconverter.runtime.typography.wrapping.PreBreakPipeline
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// Wave 58 (lane L31, U2) — a `nowrap` / `pre` piece of a line is unbreakable
// text of that line (UnbrokenMembers), so the line folds and a clamp behind
// the piece gets its marker. The documents are the clamp elements of the
// wave57-final wire of css-overflow/line-clamp/block-ellipsis-012, -015, -027
// and -031, verbatim; widths are counted in cells of the monospace font (8 px).
//
// Seen failing with UnbrokenMembers.resolve answering its argument: the 015,
// 027 and 031 tests (the fold bails on member-prop:WhiteSpace; the lane's
// checker); with the break-inside refusal taken out of `mode`: the "can break
// without a space" test (the lane).
class UnbrokenMembersTest {

    private val e012 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090","name":"wpt__css-overflow__line-clamp__block-ellipsis-012__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Width","data":{"type":"length","original":{"v":38.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}]},{"id":"line-clamp__block-ellipsis-012__0__0-091","name":"line-clamp__block-ellipsis-012__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"This line should have an ellipsis here","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"line-clamp__block-ellipsis-012__0__1-092","name":"line-clamp__block-ellipsis-012__0__1","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"After all, it is not the last line in the line-clamp container","meta":{"sourceTag":"p"}}]}"""
    private val e015 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-015.tentative__0-095","name":"wpt__css-overflow__line-clamp__block-ellipsis-015.tentative__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"WhiteSpace","data":"PRE"}],"text":"This time, Mark, who had always been the center of attention in\nany social gathering, walked into the room uncharacteristically quietly, barely speaking as he settled into a chair.\n\nWhen asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in\nany social gathering, walked into the room uncharacteristi"},{"child":"line-clamp__block-ellipsis-015.tentative__0__0"},{"text":"cally quietly, barely speaking as he settled into a chair.\n\nWhen asked, he said that he was fine, when he wasn't really fine."}]}},{"id":"line-clamp__block-ellipsis-015.tentative__0__0-096","name":"line-clamp__block-ellipsis-015.tentative__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-015.tentative__0-095"},"meta":{"sourceTag":"wbr"}}]}"""
    private val e027 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-027__1-107","name":"wpt__css-overflow__line-clamp__block-ellipsis-027__1","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}],"text":"This time, Mark, who had always been the center of attention in any social gathering, walked quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in any social gathering, walked "},{"child":"line-clamp__block-ellipsis-027__1__0"},{"text":" quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine."}]}},{"id":"line-clamp__block-ellipsis-027__1__0-108","name":"line-clamp__block-ellipsis-027__1__0","properties":[{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-027__1-107"},"text":"into the room uncharacteristically","meta":{"sourceTag":"span"}}]}"""
    private val e031 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-031__0-116","name":"wpt__css-overflow__line-clamp__block-ellipsis-031__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}],"text":"This time, Mark, who had always been the center of attention in any social gathering, uncharacteristically quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in any social gathering, "},{"child":"line-clamp__block-ellipsis-031__0__0"},{"text":" uncharacteristically quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine."}]}},{"id":"line-clamp__block-ellipsis-031__0__0-117","name":"line-clamp__block-ellipsis-031__0__0","properties":[{"type":"WhiteSpace","data":"PRE"}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-031__0-116"},"text":"walked into the room  ","meta":{"sourceTag":"span"}}]}"""

    private val cell = 8f
    private val mono: (String) -> Float = { s -> s.codePoints().count() * cell }

    private fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc))[0]
    private val nb = '\u00A0'

    /** The line the host draws: the fold of its pieces, then the clamp. */
    private fun lines(host: IRComponent, ch: Float): String {
        val plan = InlineRunPlan.resolve(host.runs, host.children)!!
        val fold = InlineRunFold.fold(plan.entries, host.children!!, host.properties, host.lang)
        assertTrue("the line folds: $fold", fold is InlineRunFold.Outcome.Folded)
        return PreBreakPipeline.preBreak(
            (fold as InlineRunFold.Outcome.Folded).text, ch * cell, enabled = true, softWrapAllowed = true,
            allowMidWordBreak = false, preservesSpaces = false,
            clampLines = DrawnLineClamp.cap(host.properties), measure = mono).text
    }

    @Test fun `027 - nothing of a nowrap piece stays when the marker has no room behind it`() {
        val host = UnbrokenMembers.resolve(root(e027))
        // The piece is text of the line now: no declaration left, no break inside.
        assertEquals("into${nb}the${nb}room${nb}uncharacteristically", host.children!![0]._text)
        assertTrue(host.children!![0].properties.isEmpty())
        assertEquals(
            "This time, Mark, who had always been the center of attention in\nany social gathering, walked\u2026",
            lines(host, 63.1f))
    }

    @Test fun `031 - a pre piece keeps its spaces in front of the marker`() {
        val host = UnbrokenMembers.resolve(root(e031))
        assertEquals("walked${nb}into${nb}the${nb}room$nb$nb", host.children!![0]._text)
        assertEquals(
            "This time, Mark, who had always been the center of attention in\n" +
                "any social gathering, walked${nb}into${nb}the${nb}room$nb$nb\u2026",
            lines(host, 63.1f))
    }

    @Test fun `the spaces at the ends of a nowrap piece stay breakable, a pre piece keeps all`() {
        assertEquals(" a${nb}b ", UnbrokenMembers.unbroken("  a  b ", "nowrap"))
        assertEquals("$nb${nb}a$nb${nb}b$nb", UnbrokenMembers.unbroken("  a  b ", "pre"))
    }

    @Test fun `a host without such a piece is the same instance`() {
        val plain = root(e012)
        assertSame(plain, UnbrokenMembers.resolve(plain))
        // Rewritten once: nothing is left to rewrite.
        val once = UnbrokenMembers.resolve(root(e027))
        assertSame(once, UnbrokenMembers.resolve(once))
    }

    @Test fun `a piece that can break without a space is left alone`() {
        // 027 with a hyphenated word in its nowrap piece: the line could break
        // after the hyphen once the declaration is gone, so the piece stays.
        val hyphened = root(e027.replace("uncharacteristically", "well-known"))
        assertSame(hyphened, UnbrokenMembers.resolve(hyphened))
    }

    /** The same table as in UnbrokenMembersTests.swift. */
    @Test fun `the characters a line may break at without a space`() {
        val breaks = listOf(0x2D, 0xAD, 0x058A, 0x200B, 0x2010, 0x2012, 0x2013, 0x2014, 0x0E01, 0x0E81, 0x1000, 0x1780,
            0x1100, 0x3042, 0x4E2D, 0xAC00, 0xF900, 0xFF21, 0x17000, 0x1B000, 0x1F1E6, 0x1F600, 0x1F9D1, 0x1FAE0, 0x20000, 0x30000)
        // U+2011 NON-BREAKING HYPHEN and the no-break space are no breaks; nor are
        // the letters beyond the basic plane: Gothic, mathematical bold A, Adlam.
        val none = listOf(0x20, 0x41, 0xA0, 0x2011, 0x2015, 0x05D0, 0x0E00 - 1, 0x10330, 0x1D400, 0x1E900, 0x1FB00)
        for (c in breaks) assertTrue(c.toString(16), UnbrokenMembers.breaksWithoutSpace(c))
        for (c in none) assertTrue(c.toString(16), !UnbrokenMembers.breaksWithoutSpace(c))
        // Read by code point: a piece with an emoji stays, one with mathematical letters is rewritten.
        val smile = root(e027.replace("uncharacteristically", "smile \uD83D\uDE00"))
        assertSame(smile, UnbrokenMembers.resolve(smile))
        val bold = root(e027.replace("uncharacteristically", "bold \uD835\uDC00"))
        assertTrue(UnbrokenMembers.resolve(bold) !== bold)
    }

    @Test fun `015 - a wbr in a pre line is nothing, and the text is one run again`() {
        val host = UnbrokenMembers.resolve(root(e015))
        assertNull(host.runs)
        assertNull(host.children)
        // The two halves of the word are joined; the clamp sees the newlines of one text.
        assertTrue(host._text!!.contains("uncharacteristically quietly"))
        val r = PreBreakPipeline.preBreak(
            host._text!!, 63.1f * cell, enabled = true, softWrapAllowed = false, allowMidWordBreak = false,
            preservesSpaces = false, clampLines = DrawnLineClamp.cap(host.properties), measure = mono)
        assertEquals("This time, Mark, who had always been the center of attention in\n\u2026", r.text)
    }
}
