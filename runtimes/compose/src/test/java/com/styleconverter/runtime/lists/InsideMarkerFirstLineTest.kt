package com.styleconverter.runtime.lists

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 (lane L15, U3) — an `inside` marker belongs to the item's first line
 * only (css-lists-3 §3.5, CSS 2.1 §9.2.1.1). Twin of InsideMarkerFirstLineTests.swift,
 * which also draws the picture.
 *
 * Real wire: css-lists/change-list-style-position-001 of wave57-final, its list
 * alone, names shortened and the declarations with no effect left out.
 */
class InsideMarkerFirstLineTest {

    private fun item(json: String = DOC): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(json)).first().children!!.first()

    private fun split(item: IRComponent = item(), position: ListStylePosition? = ListStylePosition.INSIDE) =
        InsideMarkerFirstLine.split(position, item, "\u2022", listOf("ListStyleType" to JsonPrimitive("disc")))

    @Test
    fun `the marker goes with the text and the block starts at the item's edge`() {
        val box = split()!!
        // The item makes no second marker, neither by its tag nor by its display.
        assertNull(box._tag)
        assertNull(box._text)
        assertEquals(JsonPrimitive("BLOCK"), box.properties.single { it.type == "Display" }.data)
        // An anonymous list with the marker and the text, then the block as it was.
        val (list, block) = box.children!!
        assertEquals("ul", list._tag)
        assertEquals(JsonPrimitive("disc"), list.properties.single { it.type == "ListStyleType" }.data)
        val line = list.children!!.single()
        assertEquals(listOf("li", "\u2022", "inline"), listOf(line._tag, line.markerText, line._text))
        assertEquals(item().children!!.single(), block)
    }

    @Test
    fun `every other item keeps its marker row`() {
        assertNull(split(position = ListStylePosition.OUTSIDE))
        assertNull(split(position = null))
        // Text alone; a box before the text; an inline box on the marker's line.
        assertNull(split(item().copy(runs = null, children = null)))
        assertNull(split(item(DOC.replace("""[{"text":"inline "},""", """[{"text":" "},"""))))
        val block = """"name":"div","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":20}},{"type":"Display","data":"BLOCK"}"""
        assertTrue(DOC.contains(block))
        assertNull(split(item(DOC.replace(block, block.replace("BLOCK", "INLINE_BLOCK")))))
        // Text after the block needs a second anonymous line: not built.
        assertNull(split(item(DOC.replace("""{"child":"div"}]""", """{"child":"div"},{"text":"x"}]"""))))
        // Without a `display` the tag decides; the wire leaves a `<div>`'s out.
        val untold = DOC.replace(block, block.replace(""",{"type":"Display","data":"BLOCK"}""", ""))
        assertEquals(2, split(item(untold))!!.children!!.size)
    }

    @Test
    fun `the renderer asks before it draws the row`() {
        // A composition cannot be laid out on the JVM, so the call is checked in the source.
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        val call = source.indexOf(".split(listConfig?.listStylePosition, child, marker, parentListPairs)")
        assertTrue(call in 1 until source.indexOf("val markerStyle = ListMarkerTextStyle.forItem(inheritedTextStyle, textColor)"))
    }

    private companion object {
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"ul-010","name":"ul","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":40}},{"type":"MarginTop","data":{"px":16}},{"type":"MarginBottom","data":{"px":16}},{"type":"PaddingLeft","data":{"px":40}},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"ul"}},{"id":"li-011","name":"li","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":40}},{"type":"Display","data":"LIST_ITEM"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"ul-010"},"text":"inline","meta":{"sourceTag":"li","runs":[{"text":"inline "},{"child":"div"}]}},{"id":"div-012","name":"div","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":20}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"li-011"},"text":"axxx"}]}"""
    }
}
