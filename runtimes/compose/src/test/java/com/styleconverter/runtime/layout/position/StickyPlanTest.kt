package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.variables.LengthShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 63: what a page reads about its sticky boxes: the box they stay in, the part they stay visible in, their insets,
 * margins and levels, and each reason why one does not stick. The numbers of the shift are StickyShiftTest's.
 */
class StickyPlanTest {

    private fun p(type: String, data: String) = """{"type":"$type","data":$data}"""
    private fun word(type: String, value: String) = p(type, "\"$value\"")
    private fun px(type: String, n: Number) = p(type, """{"px":$n}""")
    private val sticky = word("Position", "STICKY")
    private val top = px("Top", 0)

    private fun box(id: String, vararg properties: String, parent: String? = null, tag: String? = null, role: String? = null, media: String? = null): String {
        val meta = listOfNotNull(tag?.let { "\"sourceTag\":\"$it\"" }, role?.let { "\"role\":\"$it\"" })
        return """{"id":"$id","name":"$id"""" + (if (meta.isEmpty()) "" else ""","meta":{${meta.joinToString()}}""") +
            ""","properties":[${properties.joinToString()}]""" + (media?.let { ""","media":[$it]""" } ?: "") +
            (parent?.let { ""","slot":{"parent":"$it"}""" } ?: "") + "}"
    }

    private fun plan(vararg boxes: String, scrolls: Boolean = true, holds: (String) -> Boolean = { false }): StickyPlan? {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${boxes.joinToString()}]}"""))
        val force = PlacedInForce(holds = holds)
        val inForce = roots.map(force::tree)
        return StickyPlan.of(inForce, PagePlacement.rewrite(inForce), LengthShare.Page(360f, 600f), scrolls, holds = holds)
    }

    private fun StickyPlan?.only() = this!!.boxes.values.single()
    private fun reason(vararg boxes: String) = plan(*boxes)!!.also { assertEquals(emptySet<String>(), it.boxes.keys) }.refused.values.single()

    // ── the box it stays in ──

    @Test
    fun `it stays in its parent, and at the top level in the body`() {
        assertEquals(StickyLimit.Block("card"), plan(box("card"), box("head", sticky, top, parent = "card")).only().limit)
        assertEquals(StickyLimit.Body, plan(box("body", role = "body-root"), box("head", sticky, top)).only().limit)
    }

    @Test
    fun `boxes without a box of their own hold nothing`() {
        for (thin in listOf(box("thin", word("Display", "CONTENTS"), word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN"), parent = "card"), box("thin", parent = "card", tag = "span"))) {
            val held = plan(box("card"), thin, box("head", sticky, top, word("Display", "BLOCK"), parent = "thin")).only()
            assertEquals(StickyLimit.Block("card"), held.limit)
            assertEquals(StickyScroller.Page, held.scroller)
        }
    }

    /** The runtime puts a line with a box in it into a box of its own, and what stands beside a float into a strip. */
    @Test
    fun `a box the runtime made holds nothing, whatever its id, and a box of the document does`() {
        for (id in listOf("tag-line", "market-place", "a-clamp", "b-line-item", "a#b", "card#line", "card#content"))
            assertEquals(id, StickyLimit.Block(id), plan(box("card"), box(id, parent = "card"), box("head", sticky, top, parent = id)).only().limit)
        val head = com.styleconverter.runtime.core.ir.IRComponent(id = "head", name = "head")
        val line = com.styleconverter.runtime.core.ir.AnonymousLine.line(head, listOf(head), null, null, null)
        assertEquals(StickyLimit.Block("card"), StickyLimit.of(head, listOf(head.copy(id = "card"), line)))
    }

    /** Chrome 155: the item goes on through the other rows, to the end of the grid. */
    @Test
    fun `a grid item stays in its grid, not in its area`() {
        val grid = box("grid", word("Display", "GRID"))
        assertEquals(StickyLimit.Block("grid"), plan(grid, box("item", sticky, top, parent = "grid")).only().limit)
        fun shift(box: Float, blockMin: Float, scroll: Float, top: Float?, bottom: Float?) =
            StickyShift.of(box, 40f, 0f, 0f, blockMin, blockMin + 800f, scroll, scroll + 600f, top, bottom, false)
        assertEquals("row 1 of two rows of 400, scrolled 500", 500f, shift(0f, 0f, 500f, 0f, null), 0.01f)
        assertEquals("row 2 at rest, the grid at 300", -140f, shift(700f, 300f, 0f, null, 0f), 0.01f)
    }

    // ── what is visible ──

    @Test
    fun `hidden is a scroll container and clip is none`() {
        fun scroller(vararg overflow: String) = plan(box("card", *overflow), box("in", parent = "card"), box("head", sticky, top, parent = "in")).only().scroller
        assertEquals(StickyScroller.Area("card"), scroller(word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN")))
        assertEquals("visible beside it counts", StickyScroller.Area("card"), scroller(word("OverflowX", "HIDDEN")))
        assertEquals(StickyScroller.Page, scroller(word("OverflowX", "CLIP"), word("OverflowY", "CLIP")))
        assertEquals(StickyScroller.Page, scroller())
        assertEquals("a table cannot scroll", StickyScroller.Page, scroller(word("Display", "TABLE"), word("OverflowX", "AUTO"), word("OverflowY", "AUTO")))
        assertEquals("but it cuts", StickyScroller.Area("card"), scroller(word("Display", "TABLE"), word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN")))
        assertEquals("nor can a phrase", StickyScroller.Page, scroller(word("Display", "INLINE"), word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN")))
    }

    @Test
    fun `the overflow of the body is the page's`() {
        assertEquals(StickyScroller.Page, plan(box("body", word("OverflowX", "HIDDEN"), role = "body-root"), box("head", sticky, top)).only().scroller)
    }

    @Test
    fun `in a fixed box that stays on screen the window counts`() {
        val head = box("head", sticky, top, parent = "bar")
        assertEquals(StickyScroller.Window, plan(box("bar", word("Position", "FIXED"), top), head).only().scroller)
        assertEquals("one without an inset scrolls with the page", StickyScroller.Page, plan(box("bar", word("Position", "FIXED")), head).only().scroller)
    }

    /** css-position-3 §2.1: an absolute panel counts from its containing block, and a static `overflow: hidden` between the two does not hold it. */
    @Test
    fun `the scroller is found along the containing blocks`() {
        val hidden = arrayOf(word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN"))
        val turn = p("Transform", """{"type":"functions","list":[{"fn":"rotate","a":{"deg":5}}]}""")
        fun scroller(outer: Array<String>, between: Array<String>, panel: String) = plan(box("outer", *outer), box("between", *between, parent = "outer"),
            box("panel", word("Position", panel), parent = "between"), box("head", sticky, top, parent = "panel")).only().scroller
        val relative = word("Position", "RELATIVE")
        assertEquals("absolute, past it to the page", StickyScroller.Page, scroller(arrayOf(), hidden, "ABSOLUTE"))
        assertEquals("absolute, past it to the box it counts from", StickyScroller.Area("outer"), scroller(hidden + relative, hidden, "ABSOLUTE"))
        assertEquals("it counts from this one", StickyScroller.Area("between"), scroller(arrayOf(), hidden + relative, "ABSOLUTE"))
        assertEquals("from a transformed one as well", StickyScroller.Area("between"), scroller(arrayOf(), hidden + turn, "ABSOLUTE"))
        assertEquals("a fixed one from no relative box", StickyScroller.Page, scroller(arrayOf(), hidden + relative, "FIXED"))
        assertEquals("but from a transformed one", StickyScroller.Area("between"), scroller(arrayOf(), hidden + turn, "FIXED"))
        assertEquals("in the flow nothing is passed", StickyScroller.Area("between"), scroller(arrayOf(), hidden, "RELATIVE"))
    }

    // ── insets and margins ──

    private fun StickyInset?.at(room: Float) = this?.of(room)

    @Test
    fun `px, percent, calc and page units, of what is visible`() {
        val insets = plan(box("head", sticky, p("Top", "25"), p("Bottom", """{"expr":"calc(10% + 8px)"}"""), p("Left", """{"original":{"v":10,"u":"VW"}}"""), word("Right", "auto"))).only().insets
        assertEquals(150f, insets.top.at(600f)!!, 0.01f)
        assertEquals(68f, insets.bottom.at(600f)!!, 0.01f)
        assertEquals(36f, insets.left.at(100f)!!, 0.01f)
        assertNull(insets.right)
        assertEquals("another room", 50f, insets.top.at(200f)!!, 0.01f)
    }

    /** css-variables-1 §3: invalid when it is computed, so as if the inset was not there. The others count. */
    @Test
    fun `an inset by a variable without a value is auto`() {
        val lost = p("Bottom", """{"expr":"var(--none)"}""")
        val insets = plan(box("head", sticky, top, lost)).only().insets
        assertNotNull(insets.top); assertNull(insets.bottom)
        assertNull("without any other it never moves", plan(box("head", sticky, lost)))
    }

    /** It counts once and for the page: PositionApplier offsets no sticky box. */
    @Test
    fun `the inset of a state replaces the side it names`() {
        val insets = plan(box("head", sticky, top, px("Left", 3))).only().insets
        val state = insets.with(listOf(com.styleconverter.runtime.core.ir.IRProperty("Top", kotlinx.serialization.json.Json.parseToJsonElement("""{"px":20}"""))))
        assertEquals(20f, state.top.at(100f)!!, 0f); assertEquals(3f, state.left.at(100f)!!, 0f)
        assertEquals(insets, insets.with(emptyList()))
    }

    /** css-logical-1 §4.1: by the box's own writing mode. */
    @Test
    fun `the logical sides of a box with vertical lines of its own`() {
        fun side(type: String, vararg own: String) = plan(box("head", sticky, px(type, 5), *own)).only().insets
            .let { listOfNotNull("top".takeIf { _ -> it.top != null }, "right".takeIf { _ -> it.right != null }, "bottom".takeIf { _ -> it.bottom != null }, "left".takeIf { _ -> it.left != null }) }
        val rl = word("WritingMode", "VERTICAL_RL")
        assertEquals(listOf("right"), side("InsetBlockStart", rl)); assertEquals(listOf("left"), side("InsetBlockStart", word("WritingMode", "VERTICAL_LR")))
        assertEquals(listOf("top"), side("InsetInlineStart", rl)); assertEquals(listOf("bottom"), side("InsetInlineStart", rl, word("Direction", "RTL")))
        assertEquals(listOf("top"), side("InsetBlockStart")); assertEquals(listOf("left"), side("InsetInlineStart"))
    }

    @Test
    fun `the inline start follows the box, who wins follows its block`() {
        val start = px("InsetInlineStart", 5)
        val rtl = word("Direction", "RTL")
        val inherited = plan(box("card", rtl), box("side", sticky, start, parent = "card")).only()
        assertNotNull(inherited.insets.right); assertNull(inherited.insets.left); assertEquals(true, inherited.fromRight)
        val turned = plan(box("card", rtl), box("side", sticky, start, word("Direction", "LTR"), parent = "card")).only()
        assertNotNull(turned.insets.left); assertNull(turned.insets.right); assertEquals(true, turned.fromRight)
        assertEquals("the body beside its blocks counts", true, plan(box("body", rtl, role = "body-root"), box("side", sticky, start)).only().fromRight)
    }

    @Test
    fun `margins by css, the browser's own ones too`() {
        val said = plan(box("head", sticky, top, px("MarginTop", -10), p("MarginBottom", "\"auto\""), p("MarginLeft", "10"))).only().margins.of(200f)
        assertEquals(listOf(-10f, 0f, 20f), listOf(said.top.value, said.bottom.value, said.left.value))
        val sheet = plan(box("head", sticky, top, px("MarginTop", 3), tag = "p")).only().margins.of(200f)
        assertEquals(listOf(3f, 16f), listOf(sheet.top.value, sheet.bottom.value))
        val quote = plan(box("head", sticky, top, tag = "blockquote")).only().margins.of(200f)
        assertEquals("at the sides too", listOf(40f, 40f), listOf(quote.left.value, quote.right.value))
    }

    @Test
    fun `a media block makes it stick, with the margin it says`() {
        val head = box("head", top, media = """{"query":"(max-width: 600px)","properties":[$sticky,${px("MarginBottom", 7)}]}""")
        assertNull(plan(head))
        assertEquals(7f, plan(head, holds = { true }).only().margins.of(100f).bottom.value, 0f)
    }

    // ── the body ──

    @Test
    fun `what the body says about its own box`() {
        val head = box("head", sticky, top)
        fun body(vararg p: String) = plan(box("body", *p, role = "body-root"), head)!!.body
        assertEquals(listOf(null, true, true), body().run { listOf(height, leavesTop, leavesBottom) })
        assertEquals(listOf(590f, false, true), body(p("Height", """{"original":{"v":100,"u":"VH"}}"""), px("PaddingTop", 10)).run { listOf(height, leavesTop, leavesBottom) })
        assertEquals(null, body(p("Height", """{"type":"percentage","value":100}""")).height)
        // The margins of items do not leave a flex box (css-flexbox-1 §4.2).
        assertEquals(listOf(false, false), body(word("Display", "FLEX")).run { listOf(leavesTop, leavesBottom) })
    }

    // ── levels ──

    @Test
    fun `levels only beside a sticky box`() {
        val levels = plan(box("head", sticky, top), box("plain"), box("card", word("Position", "RELATIVE")), box("faded", p("Opacity", """{"alpha":0.5}""")),
            box("high", word("Position", "RELATIVE"), p("ZIndex", """{"value":3}""")), box("else"), box("deep", word("Position", "RELATIVE"), parent = "else"))!!.levels
        assertEquals(mapOf("head" to 0.5f, "card" to 0.5f, "faded" to 0.5f, "high" to 3f), levels)
    }

    /** A box that is painted as a whole, with the sticky one deeper in it, matters where it can lie on another. */
    @Test
    fun `levels beside a moved box with a sticky one in it`() {
        fun levels(look: Array<String>, vararg next: String) = plan(box("w", *look), box("p", parent = "w"), box("h", sticky, top, parent = "p"), box("a", *next))!!.levels.filterKeys { it != "h" }
        val relative = word("Position", "RELATIVE")
        assertEquals(mapOf("w" to 0.5f), levels(arrayOf(p("Transform", """{"type":"functions","list":[{"fn":"translateY","y":{"px":50}}]}"""))))
        assertEquals(mapOf("w" to 0.5f), levels(arrayOf(relative, px("Top", 30))))
        assertEquals(mapOf("w" to 0.5f), levels(arrayOf(relative), px("MarginTop", -30)))
        assertEquals("nothing can overlap", emptyMap<String, Float>(), levels(arrayOf(relative), px("MarginTop", 30)))
        assertEquals("plain: painted under what is positioned", emptyMap<String, Float>(), levels(arrayOf(px("MarginTop", -30))))
        assertEquals("painted by its layer", emptyMap<String, Float>(), levels(arrayOf(word("Position", "ABSOLUTE"), px("Top", 30))))
    }

    /** css-display-3 §2.5: a wrapper with `display: contents` has no box, so what stands beside it stands beside the boxes in it. */
    @Test
    fun `a wrapper without a box at the top level is not between the boxes`() {
        fun page(vararg boxes: String) = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${boxes.joinToString()}]}"""))
        val thin = word("Display", "CONTENTS")
        val roots = page(box("outer", thin), box("wrap", thin, parent = "outer"), box("head", sticky, top, parent = "wrap"), box("card", word("Position", "RELATIVE"), parent = "outer"), box("main"))
        assertEquals("Compose orders children of one parent", listOf("head", "card", "main"), PagePlacement.rewrite(roots).map { it.id })
        val still = page(box("wrap", thin), box("card", parent = "wrap"))
        assertEquals("a page without a sticky box is left as it is", listOf("wrap"), PagePlacement.rewrite(still, mayStick = false).map { it.id })
        // Words stand on lines with what is beside them, so this one keeps its box, at the level of what is in it.
        val boxes = arrayOf(box("wrap", thin), box("word", parent = "wrap", tag = "b"), box("head", sticky, top, parent = "wrap"), box("main"))
        val mixed = page(*boxes)
        assertEquals(listOf("wrap", "main"), PagePlacement.rewrite(mixed).map { it.id })
        assertEquals(listOf(0.5f, null), mixed.map(plan(*boxes)!!::level))
        assertNull("no box, nothing to move", plan(box("wrap", thin, sticky, top), box("card", parent = "wrap")))
    }

    /** `head` stands in the grid beside the caption (TableCaptionWrapper), and the plain cells of that grid with it. */
    @Test
    fun `the grid beside a caption is no higher than the caption`() {
        val plan = plan(box("t", word("Display", "TABLE")), box("cap", sticky, top, word("Display", "TABLE_CAPTION"), parent = "t"), box("head", sticky, top, word("Display", "TABLE_HEADER_GROUP"), parent = "t"))!!
        fun made(id: String) = com.styleconverter.runtime.core.ir.IRComponent(id = id, name = id, children = listOf(com.styleconverter.runtime.core.ir.IRComponent(id = "head", name = "head")))
        assertNull(plan.level(made("t#grid")))
        assertEquals("another box the runtime made is as high as what is in it", 0.5f, plan.level(made("t#line")))
    }

    @Test
    fun `boxes painted on the wrong side are counted`() {
        val head = box("head", sticky, top); val main = box("main"); val card = box("card", word("Position", "RELATIVE"), parent = "main")
        assertEquals("a card in a later plain block is drawn again", 0, plan(head, main, card)!!.misplaced)
        assertEquals("not out of columns", 1, plan(head, box("main", p("ColumnCount", """{"type":"number","value":2}""")), card)!!.misplaced)
        assertEquals("not a part of a line", 1, plan(head, main, box("word", word("Position", "RELATIVE"), parent = "main", tag = "span"))!!.misplaced)
        assertEquals("a box with `overflow: auto` does not scroll in itself here", 0, plan(head, box("main", word("Display", "FLEX"), word("OverflowX", "AUTO")), card)!!.misplaced)
    }

    // ── transforms ──

    @Test
    fun `the transformed boxes round it, what holds it and what scrolls it, from the inside out`() {
        val turn = p("Transform", """{"type":"functions","list":[{"fn":"rotate","a":{"deg":5}}]}""")
        val still = p("Transform", """{"type":"functions","list":[{"fn":"rotate","a":{"deg":0}}]}""")
        val hidden = arrayOf(word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN"))
        val all = plan(box("a", turn), box("b", turn, *hidden, parent = "a"), box("c", still, parent = "b"), box("d", turn, parent = "c"), box("head", sticky, top, turn, parent = "d")).only().frames
        assertEquals(listOf("d", "b", "a"), all.own)
        assertEquals(listOf("d", "b", "a"), all.limit)
        assertEquals("the scroller's own is one of them", listOf("b", "a"), all.scroller)
        assertEquals(emptyList<String>(), plan(box("card"), box("head", sticky, top, turn, parent = "card")).only().frames.own)
        assertEquals("without a box nothing is turned", emptyList<String>(), plan(box("card"), box("thin", turn, word("Display", "CONTENTS"), parent = "card"), box("head", sticky, top, parent = "thin")).only().frames.own)
    }

    // ── not at all ──

    @Test
    fun `without a sticky box there is no plan`() {
        assertNull(plan(box("a"), box("b", word("Position", "RELATIVE"), top)))
        assertNull("without an inset it never moves", plan(box("head", sticky)))
        assertNull(plan(box("head", sticky, word("Top", "auto"))))
        assertNull("a hidden box is none", plan(box("head", sticky, top, word("Display", "NONE"))))
    }

    @Test
    fun `each reason to stay`() {
        val head = box("head", sticky, top, parent = "card")
        assertEquals(StickyRefusal.IN_A_LINE, reason(box("card"), box("word", sticky, top, parent = "card", tag = "span")))
        assertNotNull("an item of a flex box is a block", plan(box("card", word("Display", "FLEX")), box("word", sticky, top, parent = "card", tag = "span")).only())
        assertEquals(StickyRefusal.IN_COLUMNS, reason(box("card", p("ColumnCount", """{"type":"number","value":2}""")), head))
        val none = word("Display", "CONTENTS")
        assertNotNull("without a box there are no columns", plan(box("card", none, p("ColumnCount", """{"type":"number","value":2}""")), head).only())
        assertNotNull("and no depth", plan(box("card", none, p("Perspective", """{"type":"length","px":500}""")), head).only())
        assertEquals("its children get this from it", StickyRefusal.VERTICAL, reason(box("card", none, word("WritingMode", "VERTICAL_RL")), head))
        assertEquals(StickyRefusal.VERTICAL, reason(box("card", word("WritingMode", "VERTICAL_RL")), head))
        assertNotNull("its own lines do not matter", plan(box("head", sticky, top, word("WritingMode", "VERTICAL_RL"))).only())
        assertEquals("the order of the reasons, not of the boxes", StickyRefusal.IN_COLUMNS,
            reason(box("far", p("Zoom", """{"type":"number","value":2}""")), box("card", p("ColumnCount", """{"type":"number","value":2}"""), parent = "far"), head))
        assertEquals(StickyRefusal.ZOOM, reason(box("card", p("Zoom", """{"type":"number","value":2}""")), head))
        assertEquals(StickyRefusal.SPACE, reason(box("card", p("Perspective", """{"type":"length","px":500}""")), head))
        fun turn(fn: String, n: Int) = p("Transform", """{"type":"functions","list":[{"fn":"$fn","a":{"deg":$n}}]}""")
        assertEquals(StickyRefusal.SPACE, reason(box("card", turn("rotateX", 5)), head))
        assertNotNull("in the plane it only changes the picture", plan(box("card", turn("rotate", 5)), head).only())
        assertNotNull("its own moves with it", plan(box("head", sticky, top, turn("rotate", 5))).only())
        assertEquals("an absolute box would lose its corner", StickyRefusal.TABLE, reason(box("t", tag = "table"), box("r", sticky, top, parent = "t", tag = "tr"),
            box("h", parent = "r", tag = "th"), box("badge", word("Position", "ABSOLUTE"), top, parent = "h")))
        fun row(vararg inner: String) = arrayOf(box("t", tag = "table"), box("r", sticky, top, parent = "t", tag = "tr"), box("h", parent = "r", tag = "th"),
            box("in", *inner, parent = "h"), box("badge", word("Position", "ABSOLUTE"), top, parent = "in"))
        assertNotNull("a transformed box in it holds the absolute one", plan(*row(turn("rotate", 1))).only())
        assertNotNull("a filtered one too", plan(*row(p("Filter", """[{"fn":"grayscale","v":100}]"""))).only())
        assertEquals("a plain one does not", StickyRefusal.TABLE, reason(*row()))
        assertEquals(StickyRefusal.UNREADABLE, reason(box("head", sticky, p("Top", """{"anchor":"bottom"}"""))))
    }

    @Test
    fun `a box that the rewrites lost is refused and not silent`() {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${box("head", sticky, top)}]}"""))
        assertEquals(mapOf("head" to StickyRefusal.NO_BOX), StickyPlan.of(roots, emptyList(), LengthShare.Page(360f, 600f), scrolls = true)!!.refused)
    }

    @Test
    fun `where the app scrolls all of them stay, with one reason`() {
        val all = plan(box("head", sticky, top), box("card", word("WritingMode", "VERTICAL_RL")), box("foot", sticky, px("Bottom", 0), parent = "card"), scrolls = false)!!
        assertEquals(emptySet<String>(), all.boxes.keys)
        assertEquals("2 sticky box(es) stay at their normal place: the app scrolls, the page does not know where", StickyRefusal.line(all.refused.values))
        assertEquals("3 sticky box(es) stay at their normal place: transform, zoom", StickyRefusal.line(listOf("zoom", "transform", "zoom")))
        assertNull(StickyRefusal.line(emptyList()))
    }
}
