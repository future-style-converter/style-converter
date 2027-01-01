package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.CollapsedBorderConflict.Edge
import com.styleconverter.runtime.table.CollapsedBorderConflict.winner
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L11 (U6) — pins for [TableSpanGrid] and [CollapsedBorderConflict]
 * on the wave57-open per-test IR of the three tables with spans (verbatim). The
 * expected numbers are read off Chrome's reference pictures. The Swift twin,
 * TableSpanGridTests, renders the same documents.
 */
class TableSpanGridTest {

    /** Decode + slot-compose exactly as the harness does; the first root. */
    private fun root(componentsJson: String): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).first()

    /** css-tables/border-conflict-resolution — one cell over four, four kinds of loser. */
    private val conflict = """
        {"id":"wpt__css-tables__border-conflict-resolution__1-136","name":"wpt__css-tables__border-conflict-resolution__1","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"meta":{"sourceTag":"table"}},
        {"id":"border-conflict-resolution__1__0-137","name":"border-conflict-resolution__1__0","properties":[],"slot":{"parent":"wpt__css-tables__border-conflict-resolution__1-136"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__0__0-138","name":"border-conflict-resolution__1__0__0","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__0-137"},"text":"hello","meta":{"sourceTag":"td","attrs":{"colspan":"4"}}},
        {"id":"border-conflict-resolution__1__1-139","name":"border-conflict-resolution__1__1","properties":[],"slot":{"parent":"wpt__css-tables__border-conflict-resolution__1-136"},"meta":{"sourceTag":"tr"}},
        {"id":"border-conflict-resolution__1__1__0-140","name":"border-conflict-resolution__1__1__0","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":9}},{"type":"BorderBottomStyle","data":"HIDDEN"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftWidth","data":{"px":9}},{"type":"BorderLeftStyle","data":"NONE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"one","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__1-141","name":"border-conflict-resolution__1__1__1","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"DASHED"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"two","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__2-142","name":"border-conflict-resolution__1__1__2","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"RIDGE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"RIDGE"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"three","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__3-143","name":"border-conflict-resolution__1__1__3","properties":[{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"DOTTED"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"four","meta":{"sourceTag":"td"}}
    """.trimIndent()

    /** css-tables/colspan-004 — the green cell spans the two middle columns. */
    private val colspan = """
        {"id":"wpt__css-tables__colspan-004__1-217","name":"wpt__css-tables__colspan-004__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"colspan-004__1__0-218","name":"colspan-004__1__0","properties":[{"type":"MarginLeft","data":{"px":-5}},{"type":"Width","data":{"type":"length","px":110}},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"slot":{"parent":"wpt__css-tables__colspan-004__1-217"},"meta":{"sourceTag":"table"}},
        {"id":"colspan-004__1__0__0-219","name":"colspan-004__1__0__0","properties":[],"slot":{"parent":"colspan-004__1__0-218"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"colspan-004__1__0__0__0-220","name":"colspan-004__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__0-219"},"meta":{"sourceTag":"td","role":"ws-after","attrs":{"colspan":"2"}}},
        {"id":"colspan-004__1__0__0__1-221","name":"colspan-004__1__0__0__1","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__0-219"},"meta":{"sourceTag":"td","attrs":{"colspan":"2"}}},
        {"id":"colspan-004__1__0__1-222","name":"colspan-004__1__0__1","properties":[],"slot":{"parent":"colspan-004__1__0-218"},"meta":{"sourceTag":"tr"}},
        {"id":"colspan-004__1__0__1__0-223","name":"colspan-004__1__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":5}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__1-222"},"meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"colspan-004__1__0__1__1-224","name":"colspan-004__1__0__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__1-222"},"meta":{"sourceTag":"td","role":"ws-after","attrs":{"colspan":"2"}}},
        {"id":"colspan-004__1__0__1__1__0-225","name":"colspan-004__1__0__1__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"colspan-004__1__0__1__1-224"}},
        {"id":"colspan-004__1__0__1__2-226","name":"colspan-004__1__0__1__2","properties":[{"type":"Width","data":{"type":"length","px":5}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__1-222"},"meta":{"sourceTag":"td"}}
    """.trimIndent()

    /** css-tables/border-collapse-rowspan-cell — a cell over two rows beside an empty one. */
    private val rowspan = """
        {"id":"wpt__css-tables__border-collapse-rowspan-cell__0-130","name":"wpt__css-tables__border-collapse-rowspan-cell__0","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},
        {"id":"border-collapse-rowspan-cell__0__0-131","name":"border-collapse-rowspan-cell__0__0","properties":[],"slot":{"parent":"wpt__css-tables__border-collapse-rowspan-cell__0-130"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"border-collapse-rowspan-cell__0__0__0-132","name":"border-collapse-rowspan-cell__0__0__0","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-collapse-rowspan-cell__0__0-131"},"text":"Needs border","meta":{"sourceTag":"td","attrs":{"rowspan":"2"}}},
        {"id":"border-collapse-rowspan-cell__0__1-133","name":"border-collapse-rowspan-cell__0__1","properties":[],"slot":{"parent":"wpt__css-tables__border-collapse-rowspan-cell__0-130"},"meta":{"sourceTag":"tr"}},
        {"id":"border-collapse-rowspan-cell__0__1__0-134","name":"border-collapse-rowspan-cell__0__1__0","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-collapse-rowspan-cell__0__1-133"},"meta":{"sourceTag":"td"}}
    """.trimIndent()

    /** "5 SOLID purple" for one side of one cell; "-" when nothing is drawn. */
    private fun side(c: IRComponent, side: String): String {
        fun v(part: String) = c.properties.lastOrNull { it.type == "Border$side$part" }?.data
        val px = ValueExtractors.extractDp(v("Width"))?.value?.toInt() ?: return "-"
        val colour = Regex("\"original\":\"(\\w+)\"").find(v("Color").toString())?.groupValues?.get(1)
        return "$px ${ValueExtractors.extractKeyword(v("Style"))} $colour"
    }

    private fun borders(c: IRComponent) = listOf("Top", "Right", "Bottom", "Left").map { side(c, it) }

    /** The natural sizes, per cell, that Chrome's picture shows for [table] (borders included). */
    private fun grid(table: IRComponent) = TableSpanGrid.of(table) ?: error("no grid")

    @Test
    fun `every grid line gets its one winner`() {
        val table = CollapsedBorderConflict.resolve(root(conflict))
        val (hello, one, two, three, four) = table.children!!.flatMap { it.children!! }
        // The purple box is whole: it beats the green table and the blue tops (cell over table, upper over lower).
        assertEquals(listOf("5 SOLID purple", "5 SOLID purple", "5 SOLID purple", "5 SOLID purple"), borders(hello))
        // `hidden` (9 px red) wins over the table's green: no line at all below "one".
        assertEquals(listOf("-", "5 SOLID blue", "-", "5 SOLID green"), borders(one))
        // `outset`, `inset`, `dotted` lose against the solid green; `ridge` red against solid blue.
        assertEquals(listOf("-", "5 SOLID blue", "5 SOLID green", "-"), borders(two))
        assertEquals(listOf("-", "5 SOLID blue", "5 SOLID green", "-"), borders(three))
        assertEquals(listOf("-", "5 SOLID green", "5 SOLID green", "-"), borders(four))
        // The table is a separated one now, without spacing and without a border.
        assertEquals(listOf("FontSize", "BorderSpacing"), table.properties.map { it.type })
        assertSame(table, CollapsedBorderConflict.resolve(table))
    }

    @Test
    fun `the span of four covers the four columns below it`() {
        val g = grid(CollapsedBorderConflict.resolve(root(conflict)))
        assertEquals(4, g.cols)
        // Chrome: "hello" 73 wide; interiors 59, 57, 81, 63 plus the borders each cell owns.
        val w = TableSpanGrid.columnWidths(g, listOf(83.0, 69.0, 62.0, 86.0, 68.0), 0.0)
        assertEquals(listOf(69.0, 62.0, 86.0, 68.0), w)
        assertEquals(285.0, TableSpanGrid.starts(w, 0.0).second, 0.0)
        // Rows: 5 + 42 + 5, and 42 + 5; "one" alone would be 42.
        val h = TableSpanGrid.rowHeights(g, listOf(52.0, 42.0, 47.0, 47.0, 47.0), 0.0)
        assertEquals(listOf(52.0, 47.0), h)
    }

    @Test
    fun `the green cell is 100 px wide and starts after the 5 px column`() {
        val table = root(colspan).children!!.single()
        // No collapsing borders: the conflict step leaves the table alone.
        assertSame(table, CollapsedBorderConflict.resolve(table))
        val g = grid(table)
        assertEquals(110.0, g.tableWidth!!, 0.0)
        // Natural widths: 100 (two columns), empty, 5, the green one (a child without a width), 5.
        val w = TableSpanGrid.columnWidths(g, listOf(100.0, 0.0, 5.0, 0.0, 5.0), 0.0)
        val x = TableSpanGrid.starts(w, 0.0).first
        assertEquals(5.0, x[1], 0.0)
        assertEquals(105.0, x[2] + w[2], 0.0)
        assertEquals(110.0, w.sum(), 0.0)
    }

    @Test
    fun `a row span takes both rows and leaves the second column to the empty cell`() {
        val table = CollapsedBorderConflict.resolve(root(rowspan))
        val g = grid(table)
        assertEquals(listOf(0 to 0, 1 to 1), g.cells.map { it.row to it.col })
        // One line of 1 px between the two: it belongs to the left cell. Nothing is above the empty cell.
        assertEquals(listOf("1 SOLID red", "1 SOLID red", "1 SOLID red", "1 SOLID red"), borders(g.cells[0].component))
        assertEquals(listOf("1 SOLID red", "1 SOLID red", "1 SOLID red", "-"), borders(g.cells[1].component))
        // Chrome's lines stand at 0, 107 and 110: 108 + 3 wide, 24 high.
        assertEquals(111.0, TableSpanGrid.starts(TableSpanGrid.columnWidths(g, listOf(108.0, 3.0), 0.0), 0.0).second, 0.0)
        assertEquals(listOf(0.0, 24.0), TableSpanGrid.rowHeights(g, listOf(24.0, 4.0), 0.0))
    }

    /**
     * CSS 2.1 §17.5.3: a cell over two rows only asks for what their own heights leave open. The first row has no cell that
     * says its height, so the row says it itself. Twin: testACellOverTwoRowsWithHeights.
     */
    @Test
    fun `a cell over two rows with heights`() {
        fun row(id: String, height: Int?, vararg cells: String) = """{"id":"$id","name":"$id","properties":[${height?.let { """{"type":"Height","data":{"type":"length","px":$it}}""" } ?: ""}],"slot":{"parent":"t"},"meta":{"sourceTag":"tr"}},""" + cells.joinToString(",")
        fun cell(id: String, row: String, span: Int = 1) = """{"id":"$id","name":"$id","properties":[],"slot":{"parent":"$row"},"meta":{"sourceTag":"td","attrs":{"rowspan":"$span"}}}"""
        val table = PageTableSizes.applied(root(listOf("""{"id":"t","name":"t","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}}""",
            row("r1", 60, cell("high", "r1", span = 2)), row("r2", 40, cell("c", "r2")), row("r3", null, cell("d", "r3"), cell("e", "r3"))).joinToString(",")))
        val g = grid(table)
        assertEquals(listOf(60.0, 40.0, 0.0), TableSpanGrid.floors(g))
        // Chrome 155 too. The cell of 100 has its room in them.
        assertEquals(listOf(60.0, 40.0, 20.0), TableSpanGrid.rowHeights(g, listOf(100.0, 40.0, 20.0, 20.0), 0.0))
        // A row without a cell has a height too, and the table keeps its columns.
        val empty = PageTableSizes.applied(root(listOf("""{"id":"t","name":"t","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}}""",
            row("r1", 60, cell("high", "r1", span = 2), cell("high2", "r1", span = 2)), row("r2", 40).removeSuffix(","), row("r3", null, cell("d", "r3"), cell("e", "r3"))).joinToString(",")))
        assertEquals(listOf(60.0, 40.0, 0.0), TableSpanGrid.floors(grid(empty)))
    }

    /** §17.6.2: the room is shared out between the columns, which end in the middle of their lines. Twin: CollapsedLineShare.swift. */
    @Test
    fun `the columns of a collapsed table end in the middle of its lines`() {
        fun side(s: String) = """{"type":"Border${s}Width","data":{"px":2}},{"type":"Border${s}Style","data":"SOLID"}"""
        fun cell(id: String) = """{"id":"$id","name":"$id","properties":[${listOf("Top", "Right", "Bottom", "Left").joinToString(",", transform = ::side)}],"slot":{"parent":"r"},"text":"x","meta":{"sourceTag":"td"}}"""
        val g = grid(CollapsedBorderConflict.resolve(root(listOf("""{"id":"t","name":"t","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}}""",
            """{"id":"r","name":"r","properties":[],"slot":{"parent":"t"},"meta":{"sourceTag":"tr"}}""", cell("a"), cell("b")).joinToString(","))))
        // The first track holds both its lines, the second one its last line only.
        assertEquals(listOf(2.0, 0.0), CollapsedLineShare.of(g))
        val lines = CollapsedLineShare.of(g)
        val wants = TableFittedColumns.columns(g, listOf(14.0, 12.0), listOf(14.0, 12.0), 0.0).mapIndexed { c, w -> CollapsedLineShare.less(w, lines[c]) }
        // Two equal columns of a table 390 wide: Chrome's line stands at 194.
        assertEquals(listOf(196.0, 194.0), TableFittedColumns.widths(wants, 388.0, 388.0).mapIndexed { c, w -> w + lines[c] })
        assertEquals("a table with spaces has no such lines", listOf(0.0, 0.0), CollapsedLineShare.of(g.copy(resolved = false)))
    }

    /** Wave 63: a sticky box goes as far as its row is high, so its cell must be as high as that. */
    @Test
    fun `a table with a sticky box in a cell is placed on tracks`() {
        fun table(position: String) = root(listOf("""{"id":"t","name":"t","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}}""",
            """{"id":"r","name":"r","properties":[],"slot":{"parent":"t"},"meta":{"sourceTag":"tr"}}""",
            """{"id":"c","name":"c","properties":[{"type":"Width","data":{"type":"length","px":120}}],"slot":{"parent":"r"},"meta":{"sourceTag":"td"}}""",
            """{"id":"h","name":"h","properties":[{"type":"Position","data":"$position"}],"slot":{"parent":"c"}}""").joinToString(","))
        assertNull(TableSpanGrid.of(table("RELATIVE")))
        assertEquals(1, TableSpanGrid.of(table("STICKY"))!!.cells.size)
    }

    @Test
    fun `the order of CSS 2_1 17_6_2_1`() {
        fun e(px: Double, style: String) = Edge(px, style, null)
        // Rule 1: hidden suppresses even a wider border. Rule 2: none loses to a thin one.
        assertEquals("HIDDEN", winner(e(1.0, "HIDDEN"), e(9.0, "SOLID"))!!.style)
        assertEquals("HIDDEN", winner(e(9.0, "SOLID"), e(0.0, "HIDDEN"))!!.style)
        assertEquals("INSET", winner(e(9.0, "NONE"), e(1.0, "INSET"))!!.style)
        assertNull(winner(e(9.0, "NONE"), null))
        // Rule 3: the wider one, whatever its style; then the style order, from either side.
        assertEquals("DOTTED", winner(e(2.0, "DOUBLE"), e(3.0, "DOTTED"))!!.style)
        val order = listOf("DOUBLE", "SOLID", "DASHED", "DOTTED", "RIDGE", "OUTSET", "GROOVE", "INSET")
        for ((strong, weak) in order.zipWithNext()) {
            assertEquals(strong, winner(e(3.0, strong), e(3.0, weak))!!.style)
            assertEquals(strong, winner(e(3.0, weak), e(3.0, strong))!!.style)
        }
        // Rule 4: a full tie goes to the first argument, the stronger origin.
        val first = Edge(3.0, "SOLID", root(conflict).properties.last().data)
        assertSame(first, winner(first, e(3.0, "SOLID")))
    }

    @Test
    fun `a table without a span or a text, or with a bordered row, keeps its path`() {
        // Wave 59 (L9): with its texts this table shares its columns (TableSharedColumns).
        val plain = root(conflict.replace("\"colspan\":\"4\"", "\"colspan\":\"1\"")
            .replace(Regex(",\"text\":\"[^\"]*\""), ""))
        assertNull(TableSpanGrid.of(plain))
        assertSame(plain, CollapsedBorderConflict.resolve(plain))
        val table = root(rowspan)
        val painted = table.copy(children = table.children!!.map {
            it.copy(properties = root(conflict).properties.takeLast(1)) })
        assertNull(TableSpanGrid.of(painted))
    }

    /** Compose cannot be composed on the JVM: pin the two call sites. */
    @Test
    fun `the renderer resolves the borders and uses the spanning layout`() {
        val src = generateSequence(File(".").absoluteFile) { it.parentFile }
            .map { File(it, "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt") }
            .first { it.isFile }.readText()
        assertTrue(src.contains("CollapsedBorderConflict.resolve("))
        assertTrue(src.contains("com.styleconverter.runtime.table.TableSpanGrid.of(component, LocalInheritedProperties.current) else null"))
        assertTrue(src.contains("com.styleconverter.runtime.table.TableSpanLayout.Content("))
    }
}
