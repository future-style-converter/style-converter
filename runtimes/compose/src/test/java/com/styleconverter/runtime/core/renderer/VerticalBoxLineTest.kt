package com.styleconverter.runtime.core.renderer

// Wave 58 (L5 U1) — a vertical line of words and inline blocks, on the recorded
// document of css-writing-modes/available-size-001 (tools/titan/runs/
// wave57-final). Swift twin: VerticalBoxLineTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalBoxLineTest {

    /** The orthogonal paragraph of the test: text, an inline block, text. */
    private fun host(): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$SIZE_001]}""")).first().children!!.last()

    @Test
    fun `words and the inline block become the children`() {
        val line = VerticalBoxLine.rewrite(host())!!
        // 4 words, the box, 3 words, 2 probes.
        assertEquals(10, line.children!!.size)
        assertNull(line._text)
        assertNull(line.runs)
        val codes = VerticalBoxLine.plan(line)!!.joinToString(" ") {
            (if (it.box) "b" else "w") + (if (it.spaceBefore) "+" else "")
        }
        assertEquals("w w+ w+ w+ b+ w+ w+ w+", codes)
        // Rewritten once: the result is no candidate again.
        assertNull(VerticalBoxLine.rewrite(line))
    }

    @Test
    fun `any other paragraph keeps its flow`() {
        val host = host()
        // Horizontal; no inline block.
        assertNull(VerticalBoxLine.rewrite(host.copy(properties = emptyList())))
        // rtl (wave 59): a line too, its first atom at the bottom.
        val rtl = VerticalBoxLine.plan(VerticalBoxLine.rewrite(
            host.copy(properties = host.properties + IRProperty("Direction", JsonPrimitive("RTL"))))!!)!!
        assertEquals(8, rtl.count { it.leftToRight == false })
        assertNull(VerticalBoxLine.rewrite(host.copy(children = null)))
        assertNull(VerticalBoxLine.plan(host))
    }

    @Test
    fun `lines break at the limit and stack from the right`() {
        val atoms = VerticalBoxLine.atoms(listOf(IRRun(text = "0 0 0 0 "), IRRun(child = "c"), IRRun(text = " 0 0 0")))
        val w = List(atoms.size) { 25.0 }
        val h = List(atoms.size) { 12.0 }
        // "0 0 0 0" is 84 px; the space and the box would end at 108.
        val rl = VerticalBoxLine.place(atoms, w, h, space = 12.0, limit = 96.0, rightToLeft = true)
        assertEquals(listOf(25, 72), listOf(rl.x[3], rl.y[3]))
        assertEquals(listOf(0, 0), listOf(rl.x[4], rl.y[4]))
        assertEquals(listOf(0, 72), listOf(rl.x[7], rl.y[7]))
        assertEquals(listOf(50, 96), listOf(rl.width, rl.height))
        val lr = VerticalBoxLine.place(atoms, w, h, space = 12.0, limit = 96.0, rightToLeft = false)
        assertEquals(listOf(0, 25), listOf(lr.x[0], lr.x[4]))
        // No limit: one line, as long as its content.
        val one = VerticalBoxLine.place(atoms, w, h, space = 12.0, limit = null, rightToLeft = true)
        assertEquals(listOf(25, 180), listOf(one.width, one.height))
        // Two words without white space between them never part.
        val glued = listOf(VerticalBoxLine.Atom(text = "a"), VerticalBoxLine.Atom(text = "b"))
        val stay = VerticalBoxLine.place(glued, w.take(2), h.take(2), space = 12.0, limit = 12.0, rightToLeft = true)
        assertEquals(listOf(0, 12), listOf(stay.x[1], stay.y[1]))
    }

    @Test
    fun `the renderer tries the line before the other vertical flows`() {
        var dir = File("").absoluteFile
        while (!File(dir, "runtimes/compose").isDirectory) dir = dir.parentFile!!
        val source = File(dir, "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        val at = source.indexOf("VerticalBoxLine.rewrite(component)")
        assertTrue(at >= 0)
        assertTrue(at < source.indexOf("VerticalInlineLine.of(component)"))
    }

    /** The limit the paragraph of [wire] reads, folded down from the test's root box. */
    private fun limit(wire: String): VerticalLineLimit.Limit {
        var box = SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$wire]}""")).first()
        var limit = VerticalLineLimit.Limit()
        while (box.runs == null) {
            limit = VerticalLineLimit.forChildren(
                VerticalLineLimit.contentLimitPx(box.properties), VerticalLineLimit.isScroller(box.properties), limit)
            box = box.children!!.last()
        }
        return limit
    }

    @Test
    fun `only the containing block and the nearest scroller limit the lines`() {
        // 001: the parent has a max-height. 003: a scroller's height, one auto box between.
        // 8ch at 20 px; without a device `ch` is half an em.
        assertEquals(80.0, limit(SIZE_001).px!!, 0.01)
        assertNull(limit(SIZE_003).parentPx)
        assertEquals(80.0, limit(SIZE_003).scrollerPx!!, 0.01)
        // 018: max-height 4ch under min-height 8ch (CSS 2.1 §10.7).
        assertEquals(80.0, limit(SIZE_018).px!!, 0.01)
        // 002 and 004: the sized box above does not scroll, so its limit is not the lines'.
        assertNull(limit(SIZE_002).px)
        assertNull(limit(SIZE_004).px)
    }

    @Test
    fun `the limit is the content height`() {
        fun px(type: String, v: Int) = IRProperty(type, buildJsonObject { put("px", v) })
        val sized = listOf(px("Height", 100), px("PaddingTop", 12), px("PaddingBottom", 8))
        // The padding stands outside a content-box height, inside a border-box one.
        assertEquals(100.0, VerticalLineLimit.contentLimitPx(sized)!!, 0.01)
        assertEquals(80.0, VerticalLineLimit.contentLimitPx(
            sized + IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")))!!, 0.01)
        // Outside a capture nothing is computed: the scope goes on unchanged.
        val above = VerticalLineLimit.Scope(children = VerticalLineLimit.Limit(parentPx = 7.0))
        assertEquals(above, VerticalLineLimit.publish(sized, above, capture = false))
        assertEquals(7.0, VerticalLineLimit.publish(sized, above, capture = true).own.px!!, 0.01)
    }

    @Test
    fun `a word breaks at its soft hyphen and shows a hyphen there`() {
        // css-text/hyphens/hyphens-vertical-001, first box: "hyphen&shy;ation".
        val box = SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$HYPHENS_SOFT]}""")).first()
        val line = VerticalBoxLine.rewrite(box)!!
        assertEquals(listOf("hyphen", "\u2010", "ation"), line.children!!.take(3).map { it._text })
        val atoms = VerticalBoxLine.plan(line)!!
        val h = listOf(58.0, 10.0, 48.0)
        val w = List(3) { 19.0 }
        // 86 px hold "hyphen" and its hyphen, not the whole word (106 px).
        val broken = VerticalBoxLine.place(atoms, w, h, 10.0, 86.0, rightToLeft = true)
        assertEquals(listOf(19, 58), listOf(broken.x[1], broken.y[1]))
        assertEquals(listOf(0, 0), listOf(broken.x[2], broken.y[2]))
        assertTrue(broken.hidden.isEmpty())
        // Room for the word: one line, no hyphen.
        val whole = VerticalBoxLine.place(atoms, w, h, 10.0, 110.0, rightToLeft = true)
        assertEquals(listOf(0, 58), listOf(whole.x[2], whole.y[2]))
        assertEquals(setOf(1), whole.hidden)
        // A second piece that would fit alone, but not with its hyphen, goes down.
        val three = VerticalBoxLine.atoms(listOf(IRRun(text = "a\u00ADb\u00ADc")))
        val at = VerticalBoxLine.place(three, List(5) { 19.0 }, listOf(20.0, 10.0, 20.0, 10.0, 20.0),
            10.0, 45.0, rightToLeft = false)
        assertEquals(listOf(19, 0, 19, 20), listOf(at.x[2], at.y[2], at.x[4], at.y[4]))
        // `hyphens: none`: no break opportunity (css-text-3 §5.3).
        assertNull(VerticalBoxLine.rewrite(box.copy(properties = box.properties.filter { it.type != "Hyphens" } +
            IRProperty("Hyphens", JsonPrimitive("NONE")))))
    }

    @Test
    fun `a forced break starts a new line`() {
        // css-text/hyphens/hyphens-vertical-001, second box: "hyphen‐<br>ation".
        val box = SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$HYPHENS_BR]}""")).first()
        val line = VerticalBoxLine.rewrite(box)!!
        // Two words and the probes; the `<br>` is in the plan, not a child.
        assertEquals(4, line.children!!.size)
        val atoms = VerticalBoxLine.plan(line)!!
        assertEquals(listOf(false, true), atoms.map { it.breakBefore })
        val at = VerticalBoxLine.place(atoms, listOf(19.0, 19.0), listOf(67.0, 48.0), 10.0, 86.0, rightToLeft = true)
        assertEquals(listOf(19, 0, 0, 0), listOf(at.x[0], at.y[0], at.x[1], at.y[1]))
        assertEquals(listOf(38, 67), listOf(at.width, at.height))
        // White space around the break collapses away; an empty line is not modelled.
        val spaced = VerticalBoxLine.atoms(
            listOf(IRRun(text = "a "), IRRun(child = "br"), IRRun(text = " b")), setOf("br"))
        assertEquals(listOf(false, false), spaced.map { it.spaceBefore })
        assertTrue(VerticalBoxLine.atoms(listOf(IRRun(child = "br"), IRRun(text = "b")), setOf("br")).isEmpty())
    }

    private companion object {
        const val SIZE_001 = """
{"id":"wpt__css-writing-modes__available-size-001__1-344","name":"wpt__css-writing-modes__available-size-001__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"MaxHeight","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingLeft","data":{"px":0}}]},
{"id":"available-size-001__1__0-345","name":"available-size-001__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"original":{"v":1,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-001__1-344"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
{"id":"available-size-001__1__1-346","name":"available-size-001__1__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"wpt__css-writing-modes__available-size-001__1-344"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-001__1__1__0"},{"text":" 0 0 0"}]}},
{"id":"available-size-001__1__1__0-347","name":"available-size-001__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-001__1__1-346"},"text":"0","meta":{"sourceTag":"span"}}
"""
        /** available-size-018 (max-height 4ch, min-height 8ch, no padding). */
        const val SIZE_018 = """
{"id":"wpt__css-writing-modes__available-size-018__1-400","name":"wpt__css-writing-modes__available-size-018__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"MaxHeight","data":{"type":"length","original":{"v":4,"u":"CH"}}},{"type":"MinHeight","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"}]},
{"id":"available-size-018__1__0-401","name":"available-size-018__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Left","data":{"px":0}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-018__1-400"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
{"id":"available-size-018__1__1-402","name":"available-size-018__1__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"wpt__css-writing-modes__available-size-018__1-400"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-018__1__1__0"},{"text":" 0 0 0"}]}},
{"id":"available-size-018__1__1__0-403","name":"available-size-018__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-018__1__1-402"},"text":"0","meta":{"sourceTag":"span"}}
"""
        const val SIZE_002 = """
{"id":"wpt__css-writing-modes__available-size-002__1-349","name":"wpt__css-writing-modes__available-size-002__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"MaxHeight","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"}]},
{"id":"available-size-002__1__0-350","name":"available-size-002__1__0","properties":[],"slot":{"parent":"wpt__css-writing-modes__available-size-002__1-349"}},
{"id":"available-size-002__1__0__0-351","name":"available-size-002__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Left","data":{"px":0}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"available-size-002__1__0-350"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
{"id":"available-size-002__1__0__1-352","name":"available-size-002__1__0__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"available-size-002__1__0-350"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-002__1__0__1__0"},{"text":" 0 0 0"}]}},
{"id":"available-size-002__1__0__1__0-353","name":"available-size-002__1__0__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-002__1__0__1-352"},"text":"0","meta":{"sourceTag":"span"}}
"""
        const val SIZE_003 = """
{"id":"wpt__css-writing-modes__available-size-003__1-355","name":"wpt__css-writing-modes__available-size-003__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"Height","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"Width","data":{"type":"length","px":300}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingLeft","data":{"px":0}}]},
{"id":"available-size-003__1__0-356","name":"available-size-003__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"original":{"v":1,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-003__1-355"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
{"id":"available-size-003__1__1-357","name":"available-size-003__1__1","properties":[{"type":"PaddingBottom","data":{"original":{"v":2,"u":"CH"}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-003__1-355"}},
{"id":"available-size-003__1__1__0-358","name":"available-size-003__1__1__0","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"available-size-003__1__1-357"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-003__1__1__0__0"},{"text":" 0 0 0"}]}},
{"id":"available-size-003__1__1__0__0-359","name":"available-size-003__1__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-003__1__1__0-358"},"text":"0","meta":{"sourceTag":"span"}}
"""
        const val SIZE_004 = """
{"id":"wpt__css-writing-modes__available-size-004__1-361","name":"wpt__css-writing-modes__available-size-004__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"Height","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"Width","data":{"type":"length","px":300}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"}]},
{"id":"available-size-004__1__0-362","name":"available-size-004__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Left","data":{"px":0}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-004__1-361"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
{"id":"available-size-004__1__1-363","name":"available-size-004__1__1","properties":[{"type":"PaddingBottom","data":{"original":{"v":2,"u":"CH"}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-004__1-361"}},
{"id":"available-size-004__1__1__0-364","name":"available-size-004__1__1__0","properties":[{"type":"PaddingBottom","data":{"original":{"v":2,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"available-size-004__1__1-363"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-004__1__1__0__0"},{"text":" 0 0 0"}]}},
{"id":"available-size-004__1__1__0__0-365","name":"available-size-004__1__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-004__1__1__0-364"},"text":"0","meta":{"sourceTag":"span"}}
"""
        /** The first box of the same document. */
        const val HYPHENS_SOFT = """
{"id":"wpt__css-text__hyphens__hyphens-vertical-001__1-385","name":"wpt__css-text__hyphens__hyphens-vertical-001__1","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["monospace"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Hyphens","data":"MANUAL"},{"type":"Width","data":{"type":"length","original":{"v":3,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":9,"u":"CH"}}}],"text":"hyphen\u00adation","meta":{"role":"ws-after"}}
"""
        const val HYPHENS_BR = """
{"id":"wpt__css-text__hyphens__hyphens-vertical-001__2-386","name":"wpt__css-text__hyphens__hyphens-vertical-001__2","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["monospace"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Hyphens","data":"MANUAL"},{"type":"Width","data":{"type":"length","original":{"v":3,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":9,"u":"CH"}}}],"text":"hyphen\u2010ation","meta":{"runs":[{"text":"hyphen\u2010"},{"child":"hyphens__hyphens-vertical-001__2__0"},{"text":"ation"}]}},
{"id":"hyphens__hyphens-vertical-001__2__0-387","name":"hyphens__hyphens-vertical-001__2__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-text__hyphens__hyphens-vertical-001__2-386"},"meta":{"sourceTag":"br","role":"line-break"}}
"""
    }
}
