package com.styleconverter.runtime.page

// Wave 60, round 6: floats that wrap, that stand behind words of their line, and that reach past
// their block. Every document is one of FloatRows; each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.layout.FloatBand
import com.styleconverter.runtime.layout.FloatClear
import com.styleconverter.runtime.layout.FloatEdge
import com.styleconverter.runtime.layout.FloatFlowHost
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.layout.FloatFlowPlan
import com.styleconverter.runtime.layout.FloatFlowWalk
import com.styleconverter.runtime.layout.FloatItem
import com.styleconverter.runtime.layout.FloatItem.Kind
import com.styleconverter.runtime.layout.place
import com.styleconverter.runtime.typography.inline.LinePieces
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.FloatReach
import com.styleconverter.runtime.layout.FloatFlowChild
import com.styleconverter.runtime.layout.RootFloatFlow
import com.styleconverter.runtime.layout.RootFloatForest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatsOnPagesTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun hosts(doc: String) = all(PageExcerpts.root(doc)).filter { it.flowsAroundFloats }
    private fun kinds(c: IRComponent) = c.children!!.map { FloatFlowItems.kind(it, c, FloatFlowHost.inheritable(c.properties)) }

    /** A gallery of floats, and the classic columns in per cent: floats only, and the block is their host. */
    @Test fun floatsAloneMakeAHost() {
        assertEquals(List(5) { Kind.Float(FloatEdge.LEFT) }, kinds(hosts(FloatRows.thumbnails).first { it.children!!.size == 5 }))
        val columns = hosts(FloatRows.columns).last()
        assertEquals(listOf(0.5, 0.5), columns.children!!.map(FloatFlowItems::share))
    }

    /** `Total <span style="float: right">12.50</span>`: the float stays in its line. */
    @Test fun aFloatBehindWordsIsInTheirLine() {
        val line = hosts(FloatRows.total).first { FloatFlowHost.isLine(it.children!!.first()) }.children!!.single()
        assertTrue(FloatFlowItems.handsOut(line))
        val parts = LinePieces.of(InlineRunPlan.resolve(line.runs, line.children)!!, line.children!!, line.properties, rtl = false, always = true)!!
        assertEquals(listOf(null, FloatEdge.RIGHT), parts.map { it.float })
    }

    /** Wave 64: a block of a right-to-left page, whose words the reader placed, starts beside the float. */
    @Test fun placedWordsMakeNoLine() {
        val block = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"h","name":"h","properties":[{"type":"Direction","data":"RTL"}]},{"id":"b","name":"b","properties":[{"type":"Direction","data":"LTR"}],"slot":{"parent":"h"}},{"id":"w","name":"w","text":"Box","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":11}}],"slot":{"parent":"b"}}]}"""
        assertEquals(listOf<Kind>(Kind.Block), kinds(SlotComposer.compose(IRDocumentDecoder.decode(block)).single()))
        // Without a place it stands where its line would be.
        val loose = block.replace("""{"type":"Top","data":{"px":11}}""", """{"type":"Opacity","data":1}""")
        assertTrue(kinds(SlotComposer.compose(IRDocumentDecoder.decode(loose)).single()).single() is Kind.Below)
    }

    private val strut = BoxLine.Strut(12f, 4f, 4f, 5f)
    private fun word(width: Float) = BoxLine.Box(width, 16f, 12f)
    private fun float(width: Float, edge: FloatEdge = FloatEdge.RIGHT) = BoxLine.Box(width, 30f, 0f, float = edge)

    /** CSS 2.1 §9.5.1 rules 6 and 8: at the top of the line it is written in when there is room, else below that line. */
    @Test fun theLineMakesRoomForItsFloat() {
        val beside = BoxLine.place(listOf(word(40f), float(30f), word(40f), word(40f)), FloatBand(100.0), strut, anchor = 0f)
        assertEquals(listOf(0f, 70f, 0f, 0f), beside.x)
        assertEquals(listOf(0f, 0f, 16f, 32f), beside.y)
        // 80 + 30 is more than 100: it waits for the end of the line.
        val below = BoxLine.place(listOf(word(40f), word(40f), float(30f), word(40f)), FloatBand(100.0), strut, anchor = 0f)
        assertEquals(listOf(0f, 0f, 16f, 16f), below.y)
        assertEquals(70f, below.x[2])
        assertEquals(1, below.floats.size)
        // Behind the last word it is placed all the same.
        val last = BoxLine.place(listOf(word(90f), float(30f)), FloatBand(100.0), strut, anchor = 0f)
        assertEquals(16f, last.y[1])
        assertEquals(16f, last.height)
    }

    /** §9.5: `<p><img style="float: left">short</p><p>text</p>`: the next paragraph stands beside the picture too. */
    @Test fun aBlockHandsItsFloatsOut() {
        val outer = hosts(FloatRows.besideTheNext).first()
        assertTrue(outer.children!![0].flowsAroundFloats)
        assertTrue(FloatFlowItems.handsOut(outer.children!![0]))
        val band = FloatFlowWalk.walk(FloatFlowPlan("h", listOf(FloatItem("a", Kind.Block), FloatItem("b", Kind.Block))), FloatBand(300.0)) { item, _, seen ->
            if (item.id == "a") FloatFlowWalk.Size(300.0, 16.0, listOf(FloatBand.Rect(FloatEdge.LEFT, 0.0, 0.0, 60.0, 80.0)))
            else FloatFlowWalk.Size(300.0, if (seen!!.room(16.0, 16.0).left == 60.0) 32.0 else 16.0) }
        assertEquals(32.0 + 16.0, band.flowHeight, 0.01)
        assertEquals(80.0, band.height, 0.01)
    }

    /** A clearing `::after` keeps the floats inside, whatever stands behind the box. */
    @Test fun theDotOfAnOldClearfixHoldsThemToo() {
        val nav = hosts(FloatRows.oldNav).single()
        assertEquals(6, nav.children!!.size)
        assertTrue(nav.holdsFloats && nav.pseudos == null)
    }

    @Test fun aClearfixHoldsItsFloats() {
        val box = hosts(FloatRows.clearfix).first()
        assertTrue(box.holdsFloats)
        assertFalse(FloatFlowItems.handsOut(box))
        // Bootstrap 3 has an empty `::before` as well.
        assertTrue(hosts(FloatRows.bootstrapRow).any { it.holdsFloats && it.children!!.size == 2 })
    }

    /** A list beside a float: each item is a block with its marker in front; a float in an item makes the item a host. */
    @Test fun listItemsWithMarkers() {
        val list = all(PageExcerpts.root(FloatRows.bullets)).first { it._tag == "ul" }
        val beside = hosts(FloatRows.bullets).first()
        assertEquals(Kind.Block, kinds(beside)[1])
        assertEquals(List(4) { Kind.Block }, kinds(list))
        assertTrue(all(PageExcerpts.root(FloatRows.pictureInAnItem)).first { it._tag == "li" }.flowsAroundFloats)
    }

    /** A badge in the corner of a card with a floated picture: the flow is one block, the badge stays the card's. */
    @Test fun anAbsoluteChildStaysOutside() {
        val flow = hosts(FloatRows.badgeCard).first { it.id.endsWith("#float-flow") }
        val card = all(PageExcerpts.root(FloatRows.badgeCard)).first { it.children.orEmpty().any { c -> c.id == flow.id } }
        assertFalse(card.flowsAroundFloats)
        assertEquals(2, card.children!!.size)
        assertEquals(listOf(true, false), flow.children!!.map(FloatFlowItems::floats))
    }

    /** §9.5.2: `<br clear="all">` ends its line, and the next one begins below the floats. */
    @Test fun aClearingBreak() {
        val host = hosts(FloatRows.clearingBreak).first()
        assertEquals(listOf(FloatClear.NONE, FloatClear.NONE, FloatClear.BOTH, FloatClear.NONE), host.children!!.map { FloatClear.extract(it.properties) })
    }

    /** Behind a row of floats the `<br>` stands in a line of its own, which has a height (css-grid/abspos/grid-abspos-staticpos-align-self-001). */
    @Test fun aClearingBreakAloneMakesALine() {
        val thumbs = hosts(FloatRows.thumbnails).first { it.children!!.size == 5 }.children!!
        val clear = IRProperty("Clear", JsonPrimitive("BOTH"))
        val row = thumbs.take(2) + IRComponent(id = "br", name = "br", _tag = "br", properties = listOf(clear)) + thumbs.drop(2)
        val host = (FloatFlowHost.claim(IRComponent(id = "row", name = "row", children = row), emptyList()) as FloatFlowHost.Answer.Claimed).host
        assertEquals(7, host.children!!.size)
        assertTrue(FloatFlowHost.isLine(host.children!![2]))
        assertEquals("\u200B", host.children!![2]._text)
        assertEquals(FloatClear.BOTH, FloatClear.extract(host.children!![3].properties))
    }

    /** A box that shrinks around floats alone keeps them side by side: how much room it has is not known to them
     *  (css-grid/abspos/descendant-static-position-001). With words beside them it is a host. */
    @Test fun aShrinkingBoxOfFloatsAlone() {
        val thumbs = hosts(FloatRows.thumbnails).first { it.children!!.size == 5 }.children!!
        fun claim(vararg p: IRProperty) = FloatFlowHost.claim(IRComponent(id = "b", name = "b", children = thumbs, properties = p.toList()), emptyList())
        val absolute = IRProperty("Position", JsonPrimitive("ABSOLUTE"))
        assertEquals(FloatFlowHost.Answer.Refused("only-floats"), claim(absolute))
        assertTrue(claim(absolute, IRProperty("Width", JsonObject(mapOf("px" to JsonPrimitive(100))))) is FloatFlowHost.Answer.Claimed)
    }

    /** `<label style="float: left">` and `<div><input></div>`: a block with only inline children is lines. */
    @Test fun aFieldBesideItsLabel() {
        val host = hosts(FloatRows.fieldBeside).first()
        assertEquals(Kind.Block, kinds(host)[1])
    }

    /** A picture of 50px beside three paragraphs of 48, 32 and 32px: the third is built as a plain text at once. */
    @Test fun aFloatDoesNotReachDownThePage() {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode(FloatRows.longPage))
        val host = RootFloatFlow.rewrite(RootFloatForest.rewrite(roots)).single { it.flowsAroundFloats }
        val items = host.children!!.map { FloatFlowChild(it, FloatFlowItems.kind(it, host, emptyList()), null) }
        assertEquals(listOf(false, true, true, false, false, true, true, false), FloatReach.beside(items, items.map { false }))
        // A paragraph that hands its own float out: nobody knows how far that one reaches.
        assertEquals(listOf(false, true, true, true), FloatReach.beside(items.take(4), listOf(false, true, false, false)))
    }
}
