package com.styleconverter.runtime.page

// Wave 60 (lane android), U4: em and rem, and the margins between blocks.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.renderer.ComputedLengths
import com.styleconverter.runtime.spacing.BlockCollapsePlan
import com.styleconverter.runtime.spacing.BlockMarginCollapse
import com.styleconverter.runtime.spacing.BlockMarginRun
import com.styleconverter.runtime.spacing.CollapsedMargin
import com.styleconverter.runtime.spacing.UaBlockEdgeContext
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageLengthsAndMarginsTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(id: String, vararg p: IRProperty, text: String? = null, children: List<IRComponent>? = null) =
        IRComponent(id = id, name = id, _text = text, properties = p.toList(), children = children)
    private fun px(type: String, v: Int) = p(type, """{"px":$v}""")

    private fun plan(c: IRComponent, open: Boolean = false): BlockCollapsePlan? =
        BlockMarginRun.plan(c, emptySet(), CollapsedMargin(0f, 0f), BlockMarginCollapse.HoistGates(open, open), UaBlockEdgeContext()).plan

    /** Wave 64. §9.5.2: clearance takes up the margin of a block that goes below a float (CSS2
     *  floats-clear/adjoining-float-new-fc, where it is 300px); that of one beside it leaves its parent. */
    @Test fun clearanceTakesUpTheMargin() {
        fun page(clear: String) = box("p", children = listOf(box("f", p("Float", "\"LEFT\""), text = "f"),
            box("b", p("Clear", "\"$clear\""), px("MarginTop", 16), text = "b"))).copy(flowsAroundFloats = true)
        for ((clear, out) in listOf("BOTH" to 0f, "LEFT" to 0f, "RIGHT" to 16f, "NONE" to 16f)) {
            val plan = plan(page(clear), open = true)!!
            assertEquals(clear, out, plan.hoistTopPx, 0f)
            assertEquals(clear, 0f, plan.perChild[1].topPx, 0f)
        }
    }

    /** css-ui box-sizing-008: behind an image with `margin-left: -10px` the next one stood 10px too far to the right. */
    @Test fun aNegativeSideMarginShortensThePlaceInTheLine() {
        val own = listOf(px("MarginLeft", -10), px("MarginRight", 10))
        val pull = com.styleconverter.runtime.spacing.NegativeSideMargin.pull(own)
        assertEquals(-10f, pull.sum, 0f)
        assertEquals(0f, com.styleconverter.runtime.spacing.NegativeSideMargin.pull(listOf(px("MarginLeft", 10))).sum, 0f)
        // At the start of the line the box itself moves; at its end only what follows does.
        assertEquals(0f, pull.back(rtl = false), 0f)
        assertEquals(-10f, pull.back(rtl = true), 0f)
        assertEquals(120f, com.styleconverter.runtime.layout.pulled(130, -10f, counted = false), 0f)
        // One that had no room without them has counted them (NegativeSideMargin.modifier), also where it is slimmer than the line then.
        assertEquals(295f, com.styleconverter.runtime.layout.pulled(295, -10f, counted = true), 0f)
        val counts = { width: Int, room: androidx.compose.ui.unit.Constraints -> com.styleconverter.runtime.spacing.NegativeSideMargin.countsItself(width, room) }
        assertTrue(counts(305, androidx.compose.ui.unit.Constraints(maxWidth = 300)))
        assertFalse(counts(295, androidx.compose.ui.unit.Constraints(maxWidth = 300)))
        // A box that shrinks to its content: 120 is what it asked for, without the margin.
        assertFalse(counts(130, androidx.compose.ui.unit.Constraints(minWidth = 120, maxWidth = 120)))
        assertFalse(counts(305, androidx.compose.ui.unit.Constraints()))
    }

    /** An arrow icon with `margin-right: -10px` and `rotate(180deg)` stood 10px too far to the right: turning the box turned its answer. */
    @Test fun aTurnedBoxStillTellsWhetherItCountedItsMargins() {
        fun heard(point: Int, degrees: Int, flip: Double): Boolean {
            // What Compose does with the point on its way out: it goes through the box's transform, around the middle of a box of 50 by 20.
            val a = Math.toRadians(degrees.toDouble()); val x = point - 25.0; val y = (point - 10.0) * flip
            return com.styleconverter.runtime.spacing.NegativeSideMargin.counted(
                (x * Math.cos(a) - y * Math.sin(a) + 25).toInt(), (x * Math.sin(a) + y * Math.cos(a) + 10).toInt())
        }
        for (degrees in 0 until 360 step 15) for (flip in listOf(1.0, -1.0)) {
            assertTrue("$degrees $flip", heard(com.styleconverter.runtime.spacing.NegativeSideMargin.FAR, degrees, flip))
            assertFalse("$degrees $flip", heard(0, degrees, flip))
        }
        val silent = androidx.compose.ui.layout.AlignmentLine.Unspecified
        assertFalse(com.styleconverter.runtime.spacing.NegativeSideMargin.counted(silent, silent))
    }

    /** A picture of 1rem was drawn at its own 48px over the text beside it. */
    @Test fun pictureSizeInRem() {
        val picture = PageExcerpts.root(PageExcerpts.feature).children!!.first { it._tag == "img" }
        assertEquals(16.0, PageExcerpts.px(picture, "Width")!!, 0.0)
    }

    @Test fun marginsAndPaddingInRem() {
        val answer = PageExcerpts.root(PageExcerpts.answer)
        assertEquals(16.0, PageExcerpts.px(answer, "PaddingLeft")!!, 0.0)
        assertEquals(12.0, PageExcerpts.px(answer.children!!.first(), "MarginBottom")!!, 0.0)
        assertEquals(20.0, PageExcerpts.px(answer.children!!.last(), "PaddingLeft")!!, 0.0)
    }

    /** em counts from the box's own size, and not at all where that size is unknown; a basis keeps its wire name. */
    @Test fun emCountsFromTheOwnFontSize() {
        fun out(size: String, type: String) = ComputedLengths.resolved(
            box("a", p("FontSize", size), p(type, """{"original":{"v":1.5,"u":"EM"}}"""), text = "x"))
        assertEquals(30.0, PageExcerpts.px(out("""{"px":20}""", "MarginTop"), "MarginTop")!!, 0.0)
        assertNull(PageExcerpts.px(out("""{"original":{"type":"keyword"}}""", "MarginTop"), "MarginTop"))
        // The sheet's 1.5em of an <h2>.
        val heading = ComputedLengths.resolved(box("h", p("MarginTop", """{"original":{"v":0.5,"u":"EM"}}"""), text = "x").copy(_tag = "h2"))
        assertEquals(12.0, PageExcerpts.px(heading, "MarginTop")!!, 0.0)
        val basis = out("""{"px":20}""", "FlexBasis").properties
        assertEquals(30.0, ItemPlacementExtractor.extract(basis).flex.basisPx!!.toDouble(), 0.01)
    }

    /** Paragraph and list of an answer: 12px between them, once. */
    @Test fun paragraphThenList() {
        val plan = plan(PageExcerpts.root(PageExcerpts.answer))!!
        assertEquals(12f, plan.perChild[0].bottomPx + plan.perChild[1].topPx, 0.01f)
    }

    /** An empty box in between lets the margins around it meet, and does not stop the plan of the others. */
    @Test fun emptyBoxBetweenTwoParagraphs() {
        val page = box("p", children = listOf(box("a", px("MarginBottom", 20), text = "a"),
            box("b", px("MarginTop", 5), px("MarginBottom", 30)), box("c", px("MarginTop", 10), text = "c")))
        assertEquals(30f, plan(page)!!.perChild.map { it.topPx + it.bottomPx }.sum(), 0.01f)
    }

    /** Margins of a first child's first child leave both boxes (§8.3.1). */
    @Test fun nestedFirstMarginsJoin() {
        val page = box("p", children = listOf(box("a", px("MarginTop", 10), children = listOf(box("b", px("MarginTop", 40), text = "b")))))
        assertEquals(40f, plan(page, open = true)!!.hoistTopPx, 0.01f)
    }

    /** Floats belong to another plan. */
    @Test fun floatRefusesTheContainer() =
        assertNull(plan(box("p", children = listOf(box("a", p("Float", "\"LEFT\""), text = "a"), box("b", px("MarginTop", 10), text = "b")))))
}
