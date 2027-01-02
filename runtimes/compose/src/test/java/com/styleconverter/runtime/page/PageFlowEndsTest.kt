package com.styleconverter.runtime.page

// Wave 64: where a line and a block of floats end. Twin: PageFlowEndsTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.HungFloats
import com.styleconverter.runtime.typography.inline.InlineRunFold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageFlowEndsTest {

    private fun tree(vararg components: String): List<IRComponent> = SlotComposer.compose(
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${components.joinToString()}]}"""))

    private fun box(id: String, parent: String? = null, properties: String = "", text: String? = null, tag: String = "div") =
        """{"id":"$id","name":"$id","meta":{"sourceTag":"$tag"},${text?.let { "\"text\":\"$it\"," } ?: ""}"properties":[$properties]${parent?.let { ",\"slot\":{\"parent\":\"$it\"}" } ?: ""}}"""

    private fun p(type: String, word: String) = """{"type":"$type","data":"$word"}"""
    private val left = p("Float", "LEFT")
    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)

    private fun words(host: IRComponent): String? {
        val plan = InlineRunPlan.resolve(host.runs, host.children) ?: return null
        return (InlineRunFold.fold(plan.entries, host.children.orEmpty(), host.properties, host.lang) as? InlineRunFold.Outcome.Folded)?.text
    }

    /** `<b>words</b><br>` before a block: the break ends the line of the words (css-text-4 §4.1); a second one is an empty line. */
    @Test fun `a break at the end of a line makes no empty line`() {
        fun line(vararg breaks: String) = tree(box("a"), box("b", "a", text = "words", tag = "b"), *breaks.map { box(it, "a", tag = "br") }.toTypedArray(), box("p", "a", text = "x"))
            .flatMap(::all).firstNotNullOf(::words)
        assertEquals("words", line("br"))
        assertEquals("words\n", line("br", "br2"))
    }

    /** A legend is a block (HTML §15.3.13): the labels behind it share a line, each with its radio button. */
    @Test fun `the labels of a fieldset stand on one line`() {
        fun label(id: String) = listOf("""{"id":"$id","name":"$id","text":"New","meta":{"sourceTag":"label","runs":[{"child":"$id-in"},{"text":" New"}]},"properties":[],"slot":{"parent":"set"}}""",
            """{"id":"$id-in","name":"$id-in","meta":{"sourceTag":"input","attrs":{"type":"radio"}},"properties":[],"slot":{"parent":"$id"}}""")
        val set = tree(box("set", tag = "fieldset"), box("l", "set", text = "Level", tag = "legend"), *(label("a") + label("b")).toTypedArray()).single()
        assertEquals(listOf("l", "a#line"), set.children!!.map { it.id })
        assertEquals(listOf("a", "b"), set.children!![1].children!!.map { it.id })
    }

    /** What Rails and ASP.NET write before a checkbox: it has no box, and the line around it stays one line. */
    @Test fun `a hidden input leaves the line that names it`() {
        val label = tree("""{"id":"a","name":"a","meta":{"sourceTag":"label","runs":[{"child":"h"},{"child":"b"},{"text":" I agree"}]},"properties":[]}""",
            """{"id":"h","name":"h","meta":{"sourceTag":"input","attrs":{"type":"hidden"}},"properties":[],"slot":{"parent":"a"}}""", box("b", "a", text = "Yes", tag = "b")).single()
        assertEquals(listOf("b"), label.children!!.map { it.id })
        assertEquals(listOf("b", null), label.runs!!.map { it.child })
        assertEquals("Yes I agree", words(label))
    }

    /** The rules above are only as good as the places that ask them; no test here draws. */
    @Test fun `the renderer asks for the marks and the shares`() {
        val renderer = java.io.File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        for (line in listOf("if (component.hungFloats?.room == true && LocalWptComposedMode.current) {", "layout.HungFloats.room)",
            "layout.HungFloats.hangs(component)", "StackedPercentHeight.Local.current.ids) list", "StackedPercentHeight.inPx(list, it)",
            "StackedPercentHeight.Local provides stackedShares", "PageReach.Local.current?.on(component.id)")) assertTrue(line, line in renderer)
        assertTrue("CompositionLocalProvider(PageReach.Local provides reach)" in java.io.File("src/main/java/com/styleconverter/runtime/page/StylePageCanvas.kt").readText())
    }

    private fun marks(vararg components: String) = tree(*components).flatMap(::all).associate { it.id to it.hungFloats }

    /** CSS 2.1 §10.6.3: floats give a plain block no height; §10.6.7: a formatting context holds them. */
    @Test fun `floats leave a plain block and no formatting context`() {
        assertEquals(HungFloats.Mark(hangs = true, room = true), marks(box("a"), box("f", "a", left, "f"))["a"])
        for (own in listOf(p("Display", "FLOW_ROOT"), p("OverflowX", "HIDDEN") + "," + p("OverflowY", "HIDDEN"), p("Display", "INLINE_BLOCK"), left, p("Position", "ABSOLUTE"),
            """{"type":"Height","data":{"type":"length","px":40}}"""))
            assertNull(own, marks(box("a", null, own), box("f", "a", left, "f"))["a"])
        // A cell holds its floats, also when only its tag says that it is one; so does a vertical box.
        for (tag in listOf("td", "th", "caption")) assertNull(tag, marks(box("a", tag = tag), box("f", "a", left, "f"))["a"])
        assertNull("vertical", marks(box("a", null, p("WritingMode", "VERTICAL_RL")), box("f", "a", left, "f"))["a"])
        assertNull("a flex item", marks(box("r", null, p("Display", "FLEX")), box("a", "r"), box("f", "a", left, "f"))["a"])
    }

    /** The room stands once, below the outermost block that ends before the floats. */
    @Test fun `the outermost block keeps the room`() {
        val got = marks(box("out"), box("t", "out", text = "words"), box("in", "out"), box("f", "in", left, "f"))
        assertEquals(HungFloats.Mark(hangs = false, room = true), got["out"])
        assertEquals(HungFloats.Mark(hangs = true, room = false), got["in"])
        val followed = marks(box("out"), box("in", "out"), box("f", "in", left, "f"), box("t", "out", text = "words"))
        // The words stand beside the float, so the outer block asks for it, and its own end is that of the words.
        assertNull(followed["in"])
        assertEquals(HungFloats.Mark(hangs = true, room = true), followed["out"])
    }
}
