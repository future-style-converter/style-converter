package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 56 lane L14 (U4) — pins for [TableRowBoxes]: a `display: none` row draws
 * nothing and a row's background is painted under its cells. The payloads are
 * the wave56-open per-test IR of the two pages that need it, verbatim apart
 * from the rows and properties left out.
 */
class TableRowBoxesTest {

    /** Decode + slot-compose a v2 document exactly as the harness does; the table is the only root. */
    private fun table(componentsJson: String): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).single()

    /** selectors/invalidation/nth-child-of-attr-largedom — the table and its first three body rows. */
    private val largedom = """
        {"id":"wpt__selectors__invalidation__nth-child-of-attr-largedom__0-248","name":"wpt__selectors__invalidation__nth-child-of-attr-largedom__0","properties":[{"type":"Width","data":{"type":"length","px":36.7344}},{"type":"Height","data":{"type":"length","px":1096}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"TABLE"}],"meta":{"sourceTag":"table"}},
        {"id":"invalidation__nth-child-of-attr-largedom__0__1-252","name":"invalidation__nth-child-of-attr-largedom__0__1","properties":[{"type":"Width","data":{"type":"length","px":30.7344}},{"type":"Height","data":{"type":"length","px":1064}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"TABLE_ROW_GROUP"}],"slot":{"parent":"wpt__selectors__invalidation__nth-child-of-attr-largedom__0-248"},"meta":{"sourceTag":"tbody"}},
        {"id":"invalidation__nth-child-of-attr-largedom__0__1__0-253","name":"invalidation__nth-child-of-attr-largedom__0__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"NONE"}],"slot":{"parent":"invalidation__nth-child-of-attr-largedom__0__1-252"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"invalidation__nth-child-of-attr-largedom__0__1__0__0-254","name":"invalidation__nth-child-of-attr-largedom__0__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"TABLE_CELL"}],"slot":{"parent":"invalidation__nth-child-of-attr-largedom__0__1__0-253"},"text":"1","meta":{"sourceTag":"td"}},
        {"id":"invalidation__nth-child-of-attr-largedom__0__1__1-255","name":"invalidation__nth-child-of-attr-largedom__0__1__1","properties":[{"type":"Width","data":{"type":"length","px":30.7344}},{"type":"Height","data":{"type":"length","px":24}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"invalidation__nth-child-of-attr-largedom__0__1-252"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"invalidation__nth-child-of-attr-largedom__0__1__1__0-256","name":"invalidation__nth-child-of-attr-largedom__0__1__1__0","properties":[{"type":"Width","data":{"type":"length","px":26.7344}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"TABLE_CELL"}],"slot":{"parent":"invalidation__nth-child-of-attr-largedom__0__1__1-255"},"text":"2","meta":{"sourceTag":"td"}},
        {"id":"invalidation__nth-child-of-attr-largedom__0__1__2-257","name":"invalidation__nth-child-of-attr-largedom__0__1__2","properties":[{"type":"Width","data":{"type":"length","px":30.7344}},{"type":"Height","data":{"type":"length","px":24}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8274509803921568,"g":0.8274509803921568,"b":0.8274509803921568},"original":{"r":211,"g":211,"b":211}}},{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"invalidation__nth-child-of-attr-largedom__0__1-252"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"invalidation__nth-child-of-attr-largedom__0__1__2__0-258","name":"invalidation__nth-child-of-attr-largedom__0__1__2__0","properties":[{"type":"Width","data":{"type":"length","px":26.7344}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"TABLE_CELL"}],"slot":{"parent":"invalidation__nth-child-of-attr-largedom__0__1__2-257"},"text":"3","meta":{"sourceTag":"td"}}
    """.trimIndent()

    /** css-tables/anonymous-table-cell-margin-collapsing — the red table and its three rows. */
    private val redTable = """
        {"id":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057","name":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1","properties":[{"type":"Display","data":"TABLE"},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"anonymous-table-cell-margin-collapsing__1__0-058","name":"anonymous-table-cell-margin-collapsing__1__0","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__0__0-059","name":"anonymous-table-cell-margin-collapsing__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__0-058"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__1-062","name":"anonymous-table-cell-margin-collapsing__1__1","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__2-064","name":"anonymous-table-cell-margin-collapsing__1__2","properties":[{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"}}
    """.trimIndent()

    /** The rows RenderTableContent iterates, capture mode on. */
    private fun rowsOf(table: IRComponent) = TableBoxTree.rowsOf(table.children, useUaTagDefaults = true)

    @Test
    fun `largedom - the hidden row generates no box, the shown rows stay in order`() {
        val rows = rowsOf(table(largedom))
        assertEquals(3, rows.size)                                      // the walk still sees all three
        assertEquals(listOf("2", "3"),                                  // row "1" is display: none
            TableRowBoxes.boxed(rows).map { it.children!!.single()._text })
    }

    @Test
    fun `a table without hidden rows gets its own list back`() {
        val rows = rowsOf(table(redTable))
        assertSame(rows, TableRowBoxes.boxed(rows))
    }

    @Test
    fun `largedom - the matched row is light grey, a transparent row paints nothing`() {
        val (plain, matched) = TableRowBoxes.boxed(rowsOf(table(largedom)))
        assertNull(TableRowBoxes.backgroundColor(plain))
        val grey = requireNotNull(TableRowBoxes.backgroundColor(matched)) { "the matched row lost its background" }
        assertEquals(211f / 255f, grey.red, 0.003f)
        assertEquals(grey.red, grey.blue, 0f)
    }

    @Test
    fun `margin-collapsing - two rows are green, the third has no background`() {
        val colors = rowsOf(table(redTable)).map { TableRowBoxes.backgroundColor(it) }
        assertEquals(listOf(128, 128, null), colors.map { c -> c?.let { Math.round(it.green * 255f) } })
        assertEquals(0f, colors[0]!!.red, 0f)                           // green, not the table's red
    }

    /** The loop itself is a @Composable: a source pin, this module's idiom (TableCellHugSeamWiringTest). */
    @Test
    fun `RenderTableContent iterates the boxed rows and spends the row paint`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val body = File(requireNotNull(dir) { "repo root not found" }, path).readText()
            .substringAfter("private fun RenderTableContent(").substringBefore("private fun RenderContent(")
        assertTrue(body.contains("TableRowBoxes.boxed(rows).forEach { rowComponent ->"))
        assertTrue(body.contains("modifier = com.styleconverter.runtime.table.TableRowBoxes.paint(rowComponent)"))
    }
}
