package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L10 (U5) — pins for [CellScrollerHeight] on verbatim wave57-open
 * documents. The Swift twin (CellScrollerHeightTests) also draws the table.
 */
class CellScrollerHeightTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun walk(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::walk)

    /** The cell of [table] after the rewrite. */
    private fun cell(table: IRComponent) = walk(CellScrollerHeight.resolve(table)).single { it._tag == "td" }

    @Test
    fun `percentage-sizing-of-table-cell-007 - the scroller is its 100 px min-height`() {
        // With and without the anonymous row that Compose adds around the cell.
        val table = roots(CELL_007).single()
        for (t in listOf(table, AnonymousTableFixup.resolve(table))) {
            val before = walk(t).single { it._tag == "td" }
            val box = cell(t).children!!.single()
            assertEquals(100.0, ValueExtractors.extractDp(box.properties.single { it.type == "Height" }.data)!!.value.toDouble(), 0.0)
            // Nothing else moved: same wires in the same order, same 200 px child.
            assertEquals(before.children!![0].properties.map { it.type }, box.properties.map { it.type })
            assertSame(before.children!![0].children, box.children)
        }
    }

    @Test
    fun `a cell with a height and a box that does not scroll keep their instance`() {
        for (doc in listOf(CHILDREN_003, CHILDREN_004)) for (c in roots(doc).flatMap(::walk))
            assertSame(c, CellScrollerHeight.resolve(c))
        val table = roots(CELL_007).single()
        val visible = table.copy(children = table.children!!.map { c -> c.copy(children = c.children!!.map { k ->
            k.copy(properties = k.properties.filterNot { it.type == "OverflowY" }) }) })
        assertSame(visible, CellScrollerHeight.resolve(visible))
    }

    @Test
    fun `a height around the cell or a neighbour beside it keeps the table`() {
        val table = AnonymousTableFixup.resolve(roots(CELL_007).single())
        val row = table.children!!.single()
        val px = walk(table).first { c -> c.properties.any { it.type == "MinHeight" } }.properties.first { it.type == "MinHeight" }
        fun kept(t: IRComponent) = assertSame(t, CellScrollerHeight.resolve(t))
        // The finished cell is then higher than the scroller's own min-height.
        for (type in listOf("Height", "MinHeight")) {
            val high = px.copy(type = type)
            kept(table.copy(properties = listOf(high)))
            kept(table.copy(children = listOf(row.copy(properties = row.properties + high))))
        }
        val cell = row.children!!.single()
        kept(table.copy(children = listOf(row.copy(children = listOf(cell, cell.copy(id = "n", children = null))))))
    }

    @Test
    fun `the renderer settles the scroller before it draws the cell`() {
        assertTrue(source("runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").contains("table.CellScrollerHeight::resolve"))
    }

    /** The call is inside a @Composable: a source pin, this module's idiom. */
    private fun source(path: String): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        /** percentage-sizing-of-table-cell-007, verbatim from wave57-open. */
        const val CELL_007 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0-275","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0","properties":[{"type":"Height","data":{"type":"percentage","value":100}}],"meta":{"sourceTag":"table"}},{"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0-276","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0-275"},"meta":{"sourceTag":"td"}},{"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0-277","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"OverflowY","data":"SCROLL"}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-007__0__0-276"}},{"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0__0-278","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0-277"}}]}"""
        /** -children-003: the cell has a height (right today). */
        const val CHILDREN_003 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__0-279","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__1-280","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__2-281","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__2","properties":[{"type":"Display","data":"TABLE"}]},{"id":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0-282","name":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Height","data":{"type":"percentage","value":100}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__2-281"}},{"id":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0__0-283","name":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0__0","properties":[{"type":"OverflowY","data":"AUTO"},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0-282"}}]}"""
        /** -children-004: the cell has a px height (right today). */
        const val CHILDREN_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__0-284","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__1-285","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__2-286","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__2","properties":[{"type":"Display","data":"TABLE"}]},{"id":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0-287","name":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__2-286"}},{"id":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0__0-288","name":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0__0","properties":[{"type":"OverflowY","data":"AUTO"},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0-287"}}]}"""
    }
}
