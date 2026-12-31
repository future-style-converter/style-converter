package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.page.PlacedRows.all
import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.tree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 62 — a positioned table is the containing block of the boxes in its cells (CSS 2.1 §10.1). */
class TableAroundBoxTest {

    private fun table(position: String, row: String = "") = tree(box("t", null, """Display="TABLE";$position"""), box("r", "t", """Display="TABLE_ROW";$row"""),
        box("c", "r", """Display="TABLE_CELL"""", """"meta":{"runs":[{"text":"CPU "},{"child":"f"}]}"""),
        box("f", "c", """Position="ABSOLUTE";Right={"px":2}""", """"text":"HOT","meta":{"sourceTag":"em"}"""))

    @Test fun `the box leaves the cell and its line says how high it stands`() {
        val whole = AncestorLift.resolvePlaceable(table("""Position="RELATIVE""""), PlacedInForce(), layered = true)
        assertEquals(listOf("r", "f"), whole.children!!.map { it.id })
        assertEquals("f" + AncestorLift.PLACE, all(whole.children!!.first()).last().id)
        val layer = AbsoluteLayer.split(whole)!!
        assertEquals(listOf("r"), layer.flow.children!!.map { it.id })
        assertEquals("f", layer.above.single().child.id)
    }

    /** Without the layer the box would be one more row; a row lays out its cells alone. */
    @Test fun `it stays where nobody can place it`() {
        table("""Position="RELATIVE"""").let { assertSame(it, AncestorLift.resolvePlaceable(it, PlacedInForce(), layered = false)) }
        val row = table("", """Position="RELATIVE"""").children!!.single()
        assertSame(row, AncestorLift.resolvePlaceable(row, PlacedInForce(), layered = true))
    }
}
