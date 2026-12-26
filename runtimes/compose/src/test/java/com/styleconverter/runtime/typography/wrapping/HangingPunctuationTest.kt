package com.styleconverter.runtime.typography.wrapping

// Wave 58 lane L27: `hanging-punctuation` (css-text-3 §8.3) on the texts of WPT
// css-text/hanging-punctuation/* (per-test IR of run wave57-final). Rows shared
// with IdeographBreaksTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.typography.inline.InlineAtomRing
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.MemberSideSpace
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class HangingPunctuationTest {

    /** Every character is 60 wide, like the 60px text of the pages. */
    private val wide: (String) -> Float = { it.length * 60f }

    private fun wire(json: String) = IRProperty("HangingPunctuation", Json.parseToJsonElement(json))

    @Test
    fun `allow-end hangs the stop that does not fit`() {
        // hanging-punctuation-block-bound-001 at its 240px. Minikin's lines,
        // without the property: まだよく / ていま / す。しか / し特.
        val kana = "まだよくています。しかし特"
        assertEquals(listOf("まだよく", "ていま", "す。しか", "し特"), IdeographBreaks.lines(kana, 240f, "", wide))
        val hanging = HangingPunctuation.extract(listOf(wire("""["ALLOW_END"]""")))
        assertEquals(HangingPunctuation(end = true), hanging)
        assertEquals(listOf("まだよく", "ています。", "しかし特"), hanging!!.lines(kana, 240f, "", wide))
        // Wide enough: nothing hangs, the platform keeps the run.
        assertNull(hanging.lines(kana, 300f, "", wide))
        assertNull(hanging.lines("Text without marks", 240f, "", wide))
        // The width is not known in the first composition.
        assertNull(hanging.lines(kana, -1f, "", wide))
    }

    @Test
    fun `last on the member that ends the text hangs its bracket`() {
        // hanging-punctuation-inline-001's orange box.
        val member = IRComponent("m", "m", listOf(wire("""["LAST"]""")), _text = "」")
        val host = IRComponent("h", "h", emptyList(), children = listOf(member), _text = "字字字字",
            runs = listOf(IRRun(text = "字字字字"), IRRun(child = "m")))
        val hanging = HangingPunctuation.extract(HangingPunctuation.withLastMember(host.properties, host))!!
        assertEquals(HangingPunctuation(last = true), hanging)
        assertEquals(listOf("字字字字」"), hanging.lines("字字字字」", 240f, "", wide))
        // Text after the member: the member does not end the paragraph.
        val more = host.copy(runs = host.runs!! + IRRun(text = "字"))
        assertSame(more.properties, HangingPunctuation.withLastMember(more.properties, more))
    }

    @Test
    fun `first hangs an opening mark or an ideographic space`() {
        val first = HangingPunctuation(first = true)
        assertEquals("\u3000", first.leading("\u3000↓")) // hanging-punctuation-first-002
        assertEquals("「", first.leading("「字」"))
        assertEquals("", first.leading("字"))
        assertEquals("", HangingPunctuation(last = true).leading("「字」"))
    }

    @Test
    fun `none is no hanging`() {
        assertNull(HangingPunctuation.extract(listOf(wire("""["NONE"]"""))))
        assertNull(HangingPunctuation.extract(emptyList()))
    }

    @Test
    fun `the breaks between ideographs`() {
        assertEquals(listOf(1, 2, 3), IdeographBreaks.offsets("字字字字」"))
        assertEquals(listOf(1, 4), IdeographBreaks.offsets("字「字」字"))
        assertEquals(listOf(2), IdeographBreaks.offsets("か\u3099き"))
        for (word in listOf("example.", "don't", "a\u00A0b", "")) assertEquals(word, emptyList<Int>(), IdeographBreaks.offsets(word))
        // Words and ideographs in one text.
        assertEquals(listOf("ab 字", "字 cd"), IdeographBreaks.lines("ab 字字 cd", 240f, "", wide))
    }

    @Test
    fun `keep-all leaves only the breaks beside punctuation`() {
        // css-text-3 §5.2.
        val rows = listOf("字字字字" to emptyList(), "한국어" to emptyList(), "ab字" to emptyList(), "人々字" to emptyList(),
            "字、字字「字」字" to listOf(2, 4, 7))
        for ((text, breaks) in rows) assertEquals(text, breaks, IdeographBreaks.offsets(text, keepAll = true))
        val kana = "まだよくています。しかし特"
        assertEquals(listOf("まだよくています。", "しかし特"), IdeographBreaks.lines(kana, 240f, "", wide, keepAll = true))
        // The stop hangs only where the line may break: here it ends a line that is too long anyway.
        assertNull(HangingPunctuation(end = true).lines(kana, 240f, "", wide, keepAll = true))
    }

    @Test
    fun `a stop inside a bordered span hangs, and the border's strips are measured`() {
        // hanging-punctuation-inline-bound-001, wave 59 lane L3: a 3px border on
        // each side of the span, 245px of room. Before, any strip turned the
        // hanging off: "ていま" / "す。しか".
        val strip = InlineRunFold.Atom(0, MemberSideSpace.atom(3f))
        val run = "\uFFFC\uFEFFまだよくています。しかし特\uFEFF\uFFFC"
        val strips = StripMarks.of(listOf(strip, strip), run, 1f)!!
        // The joiner has no width; the marker's own must not count.
        val plain = { piece: String -> piece.count { it != '\uFEFF' } * 60f }
        val lines = HangingPunctuation(end = true).lines(strips.mark(run), 245f, "", strips.measuring(plain))
        assertEquals(listOf("\uFFFC\uFEFFまだよく", "ています。", "しかし特\uFEFF\uFFFC"), lines?.map(strips::unmark))
        // At 242px the first strip leaves room for three letters, and no stop comes to stand at an end.
        assertNull(HangingPunctuation(end = true).lines(strips.mark(run), 242f, "", strips.measuring(plain)))
        // An atom with a box of its own is not a strip.
        val box = strip.copy(spec = strip.spec.copy(top = InlineAtomRing.Side(2f, "SOLID", InlineAtomRing.Paint.Concrete(0f, 0f, 0f, 1f))))
        assertNull(StripMarks.of(listOf(strip, box), run, 1f))
    }
}
