package com.styleconverter.runtime.typography.inline

// Wave 58 (item 58.37) — bold and slanted words of a sentence. The document is
// the converter's output for the named WPT tests (schema/conformance/fixtures/
// v2/text-styles.json). Twin: PhraseStylesTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRTextStyle
import com.styleconverter.runtime.typography.wrapping.FaceMarks
import com.styleconverter.runtime.typography.wrapping.GreedyLineBreaker
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PhraseStylesTest {

    private fun byText(start: String): IRComponent {
        var dir = File(System.getProperty("user.dir")!!)
        while (!File(dir, "schema/conformance").exists()) dir = dir.parentFile
        return IRDocumentDecoder.decode(File(dir, "schema/conformance/fixtures/v2/text-styles.json").readText())
            .components.first { it._text?.startsWith(start) == true }
    }

    private fun spans(c: IRComponent) = PhraseStyles.spans(c.textStyles, c._text, c.properties)!!

    @Test
    fun `the words of the source, bold and slanted`() {
        // css-contain/contain-animation-001: "… and <strong>no red</strong>."
        val square = byText("Test passes if there is a filled green square")
        val bold = spans(square).single()
        assertEquals("no red", square._text!!.substring(bold.start, bold.end))
        assertEquals(InlineSpanRing.Style(fontWeight = 700), bold.style)
        // css-text-decor/text-decoration-subelements-003: "an <i>extra</i> green underline".
        val underline = byText("Test passes if all the text below")
        val slanted = spans(underline).single()
        assertEquals("extra", underline._text!!.substring(slanted.start, slanted.end))
        assertEquals(InlineSpanRing.Style(italic = true), slanted.style)
    }

    @Test
    fun `bolder counts from the component's own weight`() {
        // css-fonts-4 §2.2.1, the relative-weight table.
        assertEquals(listOf(400, 400, 700, 700, 900, 900), listOf(100, 300, 400, 500, 600, 900).map(PhraseStyles::bolder))
        val heading = listOf(IRProperty("FontWeight", JsonPrimitive(700)))
        val span = PhraseStyles.spans(listOf(IRTextStyle(0, 2, bolder = true)), "no red", heading)!!.single()
        assertEquals(900, span.style.fontWeight)
    }

    @Test
    fun `a list marker in front of the text would shift the words`() {
        val styles = listOf(IRTextStyle(0, 2, bolder = true))
        assertNull(PhraseStyles.spans(styles, "no red", emptyList(), shifted = true))
        // A range past the text is dropped, never clamped onto other letters.
        assertNull(PhraseStyles.spans(listOf(IRTextStyle(3, 9, bolder = true)), "no red", emptyList()))
    }

    @Test
    fun `the reader refuses what no producer may write`() {
        for (bad in listOf("{}", "[]", "[{\"start\":3}]", "[{\"start\":4,\"end\":4,\"fontWeight\":\"bolder\"}]",
            "[{\"start\":0,\"end\":2,\"fontWeight\":700}]", "[{\"start\":0,\"end\":2,\"color\":\"red\"}]")) {
            assertThrows(bad, IllegalArgumentException::class.java) { IRTextStyle.decode(Json.parseToJsonElement(bad), "a") }
        }
        assertNull(IRTextStyle.decode(null, "a"))
    }

    @Test
    fun `the fold measures a bold word as bold`() {
        // 10 px a letter, 12 px a bold one: "ab bold cd" is 100 px plain and 108 px drawn.
        val text = "ab bold cd"
        val spans = PhraseStyles.spans(listOf(IRTextStyle(3, 7, bolder = true)), text, emptyList())
        val marks = FaceMarks.of(text, text, spans)
        assertNotNull(marks)
        val measure = { s: String -> marks!!.pieces(s).sumOf { it.text.length * if (it.face?.fontWeight == 700) 12 else 10 }.toFloat() }
        assertEquals(108f, measure(marks!!.text), 0f)
        assertEquals(listOf("ab bold", "cd"), GreedyLineBreaker.lines(marks.text, 105f, measure).map(FaceMarks::unmark))
        // Measured in the paragraph's face the sentence would have stayed on one line, 3 px too long for the box.
        assertEquals(listOf(text), GreedyLineBreaker.lines(text, 105f, { it.length * 10f }))
    }

    @Test
    fun `marks change letters only, and only for another face`() {
        val text = "x non-red. y"
        val bold = InlineRunFold.Span(0, 2, 10, InlineSpanRing.Style(fontWeight = 700))
        val marked = FaceMarks.of(text, text, listOf(bold))!!.text
        assertEquals(text.length, marked.length)
        // The hyphen and the full stop are where lines may break.
        assertEquals('-', marked[5])
        assertEquals('.', marked[9])
        assertFalse(marked.contains("non"))
        assertTrue(marked.startsWith("x ") && marked.endsWith(" y"))
        assertEquals(text, FaceMarks.unmark(marked))
        // An underline or a colour does not move the letters.
        assertNull(FaceMarks.of(text, text, listOf(bold.copy(style = InlineSpanRing.Style(underline = true)))))
        // A page with private-use letters of its own is left alone.
        assertNull(FaceMarks.of("\uE001 no", "\uE001 no", listOf(bold.copy(start = 2, end = 4))))
    }
}
