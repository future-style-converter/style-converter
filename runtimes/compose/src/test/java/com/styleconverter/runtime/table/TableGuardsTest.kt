package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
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
        fun fitted(natural: List<Double>, least: List<Double>, available: Double, spacing: Double) = shared(grid, natural, least, available - 3 * spacing, spacing)
        assertEquals(listOf(40.0, 160.0), fitted(wide, listOf(40.0, 60.0), 200.0, 0.0))
        assertEquals(listOf(40.0, 60.0), fitted(wide, listOf(40.0, 60.0), 50.0, 0.0))    // it overflows
        assertEquals(wide, fitted(wide, listOf(40.0, 60.0), 340.0, 0.0))                 // it fits
        assertEquals(listOf(40.0, 145.0), fitted(wide, listOf(40.0, 60.0), 200.0, 5.0))  // three spacings
        assertEquals(listOf(56.14, 301.86), fitted(listOf(98.0, 600.0), listOf(16.0, 16.0), 358.0, 0.0))   // both give way by one share (wave 59)
    }

    /** What TableSpanLayout does with the measured widths, to 1/100 px. */
    private fun shared(grid: TableSpanGrid.Grid, natural: List<Double>, least: List<Double>, room: Double, spacing: Double = 0.0) =
        TableFittedColumns.widths(TableFittedColumns.columns(grid, natural, least, spacing), room, null).map { Math.round(it * 100) / 100.0 }

    /** The columns of a one-row ruled table: [natural] one-line widths in a room of [room]; the intrinsic query says 16. */
    private fun columns(table: IRComponent, natural: List<Double>, room: Double, inherited: List<IRProperty> = emptyList()): List<Double> {
        val grid = TableSpanGrid.of(CollapsedBorderConflict.resolve(table), inherited)!!
        val least = grid.cells.mapIndexed { i, cell -> TableLeastWidths.of(grid, cell, natural[i], 16.0) }
        return shared(grid, natural, least, room)
    }

    private fun space(value: String) = """{"type":"WhiteSpace","data":"$value"}"""

    /** One row of plain texts; [table] and [cell] are declarations of the table and of its last cell. */
    private fun texts(vararg text: String, table: String = "", cell: String = ""): IRComponent {
        fun more(p: String) = if (p.isEmpty()) "" else ",$p"
        val parts = text.mapIndexed { i, s -> part("c$i", "r", "td", line + if (i == text.lastIndex) more(cell) else "", s) }
        return root(part("t", null, "table", """{"type":"BorderCollapse","data":"COLLAPSE"}""" + more(table)), part("r", "t", "tr"), *parts.toTypedArray())
    }

    @Test
    fun `text that cannot wrap keeps its column wide`() {
        // An address and a sentence: the address stays whole, the sentence takes what is left.
        assertEquals(listOf(190.0, 170.0), columns(texts("ada@example.org", "A sentence with many words in it"), listOf(190.0, 600.0), 360.0))
        assertEquals(listOf(200.0, 80.0, 80.0), columns(texts("ada@example.org", "ab cd ef gh ij kl", "ab cd ef gh ij kl"), listOf(200.0, 300.0, 300.0), 360.0))
        // No room left: a sentence is no narrower than its longest word ("sentence", 8 of its 20 characters).
        assertEquals(listOf(350.0, 80.0), columns(texts("ada@example.org", "A sentence of words."), listOf(350.0, 200.0), 360.0))
        // `nowrap` on the cell, on the table or above it; the nearest one decides.
        val both = listOf(300.0, 300.0)
        val two = arrayOf("Two words", "Two words")
        assertEquals(listOf(180.0, 180.0), columns(texts(*two), both, 360.0))
        assertEquals(both, columns(texts(*two, table = space("NOWRAP")), both, 360.0))
        assertEquals(both, columns(texts(*two), both, 360.0, listOf(IRProperty("WhiteSpace", JsonPrimitive("NOWRAP")))))
        assertEquals(300.0, columns(texts(*two, cell = space("NOWRAP")), both, 360.0).last(), 0.0)
        assertEquals(both, columns(texts(*two, table = space("NOWRAP"), cell = space("PRE")), both, 360.0))
        // "words" is 5 of 9 characters.
        assertEquals(166.67, columns(texts(*two, table = space("NOWRAP"), cell = space("NORMAL")), both, 360.0).last(), 0.001)
    }

    @Test
    fun `an address over two columns gets its width from them`() {
        val table = root(part("t", null, "table", """{"type":"BorderCollapse","data":"COLLAPSE"}"""), part("r", "t", "tr"),
            part("a", "r", "td", line, "averyveryverylongaddress@example.org", """"attrs":{"colspan":2}"""), part("b", "r", "td", line, "one two three four"),
            part("q", "t", "tr"), part("c", "q", "td", line, "one two three four"), part("d", "q", "td", line, "x"), part("e", "q", "td", line, "one two three four"))
        // The address needs 300, the sentence beside it "three", 5/18 of 500: together 439.
        val out = columns(table, listOf(300.0, 500.0, 280.0, 10.0, 500.0), 440.0)
        assertTrue("$out", out[0] + out[1] >= 299.98 && out[2] >= 138.88 && out.sum() <= 440.02)
    }

    @Test
    fun `a number with fixed spaces or hyphens is one piece`() {
        for (number in listOf("12\u202F345\u202F€", "12\u2007345\u00A0€", "555-123-4567", "2026-12-26"))
            assertEquals(number, listOf(80.0, 100.0), columns(texts(number, "a b c d e f g h i j"), listOf(80.0, 100.0), 90.0).let { listOf(it[0], 100.0) })
        // A word with a hyphen still breaks: "well-" is 5 of 10.
        assertEquals(50.0, columns(texts("well-known", "address@example.org"), listOf(100.0, 90.0), 100.0)[0], 0.0)
    }

    @Test
    fun `one short word in a cell does not keep its long text on one line`() {
        val table = part("t", null, "table", """{"type":"BorderCollapse","data":"COLLAPSE"}""")
        // <td><h3>Title</h3><p>A long …</p></td>
        val blocks = root(table, part("r", "t", "tr"), part("c", "r", "td", line), part("h", "c", "h3", text = "Title"),
            part("p", "c", "p", text = "A long text that wraps on a phone"), part("d", "r", "td", line, "Two words"))
        assertEquals(listOf(297.13, 62.87), columns(blocks, listOf(700.0, 90.0), 360.0))
        // <td><a>View the report</a> <a>Edit</a></td>, and a row of one-word links.
        for ((links, wide) in listOf(listOf("View the report", "Edit") to 303.14, listOf("Open", "Edit", "Copy", "Move") to 300.44)) {
            val parts = links.mapIndexed { i, s -> part("a$i", "c", "a", text = s) }
            val row = root(table, part("r", "t", "tr"), part("c", "r", "td", line), *parts.toTypedArray(), part("d", "r", "td", line, "Two words"))
            assertEquals(wide, columns(row, listOf(700.0, 90.0), 360.0)[0], 0.001)
        }
    }

    private fun looseBlock(child: String) = root(
        part("t", null, null, """{"type":"Display","data":"TABLE"}"""),
        part("r", "t", null, """{"type":"Display","data":"TABLE_ROW"}"""), part("d", "r", null), child)

    @Test
    fun `an image or a control in a loose block is content`() {
        val width = """{"type":"Width","data":{"type":"length","px":50}}"""
        for (tag in listOf("img", "input", "button", "progress")) {
            val cell = TableContentsFixup.resolve(looseBlock(part("x", "d", tag, width))).children!![0].children!![0]
            // Wave 60: a field or a button with a width of its own is a box in the native frame (NativeFrame).
            assertEquals(if (tag == "input" || tag == "button") "div" else tag, cell.children!![0].children!![0]._tag)
        }
        val inline = looseBlock(part("x", "d", null, """{"type":"Display","data":"INLINE_BLOCK"}"""))
        assertEquals("d", TableContentsFixup.resolve(inline).children!![0].children!![0].children!![0].id)
        // A block with nothing in it is still one margin.
        val empty = TableContentsFixup.resolve(looseBlock(part("x", "d", null, width))).children!![0].children!![0]
        assertEquals("r#margin", empty.children!!.single().id)
    }

    @Test
    fun `the bold words go with the text of a table`() {
        val table = TableContentsFixup.resolve(root(part("t", null, null, """{"type":"Display","data":"TABLE"},{"type":"TextDecorationLine","data":["UNDERLINE"]}""", "Total 42",
            """"lang":"de","decorations":[{"line":"underline"}],"textStyles":[{"start":6,"end":8,"fontWeight":"bolder"}]""")))
        val cell = table.children!!.single().children!!.single()
        assertEquals("Total 42", cell._text)
        assertEquals(listOf(6 to 8), cell.textStyles!!.map { it.start to it.end })
        assertEquals(1, cell.decorations!!.size)
        assertEquals("de", cell.lang)
        assertNull(table.textStyles)
        assertNull(table.decorations)
        // One line, not the wire's and the table's.
        assertEquals(listOf(0, 1), listOf(table, cell).map { c -> c.properties.count { it.type == "TextDecorationLine" } })
    }

    @Test
    fun `an absolute row keeps its percentage, a relative one loses it`() {
        fun offsets(position: String): List<String> {
            val table = root(part("t", null, "table", """{"type":"Position","data":"RELATIVE"}"""),
                part("a", "t", "tr"), part("c", "a", "td", text = "x"),
                part("r", "t", "tr", """{"type":"Position","data":"$position"},{"type":"Top","data":50}"""), part("d", "r", "td", text = "y"))
            // Its `display` is `block` then (TablePartLimits).
            return TableContentsFixup.resolve(table).children!![1].properties.map { it.type } - "Display"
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
