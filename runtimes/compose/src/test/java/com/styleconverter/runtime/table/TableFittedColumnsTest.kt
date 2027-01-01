package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.table.TableFittedColumns.Want
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 59 (lane L9) — an ordinary table of texts, in the converter's shape: the numbers are those Chrome uses.
 * Swift twin: TableFittedColumnsTests.
 */
class TableFittedColumnsTest {

    private val name = Want(least = 58.0, line = 58.0)
    private val sentence = Want(least = 62.0, line = 560.0)

    private fun widths(columns: List<Want>, room: Double, width: Double? = null) =
        TableFittedColumns.widths(columns, room, width).map { Math.round(it * 100) / 100.0 }

    @Test
    fun `a long text takes what the others leave`() {
        assertEquals(listOf(58.0, 300.0), widths(listOf(name, sentence), 358.0))
        assertEquals("it fits", listOf(58.0, 560.0), widths(listOf(name, sentence), 700.0))
        assertEquals("no narrower than the longest words", listOf(58.0, 62.0), widths(listOf(name, sentence), 80.0))
    }

    @Test
    fun `a wide table gives its room by content`() {
        val two = listOf(Want(20.0, 100.0), Want(20.0, 50.0))
        assertEquals(listOf(200.0, 100.0), widths(two, 358.0, 300.0))
        assertEquals("a declared column stays", listOf(100.0, 200.0), widths(listOf(two[0].copy(fixed = true), two[1]), 358.0, 300.0))
        assertEquals("30 % of the table", listOf(90.0, 210.0), widths(listOf(two[0].copy(percent = 30.0), two[1]), 358.0, 300.0))
    }

    /** `<tr><td>One<td>Two words<td>Three little words</tr><tr><td colspan=3>a long sentence</tr>` on a page of 340 px. */
    @Test
    fun `a cell over all columns widens them by their content`() {
        fun cell(row: Int, col: Int, span: Int = 1) = TableSpanGrid.Cell(IRComponent(id = "$row$col", name = "c"), row, col, 1, span, false)
        val grid = TableSpanGrid.Grid(listOf(cell(0, 0), cell(0, 1), cell(0, 2), cell(1, 0, 3)), 2, 3, null)
        val columns = TableFittedColumns.columns(grid, listOf(40.0, 80.0, 130.0, 1000.0), listOf(40.0, 50.0, 50.0, 70.0), 0.0)
        assertEquals(listOf(160.0, 320.0, 520.0), columns.map { it.line })
        assertEquals(listOf(40.0, 50.0, 50.0), columns.map { it.least })
        // No column falls below its own text, as the third did with equal shares.
        val used = widths(columns, 340.0)
        assertTrue("$used", used.zip(listOf(40.0, 80.0, 130.0)).all { (px, line) -> px >= line })
        // The one-line widths of a table that fits go by the same shares.
        assertEquals(listOf(160.0, 320.0, 520.0), TableSpanGrid.columnWidths(grid, listOf(40.0, 80.0, 130.0, 1000.0), 0.0))
        // A long word in it: the least widths grow toward the lines, each by its difference.
        val word = TableFittedColumns.columns(grid, listOf(40.0, 110.0, 170.0, 240.0), listOf(40.0, 50.0, 50.0, 240.0), 0.0)
        assertEquals(listOf(40L, 83L, 117L), word.map { Math.round(it.least) })
    }

