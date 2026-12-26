package com.styleconverter.runtime.core.renderer

// Wave 59 (L5 U1) — markers, `::before` text, UA margins and rtl lines of a
// vertical box, on the third box of css-counter-styles/counter-style-at-rule/
// disclosure-styles (tools/titan/runs/wave58-final, frame declarations left
// out). Swift twin: VerticalFlowContentTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.SystemUiLine
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.UprightLineMetrics
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalFlowContentTest {

    private fun box(): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$DISCLOSURE]}""")).first()

    private fun px(c: IRComponent, type: String): Double? =
        ((c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.double

    @Test
    fun `a marker and a before stand at the start of the text`() {
        val out = VerticalFlowContent.resolve(box(), emptyList(), enabled = true)
        val (first, second, third, fourth) = out.children!!
        assertEquals(listOf("\u25BE closed ltr", "\u25C2 open ltr"), first.children!!.map { it._text })
        assertEquals(listOf("\u25B4 closed rtl", "\u25C2 open rtl"), second.children!!.map { it._text })
        assertEquals(listOf("\u25BE closed ltr", "\u25B4 closed rtl"), listOf(third._text, fourth._text))
        // Spent: nobody draws them a second time.
        assertEquals(listOf(null, null), first.children!!.map { it._tag })
        assertNull(third.pseudos)
        // Horizontal, or outside a capture: the same document.
        val same = box()
        assertSame(same, VerticalFlowContent.resolve(same, emptyList(), enabled = false))
        val flat = same.copy(properties = emptyList())
        assertSame(flat, VerticalFlowContent.resolve(flat, emptyList(), enabled = true))
    }

    @Test
    fun `the ua margins stand left and right and collapse`() {
        val rl = VerticalFlowContent.resolve(box(), emptyList(), enabled = true).children!!
        // vertical-rl: 16 before each box (at its right), and 16 behind the last.
        assertEquals(listOf(16.0, 16.0, 16.0, 16.0), rl.map { px(it, "MarginRight") })
        assertEquals(listOf(0.0, 0.0, 0.0, 16.0), rl.map { px(it, "MarginLeft") })
        val lr = box().let { b -> b.copy(properties = b.properties + IRProperty("WritingMode", JsonPrimitive("VERTICAL_LR"))) }
        assertEquals(listOf(16.0, 16.0, 16.0, 16.0), VerticalFlowContent.resolve(lr, emptyList(), true).children!!
            .map { px(it, "MarginLeft") })
        // In a parent of the same mode the outer margins would leave the box: not known here.
        val inside = listOf(IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL")))
        assertNull(px(VerticalFlowContent.resolve(box(), inside, true).children!!.first(), "MarginRight"))
    }

    /** The line of the n-th child, with what it inherits, as (text, y) from the top. */
    private fun line(n: Int, item: Int?): List<Pair<String?, Int>> {
        val out = VerticalFlowContent.resolve(box(), emptyList(), enabled = true)
        val mode = out.properties.filter { it.type == "WritingMode" }
        val outer = out.children!![n]
        val leaf = item?.let { outer.children!![it] } ?: outer
        val own = leaf.copy(properties = mode + outer.properties.filter { it.type == "Direction" } + leaf.properties)
        val line = VerticalBoxLine.rewrite(own)!!
        val atoms = VerticalBoxLine.plan(line)!!
        // The words are drawn as they are, also the one that is a shape alone.
        line.children!!.forEach { assertNull(VerticalBoxLine.rewrite(it.copy(properties = own.properties + it.properties))) }
        // Triangle 18, "closed" 44, "open" 34, "ltr" / "rtl" 19 px long.
        val heights = line.children!!.take(atoms.size).map {
            when (it._text) { "closed" -> 44.0; "open" -> 34.0; "ltr", "rtl" -> 19.0; else -> 18.0 }
        }
        val at = VerticalBoxLine.place(atoms, heights.map { 18.0 }, heights, space = 4.0, limit = 160.0, rightToLeft = true)
        return line.children!!.take(atoms.size).map { it._text }.zip(at.y).sortedBy { it.second }
    }

    @Test
    fun `an ltr line starts with the triangle, an rtl line ends with it`() {
        assertEquals(listOf("\u25BE" to 0, "closed" to 22, "ltr" to 70), line(0, 0))
        // rtl: the triangle is the start of the line, which is the bottom.
        assertEquals(listOf("closed" to 0, "rtl" to 48, "\u25B4" to 71), line(1, 0))
        assertEquals(listOf("closed" to 0, "rtl" to 48, "\u25B4" to 71), line(3, null))
    }

    @Test
    fun `words of two directions keep their own order`() {
        val kinds = listOf("\u05D0", "a", "12", "b", "\u05D1", "7").map { VerticalLineBidi.classOf(it)!! }
        val left = VerticalLineBidi.resolve(kinds)
        // 12 follows a Latin word, 7 a Hebrew one.
        assertEquals(listOf(false, true, true, true, false, false), left)
        assertEquals(listOf(listOf(5), listOf(4), listOf(1, 2, 3), listOf(0)), VerticalLineBidi.visual((0..5).toList(), left))
        // The full stop would go to the other side of its word.
        assertNull(VerticalLineBidi.classOf("end."))
        assertNull(VerticalLineBidi.classOf("a\u05D0"))
        // A vowel sign at the end of a Devanagari word belongs to it.
        assertEquals(VerticalLineBidi.LEFT, VerticalLineBidi.classOf("\u0915\u093E"))
    }

    @Test
    fun `the line of the system font`() {
        val font = box().properties
        val lh = SystemUiLine.apply(font, enabled = true).last { it.type == "LineHeight" }.data as JsonObject
        // SF at 16 px: 15 + 3.
        assertEquals(18.0 / 16.0, (lh["multiplier"] as JsonPrimitive).double, 1e-9)
        assertSame(font, SystemUiLine.apply(font, enabled = false))
        // Another first family keeps its own metrics.
        val inter = font.map { if (it.type == "FontFamily") IRProperty("FontFamily", JsonPrimitive("Inter")) else it }
        assertSame(inter, SystemUiLine.apply(inter, enabled = true))
        // `-apple-system` is WebKit's name; Chromium (155, measured) passes it by.
        fun first(vararg names: String) = SystemUiLine.isFirstFamily(
            listOf(IRProperty("FontFamily", JsonArray(names.map(::JsonPrimitive)))))
        assertFalse(first("-apple-system", "serif"))
        assertFalse(first("-apple-system"))
        assertTrue(first("-apple-system", "BlinkMacSystemFont", "sans-serif"))
        // The triangle is upright, 18 long and 18 wide.
        val axis = TextExtractor.extractWritingModeConfig(font.map { it.type to it.data })
        assertEquals(UprightLineMetrics(18, 18),
            UprightLineMetrics.ofShape(axis, "\u25B8", { SystemUiLine.linePx(16.0).toFloat() }, 18f))
        assertNull(UprightLineMetrics.ofShape(axis, "closed", { 18f }, 18f))
        assertEquals("VERTICAL_RL", ValueExtractors.extractKeyword(font.last { it.type == "WritingMode" }.data))
    }

    private companion object {
        val DISCLOSURE = """
        {"id":"r2-563","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["system-ui"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Height","data":{"type":"length","original":{"v":10,"u":"EM"}}}],"pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"name":"snn2-563"},
        {"id":"d2__0-564","properties":[{"type":"ListStylePosition","data":"INSIDE"},{"type":"Direction","data":"LTR"}],"slot":{"parent":"r2-563"},"pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"ul","role":"ws-after"},"name":"2nn0-564"},
        {"id":"d2__0__0-565","properties":[{"type":"ListStyleType","data":"\"▾ \""}],"slot":{"parent":"d2__0-564"},"text":"closed ltr","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"0nn0-565"},
        {"id":"d2__0__1-566","properties":[{"type":"ListStyleType","data":"\"◂ \""}],"slot":{"parent":"d2__0-564"},"text":"open ltr","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"0nn1-566"},
        {"id":"d2__1-567","properties":[{"type":"ListStylePosition","data":"INSIDE"},{"type":"Direction","data":"RTL"}],"slot":{"parent":"r2-563"},"pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"ul","role":"ws-after"},"name":"2nn1-567"},
        {"id":"d2__1__0-568","properties":[{"type":"ListStyleType","data":"\"▴ \""}],"slot":{"parent":"d2__1-567"},"text":"closed rtl","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"1nn0-568"},
        {"id":"d2__1__1-569","properties":[{"type":"ListStyleType","data":"\"◂ \""}],"slot":{"parent":"d2__1-567"},"text":"open rtl","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"1nn1-569"},
        {"id":"d2__2-570","properties":[{"type":"Direction","data":"LTR"}],"slot":{"parent":"r2-563"},"text":"closed ltr","pseudos":{"before":{"properties":{"content":"\"▾\" \" \""},"_text":"▾ ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"p"},"name":"2nn2-570"},
        {"id":"d2__3-571","properties":[{"type":"Direction","data":"RTL"}],"slot":{"parent":"r2-563"},"text":"closed rtl","pseudos":{"before":{"properties":{"content":"\"▴\" \" \""},"_text":"▴ ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"p"},"name":"2nn3-571"}
        """
    }
}
