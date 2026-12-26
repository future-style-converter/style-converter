package com.styleconverter.runtime.core.renderer

// Wave 59 (L5 U2) — `text-orientation: upright` spans in a line, on the first
// box of each row of css-writing-modes/direction-upright-001
// (tools/titan/runs/wave58-final, frame declarations left out).
// Swift twin: UprightSpansTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class UprightSpansTest {

    private fun box(wire: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$wire]}""")).first()

    private fun IRComponent.with(type: String, value: String) =
        copy(properties = properties.filter { it.type != type } + IRProperty(type, JsonPrimitive(value)))

    @Test
    fun `a horizontal and a sideways line hold their spans as text`() {
        for (mode in listOf("HORIZONTAL_TB", "SIDEWAYS_RL", "SIDEWAYS_LR")) {
            val line = UprightSpans.resolve(box(FIRST).with("WritingMode", mode), emptyList(), enabled = true)
            assertEquals("\u05D0 \u05D1 \u05D2 \u05D3 \u05D4 \u05D5 \u05D6\n" +
                "\u0661 \u0662 \u0663 \u0664 \u0665 \u0666 \u0667", line._text)
            assertNull(line.children)
            assertNull(line.runs)
            // `right` is where an rtl line starts.
            assertEquals("START", (line.properties.last { it.type == "TextAlign" }.data as JsonPrimitive).content)
        }
        // A no-break space at the end of a line is no white space to drop.
        val held = box(FIRST).with("WritingMode", "HORIZONTAL_TB").let { b ->
            b.copy(runs = b.runs!!.map { r -> r.copy(text = r.text?.replace("\u05D0", "\u00A0\u05D0")) }) }
        assertTrue(UprightSpans.resolve(held, emptyList(), true)._text!!.startsWith("\u00A0\u05D0"))
        // A line break without a span: only the sideways line needs it as text.
        val br = box(FIRST).let { b -> b.copy(children = b.children!!.filter { it._tag == "br" },
            runs = b.runs!!.filter { r -> r.child == null || b.children!!.any { it._tag == "br" && it.name == r.child } }) }
        assertEquals(2, UprightSpans.resolve(br.with("WritingMode", "SIDEWAYS_RL"), emptyList(), true)._text!!.lines().size)
        assertEquals(1, UprightSpans.resolve(br.with("WritingMode", "HORIZONTAL_TB"), emptyList(), true).children!!.size)
        // A `<bdo>` keeps the order of its letters: every line says so itself.
        val bdo = UprightSpans.resolve(box(SECOND).with("WritingMode", "HORIZONTAL_TB"), emptyList(), enabled = true)
        assertEquals("\u202D\u05D6 \u05D2 \u05D3 \u05D4 \u05D5 \u05D1 \u05D0\u202C\n" +
            "\u202D\u0667 \u0663 \u0664 \u0665 \u0666 \u0662 \u0661\u202C", bdo._text)
        assertNull(bdo.children)
    }

    /** The words of each column from the top, as numbers of the runs' atoms. */
    private fun columns(box: IRComponent): Pair<List<List<String?>>, List<Int>> {
        val line = VerticalBoxLine.rewrite(UprightSpans.resolve(box, emptyList(), enabled = true))!!
        val atoms = VerticalBoxLine.plan(line)!!
        val words = line.children!!.take(atoms.size)
        // An upright span of three glyphs is 72 px long, a turned letter 12.
        val long = words.map { if (it._text!!.length > 1) 72.0 else 12.0 }
        val at = VerticalBoxLine.place(atoms, long.map { 20.0 }, long, space = 5.0, limit = null, rightToLeft = true)
        val order = words.indices.sortedWith(compareBy({ -at.x[it] }, { at.y[it] }))
        return order.groupBy { at.x[it] }.values.map { c -> c.map { words[it]._text } } to order.map { at.y[it] }
    }

    @Test
    fun `a vertical rtl line starts at the bottom and its upright spans read down`() {
        val (first, y) = columns(box(FIRST))
        assertEquals(listOf("\u05D6", "\u05D2 \u05D3", "\u05D4 \u05D5", "\u05D1", "\u05D0"), first[0])
        // Arabic digits stand like letters.
        assertEquals(listOf("\u0667", "\u0663 \u0664", "\u0665 \u0666", "\u0662", "\u0661"), first[1])
        assertEquals(listOf(0, 17, 94, 171, 188), y.take(5))
        // The override lets the letters of the second row read down as written.
        assertEquals(first, columns(box(SECOND)).first)
        assertEquals(y, columns(box(SECOND)).second)
    }

    @Test
    fun `the override of a vertical line reaches the letters of its words`() {
        // The page has words of one letter; here the first has three and the last two.
        fun longer(text: String?) = text?.replace("\u05D6", "\u05D6\u05D7\u05D8")
            ?.replace("\u05D1 \u05D0", "ab \u05D1\u00AD\u05D1\u05D0")
        val b = box(SECOND)
        val words = b.copy(children = b.children!!.map { bdo ->
            bdo.copy(_text = longer(bdo._text), runs = bdo.runs!!.map { it.copy(text = longer(it.text)) }) })
        val line = VerticalBoxLine.rewrite(UprightSpans.resolve(words, emptyList(), enabled = true).copy(properties =
            words.properties.filter { it.type != "TextAlign" }))!!
        // Its letters read down in the order they are written in; a soft hyphen
        // cuts a word in two, and each part says it for itself.
        assertEquals(listOf("\u202D\u05D6\u05D7\u05D8\u202C", "\u05D2 \u05D3", "\u05D4 \u05D5", "ab", "\u05D1", "\u2010",
            "\u202D\u05D1\u05D0\u202C"), line.children!!.take(7).map { it._text })
        // An rtl override is not modelled in a vertical line: the box keeps its children.
        val rtl = words.copy(children = words.children!!.map { it.with("Direction", "RTL") }).with("Direction", "RTL")
        assertSame(rtl, UprightSpans.resolve(rtl, emptyList(), enabled = true))
    }

    @Test
    fun `an end aligned column stands at the bottom`() {
        val line = VerticalBoxLine.rewrite(UprightSpans.resolve(box(SECOND), emptyList(), enabled = true))!!
        val atoms = VerticalBoxLine.plan(line)!!
        assertTrue(atoms.all { it.leftToRight == true })
        // The second line 20 px shorter than the first: it starts 20 px lower.
        val long = atoms.indices.map { if (it == 6) 52.0 else 72.0 }
        val at = VerticalBoxLine.place(atoms, long.map { 20.0 }, long, space = 5.0, limit = null, rightToLeft = true)
        assertEquals(0, at.y[0])
        assertEquals(20, at.y[5])
    }

    @Test
    fun `any other line keeps its children`() {
        val first = box(FIRST).with("WritingMode", "HORIZONTAL_TB")
        assertSame(first, UprightSpans.resolve(first, emptyList(), enabled = false))
        // A span that also says something the line cannot say for it.
        val red = first.copy(children = first.children!!.map {
            if (it._tag == "span") it.copy(properties = it.properties + IRProperty("Color", JsonPrimitive("red"))) else it })
        assertSame(red, UprightSpans.resolve(red, emptyList(), enabled = true))
        assertFalse(UprightSpans.fillsBox(red, red.properties))
        assertTrue(UprightSpans.fillsBox(box(SECOND), box(SECOND).properties))
    }

    private companion object {
        val FIRST = """
        {"id":"r__1-509","name":"r__1","properties":[{"type":"Float","data":"LEFT"},{"type":"TextAlign","data":"RIGHT"},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Direction","data":"RTL"}],"text":"\u05d0 \u05d1 \u05d6 \u0661 \u0662 \u0667","meta":{"role":"ws-after","runs":[{"text":"\u05d0 \u05d1 "},{"child":"d__1__0"},{"text":" "},{"child":"d__1__1"},{"text":" \u05d6"},{"child":"d__1__2"},{"text":" \u0661 \u0662 "},{"child":"d__1__3"},{"text":" "},{"child":"d__1__4"},{"text":" \u0667"}]}},
        {"id":"d__1__0-510","name":"d__1__0","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u05d2 \u05d3","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__1__1-511","name":"d__1__1","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u05d4 \u05d5","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__1__2-512","name":"d__1__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"r__1-509"},"meta":{"sourceTag":"br","role":"line-break"}},
        {"id":"d__1__3-513","name":"d__1__3","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u0663 \u0664","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__1__4-514","name":"d__1__4","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u0665 \u0666","meta":{"sourceTag":"span"}}
        """
        val SECOND = """
        {"id":"r__7-540","name":"r__7","properties":[{"type":"Float","data":"LEFT"},{"type":"TextAlign","data":"RIGHT"},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"WritingMode","data":"VERTICAL_RL"}],"meta":{"role":"ws-after"}},
        {"id":"d__7__0-541","name":"d__7__0","properties":[{"type":"Direction","data":"LTR"}],"slot":{"parent":"r__7-540"},"text":"\u05d6 \u05d1 \u05d0 \u0667 \u0662 \u0661","meta":{"sourceTag":"bdo","runs":[{"text":"\u05d6 "},{"child":"d__7__0__0"},{"text":" "},{"child":"d__7__0__1"},{"text":" \u05d1 \u05d0"},{"child":"d__7__0__2"},{"text":" \u0667 "},{"child":"d__7__0__3"},{"text":" "},{"child":"d__7__0__4"},{"text":" \u0662 \u0661"}]}},
        {"id":"d__7__0__0-542","name":"d__7__0__0","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u05d2 \u05d3","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__7__0__1-543","name":"d__7__0__1","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u05d4 \u05d5","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__7__0__2-544","name":"d__7__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"d__7__0-541"},"meta":{"sourceTag":"br","role":"line-break"}},
        {"id":"d__7__0__3-545","name":"d__7__0__3","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u0663 \u0664","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__7__0__4-546","name":"d__7__0__4","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u0665 \u0666","meta":{"sourceTag":"span"}}
        """
    }
}