    private fun part(id: String, parent: String?, tag: String, properties: String = "", text: String? = null) =
        """{"id":"$id","name":"$id","properties":[$properties],"meta":{"sourceTag":"$tag"}""" +
            (parent?.let { ""","slot":{"parent":"$it"}""" } ?: "") + (text?.let { ""","text":"$it"""" } ?: "") + "}"

    private val line = listOf("Top", "Right", "Bottom", "Left").joinToString(",") {
        """{"type":"Border${it}Width","data":{"px":1}},{"type":"Border${it}Style","data":"SOLID"}""" }

    /** `table{border-collapse:collapse} td,th{border:1px solid}`, two rows of a name and a value. */
    private fun ruled(collapse: String, cell: String = line, text: Boolean = true): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[${listOf(
            part("t", null, "table", """{"type":"BorderCollapse","data":"$collapse"}"""),
            part("r", "t", "tr"), part("a", "r", "th", cell, "Name".takeIf { text }), part("b", "r", "td", cell, "The quick brown fox".takeIf { text }),
            part("q", "t", "tr"), part("c", "q", "th", cell, "Size".takeIf { text }), part("d", "q", "td", cell, "12 cm".takeIf { text }),
        ).joinToString(",")}]}""")).first()

    @Test
    fun `a table of texts shares its columns, with equal borders and without`() {
        for (collapse in listOf("COLLAPSE", "SEPARATE")) {
            val grid = TableSpanGrid.of(CollapsedBorderConflict.resolve(ruled(collapse)))
            assertEquals(collapse, listOf(2, 2), grid?.let { listOf(it.rows, it.cols) })
        }
        // One line between two cells, not two: the left one owns it.
        val resolved = CollapsedBorderConflict.resolve(ruled("COLLAPSE"))
        assertTrue(CollapsedBorderConflict.isResolved(resolved))
    }

    @Test
    fun `a table whose cells say their size keeps its path`() {
        val sized = """$line,{"type":"Width","data":{"type":"length","px":50}}"""
        assertNull(TableSpanGrid.of(CollapsedBorderConflict.resolve(ruled("COLLAPSE", sized))))
        assertNull(TableSpanGrid.of(CollapsedBorderConflict.resolve(ruled("SEPARATE", text = false))))
        // Its cells need a row's height, which the tracks do not hand down.
        assertNull(TableSpanGrid.of(CollapsedBorderConflict.resolve(ruled("SEPARATE", """{"type":"Height","data":{"type":"percentage","value":50}}"""))))
    }

    /** css-contain/contain-content-004: FixedTableTracks shares its width and its height, 100 px each. */
    @Test
    fun `a fixed layout keeps its path`() {
        val table = SlotComposer.compose(IRDocumentDecoder.decode(CONTENT_004)).single()
        assertNull(TableSpanGrid.of(table))
        // The fixed layout alone too. Wave 61: a height in px alone goes on the tracks, as on the iPhone (TableOwnLimits.rows).
        fun without(vararg types: String) = table.copy(properties = table.properties.filterNot { it.type in types })
        assertNull(TableSpanGrid.of(without("Height")))
        assertEquals(true, TableSpanGrid.of(without("TableLayout"))?.limits?.height)
        assertEquals(2, TableSpanGrid.of(without("Height", "TableLayout"))?.cols)
    }

    /** `<th>` is centred by the browser. No scored page has such a cell without a width of its own. */
    @Test
    fun `the text of a cell gets the width of its column`() {
        val th = SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[${part("h", null, "th", """{"type":"TextAlign","data":"CENTER"}""", "#")}]}""")).single()
        assertTrue(ComponentRenderer.placeholderFillsParentWidth(TableCellContent.contentLayer(th).properties))
        // A declared size stays (the width added is a border box), and a box without its own text needs none.
        val sized = th.copy(properties = listOf(IRProperty("Width", Json.parseToJsonElement("""{"type":"length","px":50}"""))))
        assertEquals(sized.properties, TableCellContent.contentLayer(sized).properties)
        // Wave 60: a height is a least height of the row (CSS 2.1 §17.5.3), the content gives it away.
        val high = th.copy(properties = listOf(IRProperty("Height", Json.parseToJsonElement("""{"type":"length","px":50}"""))))
        assertEquals(50.0, TableSpanGrid.leastHeight(high)!!, 0.0)
        assertTrue(TableCellContent.contentLayer(high).properties.none { it.type == "Height" })
        assertEquals(th.properties, TableCellContent.contentLayer(th.copy(_text = null)).properties)
    }

    private companion object {
        const val CONTENT_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-content-004__1-049","name":"wpt__css-contain__contain-content-004__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderSpacing","data":{"type":"single","px":2}},{"type":"Height","data":{"type":"length","px":206}},{"type":"TableLayout","data":"FIXED"},{"type":"Width","data":{"type":"length","px":206}}],"meta":{"sourceTag":"table"}},{"id":"contain-content-004__1__0-050","name":"contain-content-004__1__0","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__0__0-051","name":"contain-content-004__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":" ","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__0__1-052","name":"contain-content-004__1__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":" ","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1-053","name":"contain-content-004__1__1","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__1__0-054","name":"contain-content-004__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1-053"},"text":" ","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1-055","name":"contain-content-004__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Contain","data":["CONTENT"]}],"slot":{"parent":"contain-content-004__1__1-053"},"meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1__0-056","name":"contain-content-004__1__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"FontFamily","data":["monospace"]},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"FAIL","meta":{"sourceTag":"span"}},{"id":"contain-content-004__1__1__1__1-057","name":"contain-content-004__1__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontFamily","data":["monospace"]},{"type":"Left","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"PASS"}]}"""
    }
}
