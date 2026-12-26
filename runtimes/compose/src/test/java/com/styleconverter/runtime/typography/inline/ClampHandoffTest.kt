package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.wrapping.DrawnLineClamp
import com.styleconverter.runtime.typography.wrapping.PreBreakPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// Wave 58 (lane L31, U3) — a clamp whose lines are in block children is handed
// to the first block with content (ClampHandoff), which draws the marker. The
// documents are the clamp elements of the wave57-final wire of
// css-overflow/line-clamp/block-ellipsis-011 and -012, verbatim; widths are
// counted in cells of the monospace font (8 px).
//
// Seen failing with ClampHandoff.resolve answering its argument: the two 012
// tests and the 011 test (the lane's checker); with the out-of-flow test
// taken out of `followed`: the "out of the flow" test (the lane). Not tried:
// `clampFollowed` not passed on by PreBreakPipeline.preBreak, which must fail
// the marker test.
class ClampHandoffTest {

    private val e011 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-011__0-088","name":"wpt__css-overflow__line-clamp__block-ellipsis-011__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":31.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}]},{"id":"line-clamp__block-ellipsis-011__0__0-089","name":"line-clamp__block-ellipsis-011__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-011__0-088"},"text":"There should not be an ellipsis at the end of this line of text","meta":{"sourceTag":"p"}}]}"""
    private val e012 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090","name":"wpt__css-overflow__line-clamp__block-ellipsis-012__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Width","data":{"type":"length","original":{"v":38.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}]},{"id":"line-clamp__block-ellipsis-012__0__0-091","name":"line-clamp__block-ellipsis-012__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"This line should have an ellipsis here","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"line-clamp__block-ellipsis-012__0__1-092","name":"line-clamp__block-ellipsis-012__0__1","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"After all, it is not the last line in the line-clamp container","meta":{"sourceTag":"p"}}]}"""

    private val cell = 8f
    private val mono: (String) -> Float = { s -> s.codePoints().count() * cell }

    private fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc))[0]

    @Test fun `012 - the first block gets the clamp, and is told that content follows`() {
        val host = ClampHandoff.resolve(root(e012))
        val first = host.children!![0]
        assertEquals(1, DrawnLineClamp.cap(first.properties))
        assertTrue(DrawnLineClamp.followed(first.properties))
        // The second block is untouched; handing twice changes nothing.
        assertNull(DrawnLineClamp.cap(host.children!![1].properties))
        assertSame(host, ClampHandoff.resolve(host))
    }

    @Test fun `012 - the one line of the first block ends in the marker`() {
        val first = ClampHandoff.resolve(root(e012)).children!![0]
        val r = PreBreakPipeline.preBreak(
            first._text!!, 38.1f * cell, enabled = true, softWrapAllowed = true, allowMidWordBreak = false,
            preservesSpaces = false, clampLines = DrawnLineClamp.cap(first.properties),
            clampFollowed = DrawnLineClamp.followed(first.properties), measure = mono)
        // 38 cells fill the line: `here` gives way to the marker.
        assertEquals("This line should have an ellipsis\u2026", r.text)
    }

    @Test fun `012 - a second block out of the flow is no content behind the first`() {
        val plain = root(e012)
        for (declared in listOf("Position" to "ABSOLUTE", "Position" to "FIXED", "Float" to "LEFT")) {
            val lifted = com.styleconverter.runtime.core.ir.IRProperty(
                declared.first, kotlinx.serialization.json.JsonPrimitive(declared.second))
            val kids = plain.children!!
            val host = ClampHandoff.resolve(plain.copy(children = listOf(kids[0], kids[1].copy(properties = kids[1].properties + lifted))))
            // The one line fits its clamp and nothing in the flow is hidden: no marker.
            assertEquals(1, DrawnLineClamp.cap(host.children!![0].properties))
            assertFalse("$declared", DrawnLineClamp.followed(host.children!![0].properties))
        }
    }

    @Test fun `011 - a single block of exactly N lines is not followed and gets no marker`() {
        val first = ClampHandoff.resolve(root(e011)).children!![0]
        assertEquals(2, DrawnLineClamp.cap(first.properties))
        assertFalse(DrawnLineClamp.followed(first.properties))
        val r = PreBreakPipeline.preBreak(
            first._text!!, 31.1f * cell, enabled = true, softWrapAllowed = true, allowMidWordBreak = false,
            preservesSpaces = false, clampLines = 2, clampFollowed = false, measure = mono)
        assertFalse(r.fired)
    }
}
