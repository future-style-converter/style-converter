package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 59 (lane L8, U8): one column plan for the rows of an automatic table. */
class TableSharedColumnsTest {

    /** Three rows of two cells: 40 + 90 px, 120 + 30 px, two texts; as converted. */
    private val rows = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"tsc_rows-001","name":"TSC_Rows","properties":[{"type":"Display","data":"TABLE"},{"type":"BorderSpacing","data":{"type":"single","px":0.0}}]},
        {"id":"r1-002","name":"r1","properties":[{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"tsc_rows-001"}},
        {"id":"a-003","name":"a","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"r1-002"}},
        {"id":"x-004","name":"x","properties":[{"type":"Width","data":{"type":"length","px":40.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"a-003"}},
        {"id":"b-005","name":"b","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"r1-002"}},
        {"id":"x-006","name":"x","properties":[{"type":"Width","data":{"type":"length","px":90.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"b-005"}},
        {"id":"r2-007","name":"r2","properties":[{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"tsc_rows-001"}},
        {"id":"a-008","name":"a","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9607843137254902,"g":0.6196078431372549,"b":0.043137254901960784},"original":"#f59e0b"}}],"slot":{"parent":"r2-007"}},
        {"id":"x-009","name":"x","properties":[{"type":"Width","data":{"type":"length","px":120.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"a-008"}},
        {"id":"b-010","name":"b","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"r2-007"}},
        {"id":"x-011","name":"x","properties":[{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"b-010"}},
        {"id":"r3-012","name":"r3","properties":[{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"tsc_rows-001"}},
        {"id":"a-013","name":"a","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"BackgroundColor","data":{"srgb":{"r":0.5450980392156862,"g":0.3607843137254902,"b":0.9647058823529412},"original":"#8b5cf6"}}],"slot":{"parent":"r3-012"},"text":"Name"},
        {"id":"b-014","name":"b","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}],"slot":{"parent":"r3-012"},"text":"A longer value"}
        ]}
    """.trimIndent()

    private val table = SlotComposer.compose(IRDocumentDecoder.decode(rows)).first()

    private fun IRComponent.plus(type: String, px: Double) =
        copy(properties = properties + IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(px)))))

    @Test
    fun `a column is as wide as its widest cell in any row`() {
        val grid = requireNotNull(TableSpanGrid.of(table)) { "no column plan" }
        assertEquals(3 to 2, grid.rows to grid.cols)
        assertEquals(listOf(120.0, 90.0), TableSpanGrid.columnWidths(grid, listOf(40.0, 90.0, 120.0, 30.0, 35.0, 80.0), 0.0))
    }

    @Test
    fun `a table with a width, one row, or declared cells keep their path`() {
        assertNull(TableSpanGrid.of(table.plus("Width", 300.0)))
        assertNull(TableSpanGrid.of(table.copy(children = table.children!!.take(1))))
        assertNull(TableSpanGrid.of(table.copy(children = table.children!!.map { row ->
            row.copy(children = row.children!!.map { it.plus("Width", 50.0) }) })))
    }
}
