package com.styleconverter.runtime.table

// Wave 57 (L6 U4) — wire: css-tables/baseline-vertical, its first table (two
// 70 x 116 px cells). Swift twin: VerticalTableFlowTests.swift, which rasters it.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.text.VerticalFlowSides
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalTableFlowTest {

    private val table = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$WIRE]}""")).single()

    @Test
    fun `the table's own mode names the sides its rows and cells start from`() {
        fun sides(mode: String, direction: String = "LTR") = VerticalFlowSides.of(
            table.properties.map { if (it.type == "WritingMode") it.copy(data = str(mode)) else it } +
                com.styleconverter.runtime.core.ir.IRProperty("Direction", str(direction)))
        // The two tables of the page.
        assertEquals(VerticalFlowSides(blockStartRight = false, inlineStartBottom = false, rtl = false), VerticalFlowSides.of(table.properties))
        assertEquals(true, sides("VERTICAL_RL")!!.blockStartRight)
        // css-tables/collapsed-border-vertical-lr-rtl-overflow.
        assertEquals(true, sides("VERTICAL_LR", "RTL")!!.inlineStartBottom)
        // sideways-lr runs upwards, so its rtl runs down again.
        assertEquals(true, sides("SIDEWAYS_LR")!!.inlineStartBottom)
        assertEquals(false, sides("SIDEWAYS_LR", "RTL")!!.inlineStartBottom)
        assertNull(sides("HORIZONTAL_TB"))
    }

    @Test
    fun `upright text runs from the top even in an rtl table`() {
        // css-writing-modes/direction-upright-002, what its first box declares
        // and its table inherits. css-writing-modes-4 §5.1: the USED direction
        // of upright text is ltr in the two vertical modes.
        val declared = IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"u","name":"u","properties":[$UPRIGHT]}]}"""
        ).components.single().properties
        fun sides(mode: String, orientation: String = "UPRIGHT") = VerticalFlowSides.of(declared.map {
            when (it.type) {
                "WritingMode" -> it.copy(data = str(mode))
                "TextOrientation" -> it.copy(data = str(orientation))
                else -> it
            }
        })!!
        for (mode in listOf("VERTICAL_RL", "VERTICAL_LR")) {
            assertEquals(mode, false, sides(mode).inlineStartBottom)
            // A, B, C from the top (three 22 px cells, 2 px spacing), where C stood first.
            assertEquals(listOf(2, 26, 50), VerticalTableFlow.offsets(
                listOf(22, 22, 22), 2, 2, fromEnd = sides(mode).inlineStartBottom, extent = 74))
            // Any other orientation keeps rtl: the text runs up from the bottom.
            assertEquals(mode, true, sides(mode, "MIXED").inlineStartBottom)
            assertEquals(mode, true, sides(mode, "SIDEWAYS").inlineStartBottom)
            // Compose still mirrors by the declared direction, which the flex turn undoes.
            assertEquals(mode, true, sides(mode).rtl)
        }
        // The property has no effect in the sideways modes (the page's boxes 4 and 5).
        assertEquals(true, sides("SIDEWAYS_RL").inlineStartBottom)
        assertEquals(false, sides("SIDEWAYS_LR").inlineStartBottom)
    }

    @Test
    fun `cells follow each other down the row`() {
        val cells = TableBoxTree.rowsOf(table.children, useUaTagDefaults = true).single().children!!
        assertEquals(2, cells.size)
        // Chrome: green boxes 116 px apart (28 and 144).
        assertEquals(listOf(0, 116), VerticalTableFlow.offsets(listOf(116, 116), 0, 0, fromEnd = false, extent = 232))
        // From the bottom or the right: the same places, counted from there.
        assertEquals(listOf(116, 0), VerticalTableFlow.offsets(listOf(116, 116), 0, 0, fromEnd = true, extent = 232))
        // border-spacing frames and separates; a shared border overlaps.
        assertEquals(listOf(2, 14), VerticalTableFlow.offsets(listOf(10, 20), 2, 2, fromEnd = false, extent = 36))
        assertEquals(listOf(0, 8), VerticalTableFlow.offsets(listOf(10, 20), -2, 0, fromEnd = false, extent = 28))
    }

    @Test
    fun `the renderer hands vertical tables over before the horizontal applier`() {
        // A composable cannot run here, so the call site is pinned as text.
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir), anchor).readText()
        val vertical = source.indexOf("VerticalTableFlow.Table(\n                        component, verticalSides")
        assertTrue(vertical > 0 && vertical < source.indexOf("                TableApplier.Table(\n"))
    }

    private fun str(s: String) = kotlinx.serialization.json.JsonPrimitive(s)

    private companion object {
        const val UPRIGHT = """{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"UPRIGHT"},{"type":"Direction","data":"RTL"}"""
        const val WIRE = """{"id":"a","name":"a","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"WritingMode","data":"VERTICAL_LR"}],"meta":{"sourceTag":"table","role":"ws-after"}},
{"id":"b","name":"b","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"slot":{"parent":"a"},"meta":{"sourceTag":"tr"}},
{"id":"c","name":"c","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BASELINE"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]}],"slot":{"parent":"b"},"meta":{"sourceTag":"td"}},
{"id":"d","name":"d","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c"}},
{"id":"e","name":"e","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BASELINE"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]}],"slot":{"parent":"b"},"meta":{"sourceTag":"td"}},
{"id":"f","name":"f","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"e"}}"""
    }
}
