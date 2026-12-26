package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** A coloured header row and a striped table (CSS 2.1 §17.5.1). Twin of the iOS TableRowStylesTests. */
class TableRowStylesTest {
    private fun color(type: String, red: Double, alpha: Double = 1.0) = """{"type":"$type","data":{"srgb":{"r":$red,"g":0,"b":0,"a":$alpha}}}"""
    private val WEIGHT = """,{"type":"FontWeight","data":400}"""
    private fun part(id: String, parent: String?, tag: String, properties: String = "", text: String = "") =
        """{"id":"$id","name":"$id","properties":[$properties],"text":"$text","meta":{"sourceTag":"$tag"}""" +
            (parent?.let { ""","slot":{"parent":"$it"}}""" } ?: "}")

    /** `thead { background; color } tr:nth-child(even) { background }`; [cell] is said by the cell "Tea". */
    private fun table(cell: String = "", row: String = color("BackgroundColor", 0.5)): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[${listOf(
            part("t", null, "table"),
            part("h", "t", "thead", color("BackgroundColor", 0.2) + "," + color("Color", 1.0) + WEIGHT),
            part("r", "h", "tr"), part("a", "r", "th", text = "Name"), part("b", "r", "td", text = "Price"),
            part("q", "t", "tr", row), part("c", "q", "td", cell, "Tea"), part("d", "q", "td", text = "4"),
        ).joinToString(",")}]}""")).first()

    private fun said(c: IRComponent) = c.properties.associate { it.type to it.data.toString() }

    @Test
    fun `rows and groups hand their colours to the cells`() {
        val (name, price, tea, four) = TableSpanGrid.of(table())!!.cells.map { said(it.component) }
        assertEquals(setOf("BackgroundColor", "Color"), name.keys)              // a <th> stays bold
        assertEquals(setOf("BackgroundColor", "Color", "FontWeight"), price.keys)
        assertEquals(setOf("BackgroundColor"), tea.keys)
        assertEquals(tea, four)
    }

    @Test
    fun `a cell keeps its own colour, and two translucent paints keep the old path`() {
        val own = TableSpanGrid.of(table(color("BackgroundColor", 0.9)))!!.cells[2].component
        assertEquals(true, said(own).getValue("BackgroundColor").contains("0.9"))
        val both = table(color("BackgroundColor", 0.9, alpha = 0.5))
        assertSame(both, TableRowStyles.onCells(both))
        assertNull(TableSpanGrid.of(both))
    }
}
