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
import org.junit.Assert.assertNull
import org.junit.Test

class PageLengthsAndMarginsTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(id: String, vararg p: IRProperty, text: String? = null, children: List<IRComponent>? = null) =
        IRComponent(id = id, name = id, _text = text, properties = p.toList(), children = children)
    private fun px(type: String, v: Int) = p(type, """{"px":$v}""")

    private fun plan(c: IRComponent, open: Boolean = false): BlockCollapsePlan? =
        BlockMarginRun.plan(c, emptySet(), CollapsedMargin(0f, 0f), BlockMarginCollapse.HoistGates(open, open), UaBlockEdgeContext()).plan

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
