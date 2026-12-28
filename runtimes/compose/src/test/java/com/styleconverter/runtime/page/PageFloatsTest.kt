package com.styleconverter.runtime.page

// Wave 60 (lane android) — text goes around floats: which blocks are taken, what their
// children become, and how their lines are cut. Twin: PageFloatsTests.swift.

import com.styleconverter.runtime.CorpusRun
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.FloatBand
import com.styleconverter.runtime.layout.FloatClearfix
import com.styleconverter.runtime.layout.FloatEdge
import com.styleconverter.runtime.layout.FloatFlowHost
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.layout.FloatFlowPlan
import com.styleconverter.runtime.layout.FloatFlowWalk
import com.styleconverter.runtime.layout.FloatItem
import com.styleconverter.runtime.layout.FloatItem.Kind
import com.styleconverter.runtime.layout.RootFloatFlow
import com.styleconverter.runtime.layout.RootFloatForest
import com.styleconverter.runtime.spacing.BlockMarginRun
import com.styleconverter.runtime.spacing.UaBlockEdgeContext
import com.styleconverter.runtime.typography.UAHeadingFoldGate
import com.styleconverter.runtime.typography.inline.LinePieces
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PageFloatsTest {

    private fun kinds(box: IRComponent) = box.children.orEmpty().map { FloatFlowItems.kind(it, box, emptyList()) }

    private fun all(box: IRComponent): List<IRComponent> = listOf(box) + box.children.orEmpty().flatMap(::all)

    private val left = Kind.Float(FloatEdge.LEFT)

    /** The capital E of `<span class="lead"><span class="cap">E</span>very morning…</span>` comes out of the span:
     *  a float, and behind it one anonymous block with the rest of the sentence. */
    @Test fun aDropCapInsideASpanIsAFloatOfTheParagraph() {
        val lead = PageExcerpts.root(PageFloatExcerpts.lead)
        assertTrue(lead.flowsAroundFloats)
        assertEquals(listOf(left, Kind.Block), kinds(lead))
        assertEquals("E", lead.children!![0]._text)
        // `font-variant` is none of the types the renderer hands down, and a capital looks the same without it.
        assertFalse(lead.children!![0].properties.any { it.type == "FontVariantCaps" })
    }

    /** What stands behind the capital can be cut into words, so that each line has its own room. */
    @Test fun theSentenceIsCutIntoWords() {
        val rest = PageExcerpts.root(PageFloatExcerpts.lead).children!![1]
        val plan = InlineRunPlan.resolve(rest.runs, rest.children)!!
        val pieces = LinePieces.of(plan, rest.children!!, rest.properties, rtl = false, always = true)!!
        assertTrue(pieces.size > 20)
        assertTrue(pieces[0].text.startsWith("very"))
        // One word alone: a paragraph draws it, lines beside a float need it all the same.
        val word = InlineRunPlan.Plan(listOf(InlineRunPlan.Entry.Text("Welcome!")), emptyList())
        assertNull(LinePieces.of(word, emptyList(), emptyList(), rtl = false))
        assertEquals(1, LinePieces.of(word, emptyList(), emptyList(), rtl = false, always = true)!!.size)
    }

    /** A basket: the photo floats, the words beside it are a formatting context of their own, in which the price
     *  floats right and the name goes around it. */
    @Test fun aPhotoAndAPrice() {
        val row = PageExcerpts.root(PageFloatExcerpts.basketLine)
        assertEquals(listOf(left, Kind.Box), kinds(row).take(2))
        val words = row.children!![1]
        assertTrue(words.flowsAroundFloats)
        assertEquals(Kind.Float(FloatEdge.RIGHT), kinds(words)[0])
        assertTrue(kinds(words).drop(1).all { it == Kind.Block })
    }

    /** §9.5: a flex row, a grid or a table is a box beside the float; a plain block only has shorter lines. */
    @Test fun aFormattingContextIsABox() {
        fun kind(display: String) = IRComponent(id = "b", name = "b", properties = listOf(IRProperty("Display", JsonPrimitive(display)))).let {
            FloatFlowItems.kind(it, IRComponent(id = "h", name = "h"), emptyList()) }
        for (display in listOf("FLEX", "GRID", "TABLE", "FLOW_ROOT")) assertEquals(display, Kind.Box, kind(display))
        assertEquals(Kind.Block, kind("BLOCK"))
    }

    /** The comment stands beside its photo, not under it. */
    @Test fun aCommentStandsBesideItsPhoto() {
        val comment = PageExcerpts.root(PageFloatExcerpts.comment)
        assertTrue(comment.flowsAroundFloats)
        assertEquals(listOf(left, Kind.Box), kinds(comment).take(2))
    }

    /** Floats and nothing else: the host places them, and wraps the row where it is full (round 6). */
    @Test fun aRowOfFloatedLinksIsAHost() {
        val row = PageExcerpts.root(PageFloatExcerpts.menuRow)
        val alone = IRComponent(id = "r", name = "r", children = row.children!!.take(4))
        assertTrue(FloatFlowHost.claim(alone, emptyList()) is FloatFlowHost.Answer.Claimed)
    }

    /** A block that keeps its old layout cannot tell the blocks in it about its floats, so they keep theirs too. */
    @Test fun noHostInsideABlockThatIsNone() {
        val outer = PageExcerpts.root(PageFloatExcerpts.clearInside)
        assertFalse(all(outer).any { it.flowsAroundFloats })
        // Alone, the inner block would be taken.
        assertTrue(FloatFlowHost.claim(outer.children!![1], emptyList()) is FloatFlowHost.Answer.Claimed)
    }

    /** CSS 2.1 §8.3.1: the margins of a host are counted as if its floats were not there. */
    @Test fun aFloatDoesNotKeepTwoMarginsApart() {
        val lead = PageExcerpts.root(PageFloatExcerpts.basketLine).children!![1]
        val within = UaBlockEdgeContext()
        assertNull(BlockMarginRun.sides(lead.children!![0], lead, within))
        assertNotNull(BlockMarginRun.sides(lead.children!![1], lead, within))
        val open = com.styleconverter.runtime.spacing.BlockMarginCollapse.HoistGates(false, false)
        val none = com.styleconverter.runtime.spacing.CollapsedMargin(0f, 0f)
        assertNull(BlockMarginRun.plan(lead, emptySet(), none, open, within).refusal)
        assertEquals("floated child", BlockMarginRun.plan(lead.copy(flowsAroundFloats = false), emptySet(), none, open, within).refusal)
    }

    /** `::after { content: ""; display: block; clear: both }` holds the floats of a container; a host does that itself. */
    @Test fun theClearfixGoesAndOtherGeneratedBoxesStay() {
        fun bag(text: String) = Json.parseToJsonElement(text) as JsonObject
        val fix = """"after":{"properties":{"content":"\"\"","display":"block","clear":"both"}}"""
        val old = """"after":{"properties":{"content":"\".\"","display":"block","height":"0","clear":"both","visibility":"hidden"}}"""
        assertNull(FloatClearfix.dropped(bag("{$fix}")))
        assertNull(FloatClearfix.dropped(bag("{$old}")))
        assertEquals(setOf("before"), FloatClearfix.dropped(bag("""{$fix,"before":{"content":"\"*\""}}"""))!!.keys)
    }

    /** `max-width: 40%` of a float counts from the block it floats in, with its margin (and its padding, as a content box). */
    @Test fun aLimitInPerCent() {
        fun px(type: String, v: Int) = IRProperty(type, Json.parseToJsonElement("""{"px":$v}"""))
        val most = IRProperty("MaxWidth", Json.parseToJsonElement("""{"type":"percentage","percentage":40}"""))
        val box = IRComponent(id = "f", name = "f", properties = listOf(most, px("MarginRight", 8), px("PaddingLeft", 10)))
        assertEquals(138.0, FloatFlowItems.limit(box, 300.0)!!, 0.01)
        val border = box.copy(properties = box.properties + IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")))
        assertEquals(128.0, FloatFlowItems.limit(border, 300.0)!!, 0.01)
        assertNull(FloatFlowItems.limit(box.copy(properties = listOf(px("MaxWidth", 40))), 300.0))
    }

    /** §10.3.3: `margin: 0 auto` puts a block in the middle of the host and a formatting context in the middle of the
     *  room beside the float (Chrome: 111 and 68 + 117 in a host of 342px). */
    @Test fun autoMarginsBesideAFloat() {
        fun at(kind: Kind): Double {
            val plan = FloatFlowPlan("h", listOf(FloatItem("f", left), FloatItem("b", kind, width = 120.0, side = 0.5)))
            return FloatFlowWalk.walk(plan, FloatBand(342.0)) { item, width, _ ->
                if (item.isFloat) FloatFlowWalk.Size(68.0, 40.0) else FloatFlowWalk.Size(width!!, 20.0) }.placed[1].x
        }
        assertEquals(111.0, at(Kind.Block), 0.02)
        assertEquals(145.0, at(Kind.Box), 0.02)
    }

    /** A heading with a float in it stays bold and large: its lines are anonymous blocks, nothing stacks. */
    @Test fun aHeadingWithAFloatKeepsItsFace() {
        val h = PageExcerpts.root(PageFloatExcerpts.lead).copy(_tag = "h2")
        assertFalse(UAHeadingFoldGate.standsDown(h, h.properties))
        assertTrue(UAHeadingFoldGate.standsDown(h.copy(flowsAroundFloats = false), h.properties))
    }

    /** An inline-block is a formatting context (CSS 2.1 §9.4.1): the float that is its first content stays in it. */
    @Test fun anInlineBlockKeepsItsFloat() {
        val lead = IRDocumentDecoder.decode(PageFloatExcerpts.lead)
        val span = lead.components.first { it.name == PageExcerpts.root(PageFloatExcerpts.lead).children!![1].children!![0].name }
        val boxed = lead.copy(components = lead.components.map {
            if (it.id == span.id) it.copy(properties = it.properties + IRProperty("Display", JsonPrimitive("INLINE_BLOCK"))) else it })
        assertFalse(SlotComposer.compose(boxed).single().children!!.any(FloatFlowItems::floats))
    }

    /** A float among the children of `<body>`: the whole page is one block, so the text beside it can pass several of them. */
    @Test fun anInformationBoxInTheBody() {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode(PageFloatExcerpts.infobox))
        val page = RootFloatFlow.rewrite(RootFloatForest.rewrite(roots))
        assertEquals(2, page.size)
        assertEquals("body-root", page[0].role)
        assertTrue(page[1].flowsAroundFloats)
        assertEquals(listOf(Kind.Float(FloatEdge.RIGHT), Kind.Block, Kind.Block), kinds(page[1]))
        // A body that lays its children out itself, and one with a line of its own, keep their roots.
        val flex = roots[0].copy(properties = listOf(IRProperty("Display", JsonPrimitive("FLEX"))))
        assertEquals(roots.size, RootFloatFlow.rewrite(listOf(flex) + roots.drop(1)).size)
        val word = roots[2].children!![0]
        assertEquals(roots.size + 1, RootFloatFlow.rewrite(roots + word).size)
    }

    /** Which scored documents the claim takes: a longer list needs a look at each new picture. */
    @Test fun theScoredDocumentsItTakes() {
        val documents = CorpusRun.documents()
        assumeTrue(CorpusRun.absentReason, documents.isNotEmpty())
        val taken = documents.filter { file ->
            val document = runCatching { IRDocumentDecoder.decode(file.readText()) }.getOrNull() ?: return@filter false
            val roots = SlotComposer.compose(document)
            assertFalse(file.name, RootFloatFlow.rewrite(RootFloatForest.rewrite(roots)).any { it.id.endsWith(RootFloatFlow.SUFFIX) })
            roots.flatMap(::all).any { it.flowsAroundFloats }
        }.map { it.name.removeSuffix(".json") }.toSet()
        val floats = "wpt__CSS2__floats-clear__"
        // Round 6: rows of floats alone are hosts too. Each of these was drawn before and after: no pixel changed.
        val (rows, others) = taken.partition { "-abspos-staticpos-" in it && "fallback" !in it }
        assertEquals(mapOf("css-flexbox" to 4, "css-grid" to 27), rows.groupingBy { it.split("__")[1] }.eachCount())
        // first-letter-003 was here until wave 60 read it without Chrome's used values on every box; its letter is alone there.
        assertEquals(setOf("wpt__css-pseudo__first-letter-002", "wpt__css-flexbox__align-self-016",
            "wpt__css-display__display-flow-root-001", "wpt__css-writing-modes__float-in-htb-in-vrl",
            "wpt__css-counter-styles__counter-style-at-rule__name-case-sensitivity",
            floats + "floats-bfc-003", floats + "adjoining-float-nested-forced-clearance-004",
            floats + "adjoining-float-nested-forced-clearance-003",
            floats + "clear-with-top-margin-after-cleared-empty-block",
            "wpt__css-flexbox__abspos__flex-abspos-staticpos-fallback-justify-content-001",
            "wpt__css-position__position-absolute-dynamic-relayout-004"), others.toSet())
    }
}
