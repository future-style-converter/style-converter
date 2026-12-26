package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L10 (U1) — pins for [FixedTableTracks] on verbatim wave57-open
 * documents. The Swift twin (FixedTableTracksTests) also draws the table.
 */
class FixedTableTracksTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun cells(t: IRComponent) = TableBoxTree.rowsOf(t.children, useUaTagDefaults = true).flatMap { it.children.orEmpty() }
    private fun px(c: IRComponent, type: String) =
        ValueExtractors.extractDp(c.properties.last { it.type == type }.data)!!.value.toDouble()

    @Test
    fun `contain-content-004 - 206 px with three 2 px lines is two tracks of 100 each way`() {
        val table = roots(CONTENT_004)[1]
        assertEquals(FixedTableTracks.Cell(100.0, 100.0), FixedTableTracks.cellOf(table))
        val out = cells(FixedTableTracks.resolve(table))
        assertEquals(4, out.size)
        out.forEach { c ->
            assertEquals(100.0, px(c, "Width"), 0.0)
            assertEquals(100.0, px(c, "Height"), 0.0)
            assertEquals("BORDER_BOX", ValueExtractors.extractKeyword(c.properties.last { it.type == "BoxSizing" }.data))
        }
        // The cells keep their own boxes: the last one still holds FAIL and the PASS over it.
        assertEquals(cells(table).map { it.id }, out.map { it.id })
        assertEquals(2, out.last().children?.size)
    }

    @Test
    fun `a percentage width, a sized cell, a second line and uneven rows keep the frozen layout`() {
        assertTrue(roots(ABSOLUTE_012).flatMap(::walk).none { FixedTableTracks.cellOf(it) != null })
        val table = roots(CONTENT_004)[1]
        fun edited(edit: (IRComponent) -> IRComponent) = table.copy(children = table.children!!.mapIndexed { r, row ->
            if (r > 0) row else row.copy(children = listOf(edit(row.children!![0])) + row.children!!.drop(1)) })
        val sized = edited { it.copy(properties = it.properties + table.properties.first { p -> p.type == "Width" }) }
        assertSame(sized, FixedTableTracks.resolve(sized))
        val block = edited { it.copy(children = listOf(it.copy(id = "b", _tag = "div"))) }
        assertNull(FixedTableTracks.cellOf(block))
        val uneven = table.copy(children = listOf(table.children!![0].let { it.copy(children = it.children!!.take(1)) }) + table.children!!.drop(1))
        assertNull(FixedTableTracks.cellOf(uneven))
        // Two words could wrap in their column; one cannot, nor can the page's own spaces.
        assertNull(FixedTableTracks.cellOf(edited { it.copy(_text = "two words") }))
        assertEquals(FixedTableTracks.Cell(100.0, 100.0), FixedTableTracks.cellOf(edited { it.copy(_text = "word") }))
    }

    @Test
    fun `a table lower than its lines keeps the frozen layout`() {
        // Two rows and three 2 px lines: 46 px leave 20 each, 45 leave less than a line.
        val table = roots(CONTENT_004)[1]
        fun high(px: Int) = table.copy(properties = table.properties.map {
            if (it.type != "Height") it
            else it.copy(data = kotlinx.serialization.json.Json.parseToJsonElement("""{"type":"length","px":$px}""")) })
        assertEquals(20.0, FixedTableTracks.cellOf(high(46))!!.heightPx, 0.0)
        assertNull(FixedTableTracks.cellOf(high(45)))
    }

    private fun walk(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::walk)

    @Test
    fun `the renderer resolves a fixed table before it draws it`() {
        assertTrue(source("runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").contains("table.FixedTableTracks::resolve"))
    }

    /** The call is inside a @Composable: a source pin, this module's idiom. */
    private fun source(path: String): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        /** css-contain/contain-content-004, verbatim from wave57-open. */
        const val CONTENT_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-content-004__0-048","name":"wpt__css-contain__contain-content-004__0","properties":[],"text":"Test passes if there is the word PASS and if there is no red.","meta":{"sourceTag":"p"}},{"id":"wpt__css-contain__contain-content-004__1-049","name":"wpt__css-contain__contain-content-004__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderSpacing","data":{"type":"single","px":2}},{"type":"Height","data":{"type":"length","px":206}},{"type":"TableLayout","data":"FIXED"},{"type":"Width","data":{"type":"length","px":206}}],"meta":{"sourceTag":"table"}},{"id":"contain-content-004__1__0-050","name":"contain-content-004__1__0","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__0__0-051","name":"contain-content-004__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__0__1-052","name":"contain-content-004__1__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1-053","name":"contain-content-004__1__1","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__1__0-054","name":"contain-content-004__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1-053"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1-055","name":"contain-content-004__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Contain","data":["CONTENT"]}],"slot":{"parent":"contain-content-004__1__1-053"},"meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1__0-056","name":"contain-content-004__1__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"FontFamily","data":["monospace"]},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"FAIL","meta":{"sourceTag":"span"}},{"id":"contain-content-004__1__1__1__1-057","name":"contain-content-004__1__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontFamily","data":["monospace"]},{"type":"Left","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"PASS"}]}"""
        /** css-tables/absolute-tables-012: a fixed table with a percentage width (passes today). */
        const val ABSOLUTE_012 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__absolute-tables-012__0-025","name":"wpt__css-tables__absolute-tables-012__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-tables__absolute-tables-012__1-026","name":"wpt__css-tables__absolute-tables-012__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}}]},{"id":"absolute-tables-012__1__0-027","name":"absolute-tables-012__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"TableLayout","data":"FIXED"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__absolute-tables-012__1-026"},"meta":{"sourceTag":"table"}}]}"""
    }
}
