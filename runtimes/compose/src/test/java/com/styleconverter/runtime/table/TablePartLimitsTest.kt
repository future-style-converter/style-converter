package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 61 — css-values/calc-height-table-1 with the limits its sheet declares. Twin: TablePartLimitsTests.swift. */
class TablePartLimitsTest {

    private fun box(tag: String, types: List<String>, vararg children: IRComponent) = IRComponent(id = tag, name = tag, _tag = tag,
        properties = types.map { IRProperty(it, JsonObject(mapOf("px" to JsonPrimitive(700)))) }, children = children.toList())

    /** CSS 2.1 §10.7: no effect on cells, rows and row groups; the table and what stands in a cell keep theirs. */
    @Test fun onlyThePartsLoseTheirLimits() {
        val all = listOf("Height", "MinHeight", "MaxHeight", "MinBlockSize", "MaxBlockSize", "MinWidth")
        val table = TablePartLimits.applied(box("table", all, box("tbody", all, box("tr", all, box("td", all, box("div", all))))))
        fun types(c: IRComponent) = c.properties.map { it.type }
        val group = table.children!![0]
        val row = group.children!![0]
        assertEquals(all, types(table))
        for (part in listOf(group, row, row.children!![0])) assertEquals(listOf("Height", "MinWidth"), types(part))
        assertEquals(all, types(row.children!![0].children!![0]))
    }

    @Test fun aVerticalTableKeepsThem() {
        val table = box("table", emptyList(), box("td", listOf("MinHeight"))).copy(properties = listOf(IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL"))))
        assertSame(table, TablePartLimits.applied(table))
    }

    /** css-display-3 §2.7: a cell that floats, is absolute or is an item of a flex or grid box is a block. */
    @Test fun aCellThatIsABlockKeepsItsLimits() {
        fun with(c: IRComponent, type: String, word: String) = c.copy(properties = c.properties + IRProperty(type, JsonPrimitive(word)))
        val cell = box("td", listOf("MinHeight"))
        val row = box("tr", emptyList(), with(cell, "Float", "LEFT"), with(cell, "Position", "ABSOLUTE"), with(cell, "Position", "FIXED"))
        fun said(c: IRComponent, type: String) = c.children!!.map { cell -> cell.properties.filter { it.type == type }.map { it.data } }
        assertEquals(said(row, "MinHeight"), said(TablePartLimits.applied(row), "MinHeight"))
        // It says so: `display: table-cell` of a float is `block`.
        val float = TablePartLimits.applied(box("tr", emptyList(), with(with(cell, "Float", "LEFT"), "Display", "TABLE_CELL")))
        assertEquals(listOf(listOf(JsonPrimitive("BLOCK"))), said(float, "Display"))
        for (display in listOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")) {
            val items = with(box("tr", emptyList(), cell), "Display", display)
            assertEquals(display, said(items, "MinHeight"), said(TablePartLimits.applied(items), "MinHeight"))
        }
        val plain = TablePartLimits.applied(box("tr", emptyList(), with(cell, "Float", "NONE"), with(cell, "Position", "RELATIVE")))
        for (c in plain.children!!) assertEquals(0, c.properties.count { it.type == "MinHeight" })
    }

    /** HTML §15.3.8: a `<table>` counts its border and padding in; a `display: table` does not, nor one that says otherwise. */
    @Test fun aTableCountsItsEdgesIn() {
        fun sizing(tag: String, vararg types: String) = TableBorderBox.applied(box("div", emptyList(), box(tag, types.toList())))
            .children!![0].properties.filter { it.type == "BoxSizing" }.map { it.data }
        assertEquals(listOf(JsonPrimitive("BORDER_BOX")), sizing("table", "MinWidth", "PaddingLeft"))
        assertEquals(listOf(JsonPrimitive("BORDER_BOX")), sizing("table", "BlockSize", "BorderTopWidth"))
        assertEquals(emptyList<Any>(), sizing("div", "MinWidth", "PaddingLeft"))
        assertEquals(emptyList<Any>(), sizing("table", "MinWidth"))
        assertEquals(1, sizing("table", "MinWidth", "PaddingLeft", "BoxSizing").size)
    }
}
