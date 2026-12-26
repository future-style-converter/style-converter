package com.styleconverter.runtime.lists

// Wave 58, lane L25, U5: where the first line of a list item stands. The items
// are those of WPT css-lists/change-list-style-type-002 (per-test IR).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListMarkerFirstLineTest {

    private fun px(type: String, v: Int) = IRProperty(type, Json.parseToJsonElement("""{"px":$v}"""))
    private fun box(props: List<IRProperty>, text: String? = null, vararg children: IRComponent) =
        IRComponent(id = "x", name = "x", properties = props, _text = text, children = children.toList())

    private val flat = listOf(px("MarginTop", 0), px("PaddingTop", 0), px("BorderTopWidth", 0))
    private val paragraph = listOf(px("MarginTop", 16), px("PaddingTop", 0), px("BorderTopWidth", 0))

    @Test
    fun `an item with its own text or a flush child starts at the top`() {
        assertTrue(ListMarkerRow.firstLineIsAtTop(box(flat, "One")))
        assertTrue(ListMarkerRow.firstLineIsAtTop(box(flat, null, box(flat, "One"))))
        assertTrue(ListMarkerRow.firstLineIsAtTop(box(emptyList())))
    }

    @Test
    fun `items 2 to 5 of change-list-style-type-002 start lower`() {
        val p = box(paragraph, "Two")
        assertFalse(ListMarkerRow.firstLineIsAtTop(box(flat, null, p)))
        // Item 4: an empty paragraph first. Item 5: the paragraph one level down.
        assertFalse(ListMarkerRow.firstLineIsAtTop(box(flat, null, box(paragraph), p)))
        assertFalse(ListMarkerRow.firstLineIsAtTop(box(flat, null, box(flat, null, p))))
    }

    @Test
    fun `padding and border above the line count, an absolute child does not`() {
        assertFalse(ListMarkerRow.firstLineIsAtTop(box(listOf(px("PaddingTop", 5)), "One")))
        assertFalse(ListMarkerRow.firstLineIsAtTop(box(flat, null, box(listOf(px("BorderTopWidth", 5)), "One"))))
        val absolute = box(listOf(IRProperty("Position", Json.parseToJsonElement("\"ABSOLUTE\"")), px("MarginTop", 9)), "x")
        assertTrue(ListMarkerRow.firstLineIsAtTop(box(flat, null, absolute, box(flat, "One"))))
    }
}
