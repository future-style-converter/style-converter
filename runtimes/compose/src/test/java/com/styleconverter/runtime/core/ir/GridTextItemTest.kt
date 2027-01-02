package com.styleconverter.runtime.core.ir

import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 64: the text of a flex box that moves it is an item. Twin: GridTextItemTests.swift. */
class GridTextItemTest {

    private fun box(vararg look: Pair<String, String>, tag: String = "div", text: String = "Send"): IRComponent {
        val properties = (listOf("Display" to "FLEX") + look).joinToString(",") { (type, word) -> """{"type":"$type","data":"$word"}""" }
        return SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"a","name":"a","text":"$text","meta":{"sourceTag":"$tag"},"properties":[$properties]}]}""")).single()
    }

    @Test
    fun `a text that is moved along its line becomes an item`() {
        for (word in listOf("CENTER", "FLEX_END", "END", "RIGHT", "SPACE_AROUND", "SPACE_EVENLY")) {
            val moved = box("JustifyContent" to word)
            assertEquals(word, listOf("Send"), moved.children?.map { it._text })
            assertNull(word, moved._text)
        }
        for (look in listOf(arrayOf("FlexDirection" to "ROW_REVERSE"), arrayOf("FlexDirection" to "COLUMN", "JustifyContent" to "CENTER"),
            arrayOf("FlexDirection" to "COLUMN", "AlignItems" to "CENTER"), arrayOf("FlexDirection" to "COLUMN_REVERSE", "Height" to "AUTO"),
            arrayOf("Display" to "INLINE_FLEX", "FlexDirection" to "COLUMN", "JustifyContent" to "CENTER", "Height" to "AUTO")))
            assertEquals(look.toList().toString(), 1, box(*look).children?.size)
    }

    /** css-display-3 §2.7: a tab written as `inline-flex` is a block in the row it stands in. */
    @Test
    fun `an inline-flex item of a row is a flex box`() {
        fun tab(parent: String, more: String = "") = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"r","name":"r","meta":{"sourceTag":"div"},"properties":[{"type":"Display","data":"$parent"}]},
            {"id":"a","name":"a","text":"Home","meta":{"sourceTag":"a"},"slot":{"parent":"r"},
             "properties":[{"type":"Display","data":"INLINE_FLEX"},{"type":"JustifyContent","data":"CENTER"}$more]}]}""")).single().children!!.single()
        for (parent in listOf("FLEX", "GRID")) assertEquals(parent, listOf("Home"), tab(parent).children?.map { it._text })
        assertEquals("Home", tab("BLOCK")._text)
        assertEquals("Home", tab("FLEX", """,{"type":"Position","data":"ABSOLUTE"}""")._text)
    }

    @Test
    fun `every other text stays the label of its box`() {
        for (look in listOf(arrayOf(), arrayOf("JustifyContent" to "FLEX_START"), arrayOf("JustifyContent" to "SPACE_BETWEEN"),
            arrayOf("AlignItems" to "CENTER"), arrayOf("FlexDirection" to "ROW_REVERSE", "JustifyContent" to "FLEX_END"),
            arrayOf("FlexDirection" to "ROW_REVERSE", "JustifyContent" to "START"), arrayOf("FlexDirection" to "COLUMN_REVERSE", "JustifyContent" to "FLEX_END"),
            arrayOf("Display" to "BLOCK", "JustifyContent" to "CENTER"), arrayOf("WritingMode" to "VERTICAL_RL", "JustifyContent" to "CENTER"),
            // As wide as its text: no room.
            arrayOf("Display" to "INLINE_FLEX", "JustifyContent" to "CENTER")))
            assertEquals(look.toList().toString(), "Send", box(*look)._text)
        val blank = IRComponent(id = "b", name = "b", _text = " ")
        assertSame(blank, GridTextItem.applied(blank))
    }
}
