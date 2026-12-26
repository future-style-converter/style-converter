package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 (lane L15, U7) — a painted link around a painted span is one line of text.
 * Twin of PaintedInlineHostTests.swift. Real wire: the first scope of
 * css-cascade/scope-visited (wave57-final), names shortened.
 */
class PaintedInlineHostTest {

    private fun link(json: String = DOC): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(json)).first().children!!.single()

    @Test
    fun `both backgrounds are ranges of one paragraph`() {
        val line = PaintedInlineHost.asMember(link())
        // The line paints nothing itself; the link kept its colours and its underline.
        assertEquals(emptyList<Any>(), line.properties)
        assertEquals(link().properties, line.children!!.single().properties.dropLast(1))
        // The seam folds it: the coral range holds the white one, so their edges agree.
        val plan = InlineRunPlan.resolve(line.runs, line.children)!!
        val fold = InlineRunFold.fold(plan.entries, line.children!!, line.properties, null)
        fold as InlineRunFold.Outcome.Folded
        assertEquals("Visited Span", fold.text)
        val painted = fold.spans.filter { it.style.background != null }.map { fold.text.substring(it.start, it.end) }
        assertTrue(painted.toString(), painted.first().startsWith("Visited ") && painted.last() == "Span")
        // The member is not wrapped again: a refused paragraph would never end.
        assertSame(line.children!!.single(), PaintedInlineHost.asMember(line.children!!.single()))
    }

    @Test
    fun `every other element keeps its box`() {
        fun same(from: String, to: String) {
            assertTrue(DOC.contains(from))
            val changed = link(DOC.replace(from, to))
            assertSame(changed, PaintedInlineHost.asMember(changed))
        }
        // A block, a size of its own, no fill of its own, no second fill.
        same(""""sourceTag":"a"""", """"sourceTag":"p"""")
        same("""{"type":"TextDecorationLine"""", """{"type":"Width","data":{"px":50}},{"type":"TextDecorationLine"""")
        same("""{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4980392156862745,"b":0.3137254901960784}}},""", "")
        same("""{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1}}}""", "")
        // Generated content keeps the box; an empty bag is none.
        val tag = """"text":"Visited","meta"""
        same(tag, """"text":"Visited","pseudos":{"before":{"content":"x"}},"meta""")
        val empty = link(DOC.replace(tag, """"text":"Visited","pseudos":{},"meta"""))
        assertEquals("a-156-line", PaintedInlineHost.asMember(empty).id)
    }

    @Test
    fun `the renderer asks at its entry`() {
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        assertNotNull(Regex("""PaintedInlineHost\.asMember\(\s*ContentsUnboxing\.resolve\(component\)""").find(source))
    }

    private companion object {
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"host","name":"host","properties":[]},{"id":"a-156","name":"a","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4980392156862745,"b":0.3137254901960784}}},{"type":"Color","data":{"srgb":{"r":0.3333333333333333,"g":0.10196078431372549,"b":0.5450980392156862}}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"host"},"text":"Visited","meta":{"sourceTag":"a","runs":[{"text":"Visited "},{"child":"span"}]}},{"id":"span-157","name":"span","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1}}}],"slot":{"parent":"a-156"},"text":"Span","meta":{"sourceTag":"span"}}]}"""
    }
}
