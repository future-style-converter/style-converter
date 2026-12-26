package com.styleconverter.runtime.layout.flexbox

// Wave 59 (lane L6) — the document of css-flexbox/align-self-016, names shortened.
// Twin: ColumnWrapItemSizeTests.swift. SEEN FAILING without the fix: with
// `resolved` returning its input the item has no height of its own.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColumnWrapItemSizeTest {

    /** "width x height" the first item declares after the tree rules. */
    private fun item(from: String = "", to: String = "", align: String = """"START""""): String {
        val changed = if (from.isEmpty()) DOC else DOC.replace(from, to)
        assertTrue(from, from.isEmpty() || changed != DOC)
        val text = changed.replace(""""AlignSelf","data":"START"""", """"AlignSelf","data":$align""")
        val first = SlotComposer.compose(IRDocumentDecoder.decode(text)).first().children!!.first()
        fun px(type: String) = ValueExtractors.extractDp(first.properties.lastOrNull { it.type == type }?.data)
            ?.value?.toInt()?.toString() ?: "auto"
        return px("Width") + " x " + px("Height")
    }

    @Test
    fun `the item keeps the height it had in the container`() {
        assertEquals("200 x 200", item())
        // A line of 150 has room for one float only: both fits agree, nothing to declare.
        assertEquals("auto x auto", item(""""px":200""", """"px":150"""))
        // A container as wide as the line, too.
        assertEquals("auto x auto", item("""{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderRight""",
            """{"type":"Width","data":{"type":"length","px":200}},{"type":"BorderRight"""))
    }

    @Test
    fun `a stretched item takes the whole line`() {
        // A line of 250: the floats need 200, and only an item that stretches is wider.
        fun wide(align: String) = item(""""px":200""", """"px":250""", align)
        assertEquals("200 x 200", wide(""""START""""))
        for (align in listOf(""""AUTO"""", """"NORMAL"""", """"STRETCH"""")) assertEquals(align, "250 x 200", wide(align))
        // `auto` is the container's align-items.
        assertEquals("200 x 200", item(""""data":"WRAP"}""", """"data":"WRAP"},{"type":"AlignItems","data":"CENTER"}""", """"AUTO""""))
    }

    @Test
    fun `an unproven size is left alone`() {
        assertEquals("auto x auto", item(""""Float","data":"LEFT"""", """"Float","data":"RIGHT""""))
        assertEquals("auto x auto", item(""""WRAP"""", """"NOWRAP""""))
        assertEquals("auto x auto", item(""""BorderRightStyle","data":"SOLID"""", """"BoxSizing","data":"BORDER_BOX""""))
    }

    private companion object {
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"c1","name":"c1","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"},{"type":"FlexWrap","data":"WRAP"},{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderRightWidth","data":{"px":100}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},
{"id":"i1__0","name":"i1__0","properties":[{"type":"AlignSelf","data":"START"},{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":180},"stops":[{"color":{"srgb":{"r":1,"g":0,"b":0}},"position":50},{"color":{"srgb":{"r":0,"g":0.5,"b":0}},"position":50}]}]}],"slot":{"parent":"c1"},"meta":{"role":"ws-after"}},
{"id":"i1__0__0","name":"i1__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5,"b":0}}}],"slot":{"parent":"i1__0"},"meta":{"role":"ws-after"}},
{"id":"i1__0__1","name":"i1__0__1","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5,"b":0}}}],"slot":{"parent":"i1__0"}},
{"id":"i1__1","name":"i1__1","properties":[{"type":"Width","data":{"type":"length","px":200}}],"slot":{"parent":"c1"}}]}"""
    }
}
