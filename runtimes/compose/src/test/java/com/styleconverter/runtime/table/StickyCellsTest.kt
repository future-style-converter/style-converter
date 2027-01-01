package com.styleconverter.runtime.table

import androidx.compose.ui.geometry.Rect
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.layout.position.PagePlacement
import com.styleconverter.runtime.layout.position.StickyLimit
import com.styleconverter.runtime.layout.position.StickyPlan
import com.styleconverter.runtime.layout.position.StickyTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 63: a table with sticky parts: which layers move and in which order it is painted, where they stop (Chrome 155),
 * and that the collapsed lines stay whole. A table of two columns and rows of 100 x 40 px.
 */
class StickyCellsTest {

    private fun word(type: String, value: String) = """{"type":"$type","data":"$value"}"""
    private fun px(type: String, n: Int) = """{"type":"$type","data":{"px":$n}}"""
    private val sticky = word("Position", "STICKY") + "," + px("Top", 0)
    private val colour = """{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}"""
    private fun z(n: Int) = """{"type":"ZIndex","data":{"value":$n}}"""

    private fun box(id: String, tag: String, parent: String?, vararg p: String) = """{"id":"$id","name":"$id","meta":{"sourceTag":"$tag"},"properties":[${p.joinToString()}]""" +
        (if (tag == "td") ""","text":"$id"""" else "") + (parent?.let { ""","slot":{"parent":"$it"}""" } ?: "") + "}"

    /** Rows h, r, s of two cells: ha hb, ra rb, sa sb. [say]: what a box says more. */
    private fun rows(vararg say: Pair<String, String>, table: String = "", group: Boolean = false): List<IRComponent> {
        val more = say.toMap()
        val parts = listOf(box("t", "table", null, *listOf(table).filter { it.isNotEmpty() }.toTypedArray())) +
            (if (group) listOf(box("g", "thead", "t", *listOfNotNull(more["g"]).toTypedArray()), box("b", "tbody", "t")) else emptyList()) +
            listOf("h", "r", "s").flatMap { r ->
                listOf(box(r, "tr", if (!group) "t" else if (r == "s") "b" else "g", *listOfNotNull(more[r]).toTypedArray())) +
                    listOf("a", "b").map { c -> box(r + c, "td", r, *listOfNotNull(more["*"], more[r + c]).toTypedArray()) } }
        return SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${parts.joinToString()}]}"""))
    }

    private fun plan(roots: List<IRComponent>) = StickyPlan.of(roots, PagePlacement.rewrite(roots), LengthShare.Page(360f, 600f), scrolls = true)

    private class Drawn(val cells: StickyCells?, private val grid: TableSpanGrid.Grid) {
        fun order() = cells!!.layers.map { it.part.name.lowercase() + " " + grid.cells[it.cell].component.id }
        fun at(id: String) = grid.cells.indexOfFirst { it.component.id == id }
        fun movers(layer: String) = cells!![order().indexOf(layer)].movers.map { it.id }
    }
    private fun drawn(roots: List<IRComponent>): Drawn {
        val table = CollapsedBorderConflict.resolve(TableContentsFixup.resolve(PagePlacement.rewrite(roots).single()))
        val grid = TableSpanGrid.of(table)!!
        return Drawn(StickyCells.of(grid, plan(roots)!!, fromRight = false), grid)
    }
    private val tracks = { rows: IntRange, cols: IntRange -> Rect(cols.first * 100f, rows.first * 40f, (cols.last + 1) * 100f, (rows.last + 1) * 40f) }

    @Test
    fun `sticky cells are painted after all plain ones, one cell after the other`() {
        val order = drawn(rows("ha" to sticky, "hb" to sticky)).order()
        assertEquals(listOf("box ha", "content ha", "box hb", "content hb"), order.takeLast(4))
        assertEquals("content sb", order[order.size - 5])
    }

    @Test
    fun `by level, a positioned plain cell as well`() {
        val order = drawn(rows("ha" to "$sticky,${z(2)}", "hb" to sticky, "ra" to word("Position", "RELATIVE"))).order()
        assertEquals(listOf("box hb", "content hb", "box ra", "content ra", "box ha", "content ha"), order.takeLast(6))
    }

    @Test
    fun `a colour of the row goes with a sticky row and stays when only the cell sticks`() {
        val row = drawn(rows("h" to "$sticky,$colour"))
        assertEquals(listOf("h"), row.movers("box ha")); assertEquals(false, row.cells!!.hasGround(row.at("ha")))
        val cell = drawn(rows("h" to colour, "ha" to sticky))
        assertEquals(emptyList<String>(), cell.movers("ground ha")); assertEquals(listOf("ha"), cell.movers("content ha"))
        val beside = drawn(rows("ha" to sticky, "r" to colour, "ra" to word("Position", "RELATIVE")))
        assertEquals("Chrome: only the text of the relative cell crosses the header", true,
            beside.order().indexOf("ground ra") in 0 until beside.order().indexOf("box ha") && beside.order().indexOf("box ha") < beside.order().indexOf("box ra"))
    }

    @Test
    fun `all cells of a group ask for the one box of the group`() {
        val group = drawn(rows("g" to sticky, group = true))
        val head = group.cells!![group.order().indexOf("box rb")].movers.single()
        assertEquals("g", head.id)
        for (id in listOf("ha", "hb", "ra", "rb")) assertEquals(Rect(0f, 0f, 200f, 80f), group.cells.boxOf(head, group.at(id), 1f, tracks))
        assertEquals(StickyLimit.Table("t"), head.limit)
    }

    private val away = word("Position", "ABSOLUTE")
    private fun kid(id: String, parent: String, vararg p: String) = box(id, "div", parent, *p)

    /** What is done to a cell is done to its ground as well, and an absolute box counts from its edges (css-position-3 §2.1). */
    @Test
    fun `a cell with an effect, an offset or an absolute box is one layer`() {
        val order = drawn(rows("ha" to sticky, "ra" to word("Position", "RELATIVE") + "," + px("Left", -30), "rb" to """{"type":"Opacity","data":0.5}""",
            "sa" to word("Position", "RELATIVE"), "sb" to word("Position", "RELATIVE") + "," + word("OutlineStyle", "SOLID"))).order()
        assertEquals(listOf("box ha", "content ha", "whole ra", "whole rb", "box sa", "content sa", "whole sb"), order.takeLast(7))
        fun cell(more: String, inside: String) = SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[${box("c", "th", null, more)},${kid("k", "c")},${kid("l", "k", inside)}]}""")).single()
        assertEquals(listOf(true, false), listOf(away, word("Position", "RELATIVE")).map { CellAsOneBox.isOne(cell(sticky, it)) })
        assertEquals("it does not count from a plain cell", false, CellAsOneBox.isOne(cell(colour, away)))
    }

    @Test
    fun `that layer has its ground and its lines, but not those of a collapsed table`() {
        val cell = rows("ha" to "$line,$colour").single().children!![0].children!![0]
        fun ink(resolved: Boolean) = CellAsOneBox.of(cell, resolved).properties.let { p -> p.any { it.type == "BackgroundColor" } to
            p.filter { it.type == "BorderTopColor" || it.type == "BackgroundClip" }.map { it.type } }
        assertEquals(true to emptyList<String>(), ink(resolved = false))
        assertEquals(true to listOf("BorderTopColor", "BackgroundClip"), ink(resolved = true))
        assertEquals(listOf(true, false), CellAsOneBox.of(cell, false).let { listOf(it, CellAsOneBox.unmarked(it)) }.map(CellAsOneBox::isMarked))
    }

    /** `background: none` is on the wire as an image; the table fell back to rows of which only the first cell was drawn. */
    @Test
    fun `a cell without a background image is a plain cell`() {
        fun image(name: String) = """{"type":"BackgroundImage","data":["$name"]}"""
        assertEquals(6, drawn(rows("ha" to sticky, "ra" to image("none"), "s" to image("none"))).order().count { it.startsWith("content") })
        assertNull(TableSpanGrid.of(PagePlacement.rewrite(rows("ha" to sticky, "ra" to """{"type":"BackgroundImage","data":[{"url":"a.png"}]}""")).single()))
    }

    private val line = listOf("Top", "Right", "Bottom", "Left").joinToString { px("Border${it}Width", 4) + "," + word("Border${it}Style", "SOLID") }

    /** Chrome: the box begins and ends in the middle of the lines, and its colour does not cover its half of them. */
    @Test
    fun `collapsed lines stay in the table, whole`() {
        val all = drawn(rows("*" to line, "hb" to sticky, table = word("BorderCollapse", "COLLAPSE")))
        val i = all.at("hb")
        assertEquals("the lines are under the header", true, all.order().indexOfLast { it.startsWith("lines") } < all.order().indexOf("box hb"))
        assertEquals(Rect(98f, 2f, 198f, 38f), all.cells!!.boxOf(i, 1f, tracks))
        assertEquals(Rect(100f, 4f, 196f, 36f), all.cells.colourOf(i, 1f, tracks))
        assertEquals("two px to one css px", Rect(100f, 8f, 192f, 32f), all.cells.colourOf(i, 2f, tracks))
    }

    /** CSS 2.1 §17.6.2: the outer lines of all rows have one middle. Chrome: lines of 4 and 12 px, the head begins 4 px further in. */
    @Test
    fun `a thicker outer line in some rows`() {
        val thick = "$line,${px("BorderLeftWidth", 12)}"
        val all = drawn(rows("ha" to "$sticky,$line", "hb" to line, "ra" to thick, "rb" to line, "sa" to thick, "sb" to line, table = word("BorderCollapse", "COLLAPSE")))
        val (head, plain) = all.at("ha") to all.at("ra")
        assertEquals(listOf(4f, 0f), listOf(head, plain).map { all.cells!!.cellOf(it, 1f, tracks).left })
        assertEquals("the border box begins in the middle for both", listOf(6f, 6f), listOf(head, plain).map { all.cells!!.boxOf(it, 1f, tracks).left })
        assertEquals(Rect(8f, 4f, 96f, 36f), all.cells!!.colourOf(head, 1f, tracks))
    }

    @Test
    fun `it stops at the grid inside border and padding, collapsed at the middle of the outer line`() {
        val caption = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${box("cap", "caption", null)}]}""")).single()
        val table = rows("ha" to sticky, table = "$line,${px("PaddingBottom", 10)}").single()
        assertEquals("the box asked is the grid's content box already", StickyTable.Edges(), plan(listOf(table))!!.tables.getValue("t").edges)
        val inset = plan(listOf(table.copy(children = listOf(caption) + table.children.orEmpty())))!!.tables.getValue("t").edges
        assertEquals(listOf(4.0, 14.0), listOf(inset.top, inset.bottom))
        val half = plan(rows("*" to line, "ha" to sticky, table = word("BorderCollapse", "COLLAPSE")))!!.tables.getValue("t").edges
        assertEquals(StickyTable.Edges(2.0, 2.0, 2.0, 2.0), half)
    }

    @Test
    fun `a table without a sticky part is painted as before`() {
        val roots = rows() + SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${box("bar", "div", null, sticky)}]}"""))
        val table = PagePlacement.rewrite(roots).first { it.id == "t" }
        assertNull(StickyCells.of(TableSpanGrid.of(table)!!, plan(roots)!!, fromRight = false))
    }
}
