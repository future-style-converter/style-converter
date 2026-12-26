package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L47) — bold words and ranged lines stay on their words where a runtime changes the text or gives it to
// another box. Each test names the letters the ranges cover afterwards. Twin: TextRangesTests.swift.
//
// SEEN FAILING without the fix: every test but the last one of ranges alone.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.borders.FieldsetBox
import com.styleconverter.runtime.content.ContentsPseudoText
import com.styleconverter.runtime.content.PseudoTextFold
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDecoration
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.ir.IRTextStyle
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.layout.flexbox.FlexOwnTextItems
import com.styleconverter.runtime.lists.InsideMarkerText
import com.styleconverter.runtime.lists.ListStyleExtractor
import com.styleconverter.runtime.table.TableContentsFixup
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRangesTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun display(value: String) = p("Display", "\"$value\"")

    /** `Read <strong><u>this</u></strong> now` in a box with [props]. */
    private fun read(vararg props: IRProperty, tag: String? = null, pseudos: String? = null) = IRComponent(
        id = "a", name = "a", properties = props.toList(), _text = "Read this now", _tag = tag,
        pseudos = pseudos?.let { Json.parseToJsonElement(it).jsonObject },
        textStyles = listOf(IRTextStyle(5, 9, bolder = true)),
        decorations = listOf(IRDecoration("underline", start = 5, end = 9)))

    private fun bold(c: IRComponent) = c.textStyles?.map { c._text!!.substring(it.start, it.end) }
    private fun lined(c: IRComponent) = c.decorations?.map { d -> d.start?.let { c._text!!.substring(it, d.end!!) } }
    private fun assertThisIsStyled(text: String, c: IRComponent) {
        assertEquals(text, c._text)
        assertEquals(listOf("this"), bold(c))
        assertEquals(listOf("this"), lined(c))
    }

    private val before = """"before":{"properties":{"content":"\"Note: \""},"_text":"Note: "}"""
    private val after = """"after":{"properties":{"content":"\".\""},"_text":"."}"""

    @Test
    fun `an inside marker in front of the text`() {
        // <ol style="list-style: lower-roman inside"><li>Read <strong>this</strong> now</li></ol>
        val item = read(p("ListStyleType", "\"lower-roman\""), tag = "li").copy(markerText = "i.", decorations = null)
        val list = listOf("ListStylePosition" to Json.parseToJsonElement("\"INSIDE\""))
        val config = ListStyleExtractor.resolveMarkerConfig("ol", list, item.properties.map { it.type to it.data })
        val joined = InsideMarkerText.join(config, item, list)!!
        assertEquals("i. Read this now", joined._text)
        assertEquals(listOf("this"), bold(joined))
    }

    @Test
    fun `generated text in front of the text`() {
        val framed = read(p("BorderTopStyle", "\"SOLID\""), pseudos = "{$before,$after}")
        assertThisIsStyled("Note: Read this now.", ContentsPseudoText.mounted(framed))
        val boxless = ContentsPseudoText.mounted(read(display("CONTENTS"), pseudos = "{$before}"))
        assertThisIsStyled("Note: Read this now", boxless)
        // And on into the box that carries the text of an element without one.
        val shown = ContentsUnboxing.resolve(IRComponent(id = "p", name = "p", children = listOf(boxless))).children!!.single()
        assertThisIsStyled("Note: Read this now", shown)
    }

    @Test
    fun `generated text in front of a text with runs`() {
        val host = read(pseudos = "{$before}").copy(
            runs = listOf(IRRun(text = "Read this now"), IRRun(child = "b")), children = listOf(IRComponent(id = "b", name = "b")))
        assertThisIsStyled("Note: Read this now", PseudoTextFold.resolve(host).component)
    }

    @Test
    fun `a box of its own for the text`() {
        // The item starts behind the white space.
        val flex = read(display("FLEX")).copy(_text = "  Read this now ", children = listOf(IRComponent(id = "b", name = "b")),
            textStyles = listOf(IRTextStyle(7, 11, bolder = true)), decorations = listOf(IRDecoration("underline", start = 7, end = 11)))
        assertThisIsStyled("Read this now", FlexOwnTextItems.withTextItems(flex).children!!.first())
        // Text directly in a table gets a row and a cell.
        val table = TableContentsFixup.resolve(read(display("TABLE")))
        assertThisIsStyled("Read this now", table.children!!.single().children!!.single())
    }

    @Test
    fun `cells without a box join their texts`() {
        val cells = listOf(IRComponent(id = "x", name = "x", properties = listOf(display("CONTENTS")), _tag = "td", _text = "Do "),
            read(display("CONTENTS"), tag = "td"))
        val table = IRComponent(id = "t", name = "t", _tag = "table",
            children = listOf(IRComponent(id = "r", name = "r", _tag = "tr", children = cells)))
        assertThisIsStyled("Do Read this now", TableContentsFixup.resolve(table).children!!.single().children!!.single())
    }

    @Test
    fun `children of an element without a box keep all they have`() {
        val kid = read().copy(lang = "de", markerText = "1.")
        val wrapper = IRComponent(id = "w", name = "w", properties = listOf(display("CONTENTS")), children = listOf(kid))
        assertEquals(kid, ContentsUnboxing.resolve(IRComponent(id = "p", name = "p", children = listOf(wrapper))).children!!.single())
    }

    @Test
    fun `a clamp cuts the range with the text and leaves the marker plain`() {
        // line-clamp: 1; white-space: pre — "two\nthr" is bold.
        val c = IRComponent(id = "a", name = "a", _text = "one two\nthree",
            properties = listOf(p("LineClamp", """{"type":"lines","count":1}"""), p("WhiteSpace", "\"PRE\"")),
            textStyles = listOf(IRTextStyle(4, 11, bolder = true), IRTextStyle(11, 13, italic = true)))
        val cut = ClampCut.resolve(c, emptyList(), 358f)
        assertEquals("one two…", cut._text)
        assertEquals(listOf("two"), bold(cut))
    }

    @Test
    fun `a range past the text is logged`() {
        PropertyTracker.reset()
        assertNull(PhraseStyles.spans(listOf(IRTextStyle(6, 12, bolder = true)), "Hello world", emptyList()))
        assertTrue(PropertyTracker.isUnhandled("TextStyles::range-past-text"))
    }

    @Test
    fun `the ranges alone`() {
        val c = read()
        assertSame(c, TextRanges.moved(c, 0))
        val whole = IRDecoration("overline")
        val plain = c.copy(textStyles = null, decorations = listOf(whole))
        assertSame(plain, TextRanges.moved(plain, 3))
        // A line under the whole text stays one; ranges behind the end go, and "no lines" is not "absent".
        assertEquals(listOf(whole), TextRanges.cut(c.copy(decorations = listOf(whole, IRDecoration("underline", start = 5, end = 9))), 4).decorations)
        val none = TextRanges.cut(c, 5)
        assertNull(none.textStyles)
        assertEquals(emptyList<IRDecoration>(), none.decorations)
        // An offset near the largest Int does not wrap around.
        val far = c.copy(textStyles = listOf(IRTextStyle(0, Int.MAX_VALUE, bolder = true)))
        assertEquals(Int.MAX_VALUE, TextRanges.moved(far, 5).textStyles!!.single().end)
        // Only ranged lines go to another box.
        val box = IRComponent(id = "b", name = "b", _text = "this")
        assertEquals(box, TextRanges.taken(box, plain))
        assertThisIsStyled("this", TextRanges.taken(box, c, from = 5, to = 9))
    }
}
