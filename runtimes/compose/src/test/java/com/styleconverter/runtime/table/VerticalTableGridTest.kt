package com.styleconverter.runtime.table

// Wave 58 (L6) — wires: css-tables/collapsed-border-vertical-rtl-overflow (the
// inline-block with its table) and the first table of css-writing-modes/
// direction-upright-002. Numbers: Chrome's boxes. Swift twin:
// VerticalTableGridTests.swift, which draws them.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.text.VerticalFlowSides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalTableGridTest {

    private fun table(doc: String): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(doc)).single().children!!.first { it._tag == "table" }

    private fun List<com.styleconverter.runtime.core.ir.IRProperty>.px(type: String) =
        lastOrNull { it.type == type }?.data?.toString()

    @Test
    fun `a column is as long as its longest cell and shares its borders by half`() {
        val table = table(COLLAPSED)
        val grid = VerticalTableGrid.of(table, table.properties)!!
        assertEquals(VerticalFlowSides(blockStartRight = true, inlineStartBottom = true, rtl = true), grid.sides)
        assertEquals(2 to 2, grid.rows to grid.cols)
        val lines = VerticalTableLines.of(grid, table)
        // Chrome: half of the 2 px row outside on the right, half of the 40 px row on the left.
        assertEquals(listOf(1.0, 20.0, 20.0, 20.0),
            listOf(lines.blockStart, lines.blockEnd, lines.inlineStart, lines.inlineEnd))
        // The cells with 40 px of content and 5 px of padding: 71 px wide and 52
        // high in the thin row, 90 x 90 in the thick one. Both columns are 90.
        val cols = VerticalTableGrid.tracks(2, listOf(52.0, 52.0, 90.0, 90.0), grid.cells.map { it.col }, emptyList(),
            lines.inlineStart, 0.0, lines.inlineEnd)
        val rows = VerticalTableGrid.tracks(2, listOf(71.0, 71.0, 90.0, 90.0), grid.cells.map { it.row }, grid.rowMin,
            lines.blockStart, 0.0, lines.blockEnd)
        assertEquals(VerticalTableGrid.Tracks(listOf(20.0, 110.0), listOf(90.0, 90.0), 220.0), cols)
        assertEquals(VerticalTableGrid.Tracks(listOf(1.0, 72.0), listOf(71.0, 90.0), 182.0), rows)

        val segments = lines.segments(rows, cols)
        assertEquals(12, segments.size)                                         // 3 lines x 2 stretches, twice
        assertEquals(List(5) { 2.0 } + List(7) { 40.0 }, segments.map { it.edge.px })
        // The line between the rows is the thick row's (the wider wins): 52..92.
        assertTrue(segments.any { it.betweenRows && it.edge.px == 40.0 && it.blockFrom == 52.0 && it.blockTo == 92.0 })
        // The thin lines of the thin row stop at the thick one and reach over their own corner.
        val thin = segments.filter { !it.betweenRows && it.edge.px == 2.0 }
        assertEquals(listOf(19.0 to 21.0, 109.0 to 111.0, 199.0 to 201.0), thin.map { it.inlineFrom to it.inlineTo })
        assertTrue(thin.all { it.blockFrom == 0.0 && it.blockTo == 52.0 })
    }

    @Test
    fun `a cell keeps half of each of its lines free and paints none`() {
        val table = table(COLLAPSED)
        val grid = VerticalTableGrid.of(table, table.properties)!!
        val layers = VerticalTableLayout.layers(grid.cells.first(), VerticalTableLines.of(grid, table), grid)
        // The first cell of the thin row; the left line is shared with the thick row.
        assertEquals(listOf("1.0", "20.0", "1.0", "1.0"), listOf("Right", "Left", "Top", "Bottom").map {
            layers.content.properties.px("Border${it}Width")!!.filter { c -> c.isDigit() || c == '.' } })
        assertTrue(layers.boxes.all { b -> b.properties.none { it.type.startsWith("Border") } })
        // The table's box does not draw the border either; another table's list is not touched.
        assertTrue(VerticalTableFlow.paintedByTheBox(table, table.properties).none { it.type.startsWith("BorderTop") })
        val other = table(COLUMNS)
        assertSame(other.properties, VerticalTableFlow.paintedByTheBox(other, other.properties))
    }

    @Test
    fun `a column paints its background behind its cell`() {
        val table = table(COLUMNS)
        val upright = com.styleconverter.runtime.core.ir.IRProperty("WritingMode", kotlinx.serialization.json.JsonPrimitive("VERTICAL_RL"))
        val grid = VerticalTableGrid.of(table, table.properties + upright)!!
        // colgroup fuchsia: A; a plain col: B; col purple: C.
        assertEquals(listOf(1, 0, 1), grid.cells.map { it.behind.size })
        assertEquals(listOf("colgroup", "col"), grid.cells.flatMap { it.behind }.map { it._tag })
        // `<td>` stands in the middle of a wider row (HTML's own sheet).
        assertEquals(listOf(0.5, 0.5, 0.5), grid.cells.map { it.align })
        assertNull(VerticalTableGrid.of(table, table.properties))               // horizontal
        val spanning = table.copy(children = table.children!!.map { row ->
            row.copy(children = row.children?.map { it.copy(attrs = com.styleconverter.runtime.core.ir.IRAttrs(colspan = "2")) }) })
        assertNull(VerticalTableGrid.of(spanning, table.properties + upright))
    }

    private companion object {
        const val COLLAPSED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"Display","data":"INLINE_BLOCK"}]},{"id":"n1","name":"n1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Direction","data":"RTL"},{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"WillChange","data":[{"type":"property-name","name":"transform"}]}],"slot":{"parent":"n0"},"meta":{"sourceTag":"table"}},{"id":"n2","name":"n2","properties":[],"slot":{"parent":"n1"},"meta":{"sourceTag":"tr","role":"ws-after"}},{"id":"n3","name":"n3","properties":[{"type":"Width","data":{"type":"length","px":40}},{"type":"Height","data":{"type":"length","px":40}},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":5}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":5}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"n2"},"meta":{"sourceTag":"td"}},{"id":"n4","name":"n4","properties":[{"type":"Width","data":{"type":"length","px":40}},{"type":"Height","data":{"type":"length","px":40}},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":5}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":5}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"n2"},"meta":{"sourceTag":"td"}},{"id":"n5","name":"n5","properties":[],"slot":{"parent":"n1"},"meta":{"sourceTag":"tr"}},{"id":"n6","name":"n6","properties":[{"type":"Width","data":{"type":"length","px":40}},{"type":"Height","data":{"type":"length","px":40}},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":5}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":5}},{"type":"BorderTopWidth","data":{"px":40}},{"type":"BorderRightWidth","data":{"px":40}},{"type":"BorderBottomWidth","data":{"px":40}},{"type":"BorderLeftWidth","data":{"px":40}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}],"slot":{"parent":"n5"},"meta":{"sourceTag":"td"}},{"id":"n7","name":"n7","properties":[{"type":"Width","data":{"type":"length","px":40}},{"type":"Height","data":{"type":"length","px":40}},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":5}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":5}},{"type":"BorderTopWidth","data":{"px":40}},{"type":"BorderRightWidth","data":{"px":40}},{"type":"BorderBottomWidth","data":{"px":40}},{"type":"BorderLeftWidth","data":{"px":40}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}],"slot":{"parent":"n5"},"meta":{"sourceTag":"td"}}]}"""
        const val COLUMNS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"BorderInlineStartColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBlockStartColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"BorderInlineEndColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"BorderBlockEndColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"UPRIGHT"},{"type":"Direction","data":"RTL"}],"meta":{"role":"ws-after"}},{"id":"n1","name":"n1","properties":[],"slot":{"parent":"n0"},"meta":{"sourceTag":"table","role":"ws-after"}},{"id":"n2","name":"n2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1},"original":"fuchsia"}}],"slot":{"parent":"n1"},"meta":{"sourceTag":"colgroup","role":"ws-after"}},{"id":"n3","name":"n3","properties":[],"slot":{"parent":"n1"},"meta":{"sourceTag":"colgroup","role":"ws-after"}},{"id":"n4","name":"n4","properties":[],"slot":{"parent":"n3"},"meta":{"sourceTag":"col"}},{"id":"n5","name":"n5","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}}],"slot":{"parent":"n3"},"meta":{"sourceTag":"col"}},{"id":"n6","name":"n6","properties":[],"slot":{"parent":"n1"},"meta":{"sourceTag":"tr"}},{"id":"n7","name":"n7","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"n6"},"text":"A","meta":{"sourceTag":"td"}},{"id":"n8","name":"n8","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"n6"},"text":"B","meta":{"sourceTag":"td"}},{"id":"n9","name":"n9","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"n6"},"text":"C","meta":{"sourceTag":"td"}}]}"""
    }
}
