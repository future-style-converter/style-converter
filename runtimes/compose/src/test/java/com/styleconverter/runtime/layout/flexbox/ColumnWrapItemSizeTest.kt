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
    private fun item(from: String = "", to: String = "", align: String = """"START"""", doc: String = DOC): String {
        val changed = if (from.isEmpty()) doc else doc.replace(from, to)
        assertTrue(from, from.isEmpty() || changed != doc)
        val text = changed.replace(""""AlignSelf","data":"START"""", """"AlignSelf","data":$align""")
        val first = SlotComposer.compose(IRDocumentDecoder.decode(text)).first().children!!.first()
        fun px(type: String) = ValueExtractors.extractDp(first.properties.lastOrNull { it.type == type }?.data)
            ?.value?.toInt()?.toString() ?: "auto"
        return px("Width") + " x " + px("Height")
    }

    @Test
    fun `the item keeps the height it had in the container`() {
        assertEquals("200 x 200", item())
        // A line of 150 has room for one float only: both fits agree, no height to declare.
        assertEquals("150 x auto", item(""""px":200""", """"px":150"""))
        // A container as wide as the line, too.
        assertEquals("200 x auto", item("""{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderRight""",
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
    fun `an item that stretches declares the width of its line, also when its height does not change`() {
        assertEquals("150 x auto", item(""""px":200""", """"px":150""", """"AUTO""""))
        // The line is as wide as the container, unless align-content packs the lines.
        val wide = """"px":100}},{"type":"BorderRightWidth""""
        fun packed(to: String) = item(wide, """"px":300}},${to}{"type":"BorderRightWidth"""", """"AUTO"""")
        assertEquals("300 x auto", packed(""))
        assertEquals("200 x auto", packed("""{"type":"AlignContent","data":"FLEX_START"},"""))
    }

    @Test
    fun `a container with a height is one line while its items fit in it`() {
        val end = """"px":200}}],"slot":{"parent":"c1"}}]}"""
        val tall = DOC.replace(end, """"px":200}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"c1"}}]}""")
        fun height(px: Int, extra: String = "") = item("""{"type":"BorderRightWidth"""",
            """{"type":"Height","data":{"type":"length","px":$px}},${extra}{"type":"BorderRightWidth"""", """"AUTO"""", tall)
        assertEquals("200 x 200", height(220))
        // 200 + 20 do not fit: two lines, whose widths are not known here.
        assertEquals("auto x auto", height(219))
        assertEquals("auto x auto", height(220, """{"type":"RowGap","data":{"px":1}},"""))
        // The second item has no height to count with.
        assertEquals("auto x auto", item("""{"type":"BorderRightWidth"""",
            """{"type":"Height","data":{"type":"length","px":900}},{"type":"BorderRightWidth"""", """"AUTO""""))
    }

    @Test
    fun `an empty item stretches too`() {
        val first = DOC.substringAfter("\n").substringBefore("\n{\"id\":\"i1__0__0")
        val floats = DOC.substringAfter(first + "\n").substringBefore("{\"id\":\"i1__1")
        val empty = DOC.replace(floats, "").replace("""{"type":"AlignSelf"""", """{"type":"Height","data":{"type":"length","px":16}},{"type":"AlignSelf"""")
        assertEquals("200 x 16", item(align = """"AUTO"""", doc = empty))
        assertEquals("0 x 16", item(doc = empty))
    }

    @Test
    fun `a float with a border counts with its border box`() {
        fun bordered(sizing: String, width: Int = 1) = DOC.replace("""{"type":"Float","data":"LEFT"},""",
            """{"type":"Float","data":"LEFT"},{"type":"BoxSizing","data":"$sizing"},{"type":"BorderLeftWidth","data":{"px":$width}},""")
        assertEquals("200 x 200", item(doc = bordered("BORDER_BOX")))
        // Wider than its width says.
        assertEquals("auto x auto", item(doc = bordered("CONTENT_BOX")))
        assertEquals("auto x auto", item(doc = bordered("BORDER_BOX", width = 101)))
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
