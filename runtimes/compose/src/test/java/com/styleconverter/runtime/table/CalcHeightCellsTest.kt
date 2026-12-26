package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRTextStyle
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L10 (U6) — pins for [CalcHeightCells] on verbatim wave57-open
 * documents. The Swift twin (CalcHeightCellsTests) also draws the table.
 */
class CalcHeightCellsTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun walk(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::walk)

    /** Wave 59 (L8 U3): 26.2 px of Inter per cell make a column of 26 px, not 27; ColumnText asks by the name. */
    @Test
    fun `calc-height-table-1 - the columns are as wide as their text`() {
        assertEquals(26, ColumnText.columnWidth(26.2f))
        assertEquals(27, ColumnText.columnWidth(26.5f))
        val (made, own) = walk(CalcHeightCells.resolve(roots(CALC_TABLE).last())).partition { CalcHeightCells.isGenerated(it.name) }
        assertEquals(listOf("cell", "cell", "cell", "cell"), made.map { it._text })
        assertTrue(own.all { it._text == null })
    }

    @Test
    fun `calc-height-table-1 - every text stands in a centring box of 500 px`() {
        val table = CalcHeightCells.resolve(roots(CALC_TABLE).last())
        val boxes = walk(table).filter { it.id.endsWith("#middle") }
        assertEquals(listOf("cell", "cell", "cell", "cell"), boxes.map { it._text })
        // ChildlessFlexText is what centres it; it accepts the box.
        boxes.forEach { assertEquals(com.styleconverter.runtime.layout.flexbox.ChildlessFlexText.CrossPlace.CENTER,
            com.styleconverter.runtime.layout.flexbox.ChildlessFlexText.crossPlace(it, it.properties)) }
        // No group, row or cell keeps a height of its own.
        assertEquals(boxes.size, walk(table).count { c -> c.properties.any { it.type == "Height" } })
    }

    /** Wave 58 (L47): the text moves to a box of its own, and its bold word with it. */
    @Test
    fun `a bold word stays bold in the centring box`() {
        val bold = listOf(IRTextStyle(0, 2, bolder = true))
        fun styled(c: IRComponent): IRComponent = c.copy(children = c.children?.map(::styled), textStyles = c._text?.let { bold })
        val boxes = walk(CalcHeightCells.resolve(styled(roots(CALC_TABLE).last()))).filter { it.id.endsWith("#middle") }
        assertEquals(List(4) { bold }, boxes.map { it.textStyles })
    }

    @Test
    fun `its columns take their content width`() {
        val table = roots(CALC_TABLE).last()
        assertFalse(TableCellHug.chrome(table, fabricatedDefault = false).hug)
        assertEquals(TableCellHug.Chrome(stroke = false, hug = true),
            TableCellHug.chrome(CalcHeightCells.resolve(table), fabricatedDefault = false))
    }

    @Test
    fun `px heights and a declared alignment keep their instance`() {
        roots(EMPTY_CELL).forEach { assertSame(it, CalcHeightCells.resolve(it)) }
        val table = roots(CALC_TABLE).last()
        val aligned = table.copy(properties = table.properties +
            com.styleconverter.runtime.core.ir.IRProperty("VerticalAlign", kotlinx.serialization.json.JsonPrimitive("TOP")))
        assertSame(aligned, CalcHeightCells.resolve(aligned))
    }

    @Test
    fun `the renderer resolves the table before it draws it`() {
        val renderer = source("runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
        assertTrue(renderer.contains("table.CalcHeightCells::resolve"))
        // Wave 59 (L8 U3): the text of its cells is a column.
        assertTrue(renderer.contains("table.ColumnText.modifier(name, unfilledText, paintedTextStyle)"))
    }

    /** The call is inside a @Composable: a source pin, this module's idiom. */
    private fun source(path: String): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        /** css-values/calc-height-table-1, verbatim from wave57-open. */
        const val CALC_TABLE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-values__calc-height-table-1__0-057","name":"wpt__css-values__calc-height-table-1__0","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"OUTSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"OUTSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"OUTSET"}],"meta":{"sourceTag":"table"}},{"id":"calc-height-table-1__0__0-058","name":"calc-height-table-1__0__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}}],"slot":{"parent":"wpt__css-values__calc-height-table-1__0-057"},"meta":{"sourceTag":"tbody"}},{"id":"calc-height-table-1__0__0__0-059","name":"calc-height-table-1__0__0__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}}],"slot":{"parent":"calc-height-table-1__0__0-058"},"meta":{"sourceTag":"tr","role":"ws-after"}},{"id":"calc-height-table-1__0__0__0__0-060","name":"calc-height-table-1__0__0__0__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__0-059"},"text":"cell","meta":{"sourceTag":"td","role":"ws-after"}},{"id":"calc-height-table-1__0__0__0__1-061","name":"calc-height-table-1__0__0__0__1","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__0-059"},"text":"cell","meta":{"sourceTag":"td"}},{"id":"calc-height-table-1__0__0__1-062","name":"calc-height-table-1__0__0__1","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}}],"slot":{"parent":"calc-height-table-1__0__0-058"},"meta":{"sourceTag":"tr"}},{"id":"calc-height-table-1__0__0__1__0-063","name":"calc-height-table-1__0__0__1__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__1-062"},"text":"cell","meta":{"sourceTag":"td","role":"ws-after"}},{"id":"calc-height-table-1__0__0__1__1-064","name":"calc-height-table-1__0__0__1__1","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__1-062"},"text":"cell","meta":{"sourceTag":"td"}}]}"""
        /** css-tables/baseline-empty-cell-001: px cell heights and `baseline` rows (passes today). */
        const val EMPTY_CELL = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__baseline-empty-cell-001__0-072","name":"wpt__css-tables__baseline-empty-cell-001__0","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},{"id":"baseline-empty-cell-001__0__0-073","name":"baseline-empty-cell-001__0__0","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"BASELINE"}}],"slot":{"parent":"wpt__css-tables__baseline-empty-cell-001__0-072"},"meta":{"sourceTag":"tr"}},{"id":"baseline-empty-cell-001__0__0__0-074","name":"baseline-empty-cell-001__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"baseline-empty-cell-001__0__0-073"},"text":"ABCDE","meta":{"sourceTag":"td"}},{"id":"baseline-empty-cell-001__0__0__1-075","name":"baseline-empty-cell-001__0__0__1","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"baseline-empty-cell-001__0__0-073"},"meta":{"sourceTag":"td"}}]}"""
    }
}
