package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 — `overflow: auto` and `scroll` mean `visible` on a table (CSS 2.1
 * errata s.11.1.1b). The tables are CSS2/css21-errata/s-11-1-1b-003's and
 * -008's, verbatim. Swift twin: TableOverflowTests, which also draws the page.
 */
class TableOverflowTest {

    private fun kept(json: String) = TableOverflow.resolve(
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[$json]}""").components.first()
    ).properties.map { it.type }.filter { it.startsWith("Overflow") }

    @Test
    fun `only scrolling on table parts is dropped`() {
        assertEquals(emptyList<String>(), kept(TABLE_003))
        // `hidden` does apply to a table.
        assertEquals(listOf("OverflowX", "OverflowY"), kept(TABLE_008))
        assertEquals(listOf("OverflowX", "OverflowY"), kept(TABLE_003.replace("\"table\"", "\"div\"")))
    }

    /** Wave 63: `tbody { overflow: auto }`, the usual try at a scrolling body, left the table with one column. */
    @Test
    fun `a table whose rows or groups say it keeps its columns`() {
        fun cols(overflow: String, collapse: String): Int? {
            val scroll = """{"type":"OverflowX","data":"$overflow"},{"type":"OverflowY","data":"$overflow"}"""
            fun box(id: String, tag: String, parent: String, properties: String = "", text: String = "") =
                """{"id":"$id","name":"$id","properties":[$properties],"slot":{"parent":"$parent"},$text"meta":{"sourceTag":"$tag"}}"""
            fun cell(id: String, row: String) = box(id, "td", row, LINE, """"text":"$id",""")
            val table = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[
                {"id":"t","name":"t","properties":[{"type":"BorderCollapse","data":"$collapse"}],"meta":{"sourceTag":"table"}},${listOf(
                box("g", "tbody", "t", scroll), box("r", "tr", "g", scroll), cell("a", "r"), cell("b", "r"),
                box("s", "tr", "g"), cell("c", "s"), cell("d", "s")).joinToString(",")}]}""")).single()
            return TableSpanGrid.of(CollapsedBorderConflict.resolve(table))?.cols
        }
        assertEquals(listOf(2, 2, 2), listOf("VISIBLE", "AUTO", "SCROLL").map { cols(it, "SEPARATE") })
        assertEquals(listOf(2, 2, 2), listOf("VISIBLE", "AUTO", "SCROLL").map { cols(it, "COLLAPSE") })
        // Browsers cut at a group with `hidden`, which the tracks do not.
        assertEquals(null, cols("HIDDEN", "SEPARATE"))
    }

    /** The renderer needs a device to run; pin that it asks. */
    @Test
    fun `the renderer resolves every component`() {
        assertTrue("TableOverflow.resolve(" in
            File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText())
    }

    private companion object {
        val LINE = listOf("Top", "Right", "Bottom", "Left").joinToString(",") {
            """{"type":"Border${it}Width","data":{"px":1}},{"type":"Border${it}Style","data":"SOLID"}""" }
        const val TABLE_003 = """{"id":"wpt__css2__css21-errata__s-11-1-1b-003__1-141","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__1","properties":[{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}}"""
        const val TABLE_008 = """{"id":"wpt__css2__css21-errata__s-11-1-1b-008__1-162","name":"wpt__CSS2__css21-errata__s-11-1-1b-008__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"TableLayout","data":"FIXED"}],"meta":{"sourceTag":"table"}}"""
    }
}
