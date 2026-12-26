package com.styleconverter.runtime.lists

// Wave 58 (L9 U8) — the triangles of css-counter-styles/disclosure-styles: the
// generated one on its paragraph's line (PseudoFirstLine), the marker without a
// taller row (ListMarkerFaceLine). Buckets as in the document's per-test IR.

import com.styleconverter.runtime.content.PseudoFirstLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

class DisclosureTriangleTest {

    /** The composed host: [props] and [rest] as wire JSON, under a root with [rootProps]. */
    private fun host(props: String, rest: String, rootProps: String = ""): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[
                {"id":"root","name":"root","properties":[$rootProps]},
                {"id":"host","name":"host","properties":[$props],"slot":{"parent":"root"},$rest}]}"""))[0].children!![0]

    @Test
    fun `a paragraph's generated text goes to the paragraph's line`() {
        // css-counter-styles/disclosure-styles: the <p>, and an <li> of css-lists/counter-list-item.
        fun wants(tag: String, props: String = "", ua: Boolean = true): Boolean {
            val c = host(props, """"text":"closed ltr","meta":{"sourceTag":"$tag"},
                "pseudos":{"before":{"properties":{"content":"\"\u25b8\" \" \""},"_text":"\u25b8 "}}""")
            return PseudoFirstLine.alignsByBaseline(c, c.properties, ua)
        }
        assertEquals(true, wants("p"))
        assertEquals(false, wants("p", ua = false))
        assertEquals(false, wants("li"))
        assertEquals(false, wants("p", """{"type":"MarginTop","data":{"px":0}}"""))
        assertEquals(true, wants("div", """{"type":"MarginTop","data":{"px":7}}"""))
        assertEquals(false, wants("p", """{"type":"WritingMode","data":"VERTICAL_LR"}"""))
    }

    /** css-counter-styles/disclosure-styles: 22px rows, the face's line is 18. */
    @Test
    fun `only a triangle keeps the line of the text face`() {
        assertEquals(listOf(true, true, false, false, false),
            listOf("\u25b8 ", "\u25be ", "1.", "\u2022", " ").map { ListMarkerFaceLine.isShape(it) })
        assertEquals(-3, ListMarkerFaceLine.shift(faceBaseline = 15, glyphBaseline = 18))
    }
}
