package com.styleconverter.runtime.content

// Wave 58 (L9 U3) — a sized inline-block `::before` / `::after` on its element's
// text line. Buckets as in the per-test IR of css-cascade/scope-pseudo-element.
// Twin: PseudoInlineBoxTests.swift, same rows.

import com.styleconverter.runtime.core.ir.IRTextStyle
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PseudoInlineBoxTest {

    /** The composed host: [props] and [rest] as wire JSON, under a root with [rootProps]. */
    private fun host(props: String, rest: String, rootProps: String = ""): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[
                {"id":"root","name":"root","properties":[$rootProps]},
                {"id":"host","name":"host","properties":[$props],"slot":{"parent":"root"},$rest}]}"""))[0].children!![0]

    private fun IRComponent.data(type: String) = properties.lastOrNull { it.type == type }?.data?.toString()

    // css-cascade/scope-pseudo-element, the first and the second box.
    private fun boxed(role: String, letter: String, text: String) = """"text":"$text","pseudos":{"$role":{
        "properties":{"content":"\"$letter\"","width":"20px","height":"20px","display":"inline-block",
        "background-color":"tomato"},"_text":"$letter"}}"""

    @Test
    fun `a sized inline-block stands on the line of its host's word`() {
        val before = host("", boxed("before", "B", " Foo"))
        assertEquals("\"FLEX\"", before.data("Display"))
        assertEquals("\"FLEX_START\"", before.data("AlignItems"))
        assertEquals(listOf("B", "\u00A0Foo"), before.children!!.map { it._text })
        // `tomato`: a named colour outside the sixteen basic ones.
        assertNotNull(before.children!![0].data("BackgroundColor"))
        val after = host("", boxed("after", "A", "Foo "))
        assertEquals(listOf("Foo\u00A0", "A"), after.children!!.map { it._text })
        assertNull(after._text)
    }

    /** Wave 58 (L47): the word becomes a box of its own and stays bold. */
    @Test
    fun `a bold word stays bold beside the box`() {
        val meta = ""","meta":{"textStyles":[{"start":0,"end":3,"fontWeight":"bolder"}]}"""
        val after = host("", boxed("after", "A", "Foo ") + meta)
        assertEquals(listOf(IRTextStyle(0, 3, bolder = true)), after.children!![0].textStyles)
    }

    @Test
    fun `a line the row cannot reproduce has the box as a member`() {
        // Wave 60 (PseudoSpan): the box and the text are one line of the host. Two words break inside the text; a flex
        // item could not follow. An empty box stands on its bottom edge, not on its top.
        for (box in listOf(host("", boxed("before", "B", "Foo bar")), host("""{"type":"TextAlign","data":"CENTER"}""", boxed("before", "B", "Foo")),
            host("", boxed("before", "B", "Foo"), """{"type":"Direction","data":"RTL"}"""),
            host("", boxed("before", "B", "Foo").replace("\"width\":\"20px\",", "")), host("", boxed("before", "", "Foo")))) {
            assertNull(box.data("Display"))
            assertEquals("host::before", box.children!!.first().id)
        }
    }
}
