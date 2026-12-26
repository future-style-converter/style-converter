package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 lane L49 — ordinary documents the review of the wave's table rules named.
 * No corpus page has these shapes. The Swift twin is TableGuardsTests.
 */
class TableGuardsTest {

    /** One component of the wire. */
    private fun part(id: String, parent: String?, tag: String?, properties: String = "", text: String? = null, meta: String = ""): String {
        val said = listOfNotNull(tag?.let { """"sourceTag":"$it"""" }, meta.ifEmpty { null })
        return """{"id":"$id","name":"$id","properties":[$properties]""" +
            (parent?.let { ""","slot":{"parent":"$it"}""" } ?: "") + (text?.let { ""","text":"$it"""" } ?: "") +
            (if (said.isEmpty()) "" else ""","meta":{${said.joinToString(",")}}""") + "}"
    }

    private fun root(vararg parts: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[${parts.joinToString(",")}]}""")).first()

    private val line = """{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"}"""

    private fun ruled(width: String) = root(
        part("t", null, "table", """{"type":"BorderCollapse","data":"COLLAPSE"}$width"""), part("r", "t", "tr"),
        part("a", "r", "td", line, "Name"), part("b", "r", "td", line, "A sentence longer than the screen"))

    @Test
    fun `a percentage width is the layout's to know`() {
        fun fills(width: String) = TableSpanGrid.of(CollapsedBorderConflict.resolve(ruled(width)))!!.fills
        assertTrue(fills(""",{"type":"Width","data":{"type":"percentage","value":100}}"""))
        assertEquals(listOf(false, false, false), listOf("", """,{"type":"Width","data":"auto"}""",
            """,{"type":"Width","data":{"type":"length","px":300}}""").map(::fills))
        // The logical name of the same size.
        assertEquals(listOf(true, false, false), listOf("100", "{\"px\":200}", "\"auto\"").map { fills(""",{"type":"InlineSize","data":$it}""") })
        // What TableSpanLayout then makes of it: columns of 40 and 300 in a room of 400.
        val grid = TableSpanGrid.of(CollapsedBorderConflict.resolve(ruled("")))!!
        assertEquals(400.0, TableSpanGrid.columnWidths(grid.copy(tableWidth = 400.0), listOf(40.0, 300.0), 0.0).sum(), 0.001)
    }

    @Test
    fun `columns too wide for the place give way down to their longest word`() {
        val table = CollapsedBorderConflict.resolve(ruled(""))
        val grid = TableSpanGrid.of(table)!!
        // "Name" is one word of 40, the sentence 300 with a longest word of 60.
        val wide = TableSpanGrid.columnWidths(grid, listOf(40.0, 300.0), 0.0)
        assertEquals(listOf(40.0, 160.0), TableSpanGrid.fitted(grid, wide, listOf(40.0, 60.0), 200.0, 0.0))
        assertEquals(listOf(40.0, 60.0), TableSpanGrid.fitted(grid, wide, listOf(40.0, 60.0), 50.0, 0.0))    // it overflows
        assertEquals(wide, TableSpanGrid.fitted(grid, wide, listOf(40.0, 60.0), 340.0, 0.0))                 // it fits
        assertEquals(listOf(40.0, 145.0), TableSpanGrid.fitted(grid, wide, listOf(40.0, 60.0), 200.0, 5.0))  // three spacings
        assertEquals(listOf(98.0, 260.0), TableSpanGrid.fitted(grid, listOf(98.0, 600.0), listOf(16.0, 16.0), 358.0, 0.0))   // "Second row"
    }

    @Test
    fun `text that cannot wrap keeps its column wide`() {
        fun fixed(table: IRComponent): List<Boolean> {
            val grid = TableSpanGrid.of(CollapsedBorderConflict.resolve(table))!!
            return grid.cells.map { TableSpanGrid.unbreakable(grid, it) }
        }
        fun space(value: String) = """{"type":"WhiteSpace","data":"$value"}"""
        fun page(table: String = "", row: String = "", cell: String = "") = root(
            part("t", null, "table", """{"type":"BorderCollapse","data":"COLLAPSE"}""" + (if (table == "") "" else ",$table")), part("r", "t", "tr", row),
            part("a", "r", "td", line, "ada@example.org"), part("b", "r", "td", line + (if (cell == "") "" else ",$cell"), "Two words"))
        assertEquals(listOf(true, false), fixed(page()))
        // Declared on the cell, or inherited from the table; the nearest one decides.
        assertEquals(listOf(true, true), fixed(page(cell = space("NOWRAP"))))
        assertEquals(listOf(true, true), fixed(page(table = space("NOWRAP"))))
        assertEquals(listOf(true, false), fixed(page(table = space("NOWRAP"), cell = space("NORMAL"))))
        // One bold word in a sentence does not hold the sentence together.
        val bold = root(part("t", null, "table", """{"type":"BorderCollapse","data":"COLLAPSE"}"""), part("r", "t", "tr"),
            part("c", "r", "td", line, "A long sentence", """"runs":[{"text":"A "},{"child":"w"},{"text":" sentence"}]"""), part("w", "c", "b", text = "long"))
        assertEquals(listOf(false), fixed(bold))
    }

    private fun looseBlock(child: String) = root(
        part("t", null, null, """{"type":"Display","data":"TABLE"}"""),
        part("r", "t", null, """{"type":"Display","data":"TABLE_ROW"}"""), part("d", "r", null), child)

    @Test
    fun `an image or a control in a loose block is content`() {
        val width = """{"type":"Width","data":{"type":"length","px":50}}"""
        for (tag in listOf("img", "input", "button", "progress")) {
            val cell = TableContentsFixup.resolve(looseBlock(part("x", "d", tag, width))).children!![0].children!![0]
            assertEquals(tag, cell.children!![0].children!![0]._tag)
        }
        val inline = looseBlock(part("x", "d", null, """{"type":"Display","data":"INLINE_BLOCK"}"""))
        assertEquals("d", TableContentsFixup.resolve(inline).children!![0].children!![0].children!![0].id)
        // A block with nothing in it is still one margin.
        val empty = TableContentsFixup.resolve(looseBlock(part("x", "d", null, width))).children!![0].children!![0]
        assertEquals("r#margin", empty.children!!.single().id)
    }

    @Test
    fun `the bold words go with the text of a table`() {
        val table = TableContentsFixup.resolve(root(part("t", null, null, """{"type":"Display","data":"TABLE"}""", "Total 42",
            """"lang":"de","decorations":[{"line":"underline"}],"textStyles":[{"start":6,"end":8,"fontWeight":"bolder"}]""")))
        val cell = table.children!!.single().children!!.single()
        assertEquals("Total 42", cell._text)
        assertEquals(listOf(6 to 8), cell.textStyles!!.map { it.start to it.end })
        assertEquals(1, cell.decorations!!.size)
        assertEquals("de", cell.lang)
        assertNull(table.textStyles)
        assertNull(table.decorations)
    }

    @Test
    fun `an absolute row keeps its percentage, a relative one loses it`() {
        fun offsets(position: String): List<String> {
            val table = root(part("t", null, "table", """{"type":"Position","data":"RELATIVE"}"""),
                part("a", "t", "tr"), part("c", "a", "td", text = "x"),
                part("r", "t", "tr", """{"type":"Position","data":"$position"},{"type":"Top","data":50}"""), part("d", "r", "td", text = "y"))
            return TableContentsFixup.resolve(table).children!![1].properties.map { it.type }
        }
        assertEquals(listOf("Position", "Top"), offsets("ABSOLUTE"))
        assertEquals(listOf("Position"), offsets("RELATIVE"))
    }

    @Test
    fun `a rounded cell of a vertical table has the ground of its row, not its border`() {
        val ground = """{"type":"BackgroundColor","data":{"srgb":{"r":0.9,"g":0.9,"b":0.9},"original":"#eee"}}"""
        val table = root(part("t", null, "table", """{"type":"WritingMode","data":"VERTICAL_RL"}"""),
            part("r", "t", "tr", "$ground,$line"),
            part("a", "r", "td", """{"type":"BorderTopLeftRadius","data":{"px":4}}""", "x"))
        val grid = VerticalTableGrid.of(table, table.properties)!!
        val boxes = VerticalTableLayout.layers(grid.cells.single(), null, grid).boxes
        assertEquals(listOf(listOf("BackgroundColor")), boxes.map { b -> b.properties.map { it.type } })
    }

    @Test
    fun `the cost of a long table grows with its rows, not with their square`() {
        val parts = mutableListOf(part("t", null, "table", """{"type":"BorderCollapse","data":"COLLAPSE"}"""))
        val rows = 12000
        for (r in 0 until rows) {
            parts += part("r$r", "t", "tr")
            for (c in 0 until 3) parts += part("r${r}c$c", "r$r", "td", line, "x")
        }
        val table = root(*parts.toTypedArray())
        val start = System.nanoTime()
        val grid = TableSpanGrid.of(CollapsedBorderConflict.resolve(table))!!
        val n = grid.cells.size
        val drops = TableCellLayers.offsets(grid, List(n) { 10.0 + it % 3 }, List(rows) { 12.0 }, 0.0, 1.0)
        val ms = (System.nanoTime() - start) / 1_000_000
        // Centred by the half of what is missing to the highest of the row (its third cell).
        assertEquals(listOf(1.0, 0.5, 0.0), drops.take(3))
        // About 0.1 s; with every cell asking every row it was 9.7 s.
        assertTrue("$ms ms", ms < 5000)
    }
}
