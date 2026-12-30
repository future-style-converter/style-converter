package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 61 — the sizes of a table count for its columns and rows. Twin: TableFittedColumnsTests.swift. */
class TableOwnLimitsTest {

    private fun px(type: String, px: Double) = IRProperty(type, buildJsonObject { put("type", "length"); put("px", px) })
    private fun word(type: String, word: String) = IRProperty(type, JsonPrimitive(word))
    private fun box(tag: String, own: List<IRProperty> = emptyList(), kids: List<IRComponent>? = null, text: String? = null) =
        IRComponent(id = tag, name = tag, properties = own, children = kids, _tag = tag, _text = text)
    private fun table(vararg own: IRProperty) =
        box("table", own.toList(), listOf(box("tr", kids = listOf(box("td", text = "Tea"), box("td", text = "Beans")))))

    private fun width(declared: Double?, columns: Double, least: Int, most: Int, vararg own: IRProperty) =
        TableOwnLimits.of(table(*own)).width(declared, columns, least, most)

    @Test fun theLimitsOfTheTableCountForItsColumns() {
        assertEquals(160.0, width(null, 80.0, 160, 358, px("MinWidth", 160.0))!!, 0.0)
        assertEquals(160.0, width(100.0, 80.0, 160, 358, px("MinWidth", 160.0))!!, 0.0)
        assertNull(width(null, 80.0, 60, 358, px("MinWidth", 60.0)))
        assertEquals(160.0, width(200.0, 80.0, 0, 160, px("MaxWidth", 160.0))!!, 0.0)
        // A parent's constraints are no declaration of the table.
        assertNull(width(null, 80.0, 160, 160))
        assertEquals(500.0, width(500.0, 80.0, 0, 358)!!, 0.0)
    }

    @Test fun theRowsShareTheHeight() {
        val limits = TableOwnLimits.of(table(px("MinHeight", 60.0)))
        assertEquals(listOf(30.0, 30.0), limits.rows(listOf(20.0, 20.0), listOf(0.0, 0.0), 0.0, 60))
        // The rows without a height of their own take the rest, and the gaps count.
        assertEquals(listOf(20.0, 34.0), limits.rows(listOf(20.0, 20.0), listOf(20.0, 0.0), 2.0, 60))
        assertEquals(listOf(40.0, 40.0), limits.rows(listOf(40.0, 40.0), listOf(0.0, 0.0), 0.0, 60))
        assertEquals(listOf(20.0, 20.0), TableOwnLimits().rows(listOf(20.0, 20.0), listOf(0.0, 0.0), 0.0, 60))
        for (type in listOf("Height", "MinHeight")) assertNotNull(type, TableSpanGrid.of(table(px(type, 60.0))))
        assertNull(TableSpanGrid.of(table(px("MaxHeight", 60.0))))
    }

    @Test fun theWidthInsideTheEdges() {
        val edges = arrayOf(px("Width", 100.0), px("BorderLeftWidth", 4.0), word("BorderLeftStyle", "SOLID"),
            px("BorderRightWidth", 3.0), word("BorderRightStyle", "NONE"), px("PaddingRight", 5.0))
        fun inner(vararg own: IRProperty) = TableSpanGrid.of(table(*own))!!.tableWidth
        assertEquals(91.0, inner(*edges, word("BoxSizing", "BORDER_BOX"))!!, 0.0)
        assertEquals(100.0, inner(*edges)!!, 0.0)
        assertEquals(100.0, TableOwnLimits.innerWidth(table(*edges, word("BoxSizing", "BORDER_BOX")), resolved = true)!!, 0.0)
        assertNull(inner())
    }

    /** HTML §15.3.8: a `<table>` counts its edges in, so the rows and columns share what is inside them. */
    @Test fun theSharesOfTheRowsAndColumnsAreInsideTheEdges() {
        val edges = listOf("Top", "Bottom", "Left", "Right").flatMap { listOf(px("Border${it}Width", 4.0), word("Border${it}Style", "SOLID")) } +
            word("BoxSizing", "BORDER_BOX")
        fun cell(vararg own: IRProperty): Pair<Double?, Double?> {
            val drawn = PageTableSizes.applied(box("table", own.toList(), listOf(box("tr", kids = listOf(box("td", text = "A"))))))
            fun of(type: String) = com.styleconverter.runtime.core.types.ValueExtractors.extractDp(
                drawn.children!![0].children!![0].properties.lastOrNull { it.type == type }?.data)?.value?.toDouble()
            return of("Width") to of("Height")
        }
        // 60 - 2 * 4 - 2 * 2 of the browser's `border-spacing`.
        assertEquals(48.0, cell(px("Height", 60.0), *edges.toTypedArray()).second!!, 0.0)
        assertEquals(56.0, cell(px("Height", 60.0)).second!!, 0.0)
        assertEquals(88.0, cell(px("Width", 100.0), word("TableLayout", "FIXED"), *edges.toTypedArray()).first!!, 0.0)
        // Collapsed borders are the cells'.
        assertEquals(60.0, cell(px("Height", 60.0), word("BorderCollapse", "COLLAPSE"), *edges.toTypedArray()).second!!, 0.0)
    }
}
