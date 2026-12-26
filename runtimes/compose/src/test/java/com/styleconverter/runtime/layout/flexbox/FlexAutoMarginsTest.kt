package com.styleconverter.runtime.layout.flexbox

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 59 (lane L8, U2): `margin: auto` in a flex line. Twin: SwiftUI FlexAutoMarginsTests.swift, which also draws it. */
class FlexAutoMarginsTest {

    /** Three components of fixtures/properties/layout/flex-margin-auto.json as converted. */
    private val fixture = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"fma_row_middleleft_gap-003","name":"FMA_Row_MiddleLeft_Gap","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"FLEX"},{"type":"ColumnGap","data":{"type":"length","px":10.0}},{"type":"JustifyContent","data":"CENTER"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
        {"id":"a-004","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_row_middleleft_gap-003"}},
        {"id":"b-005","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"fma_row_middleleft_gap-003"}},
        {"id":"c-006","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"fma_row_middleleft_gap-003"}},
        {"id":"fma_row_cross-010","name":"FMA_Row_Cross","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"FLEX"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
        {"id":"a-011","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_row_cross-010"}},
        {"id":"b-012","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"fma_row_cross-010"}},
        {"id":"c-013","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginBottom","data":"auto"},{"type":"AlignSelf","data":"FLEX_END"},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"fma_row_cross-010"}},
        {"id":"fma_column-014","name":"FMA_Column","properties":[{"type":"Width","data":{"type":"length","px":160.0}},{"type":"Height","data":{"type":"length","px":120.0}},{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
        {"id":"a-015","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_column-014"}},
        {"id":"b-016","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"fma_column-014"}},
        {"id":"c-017","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"fma_column-014"}}
        ]}
    """.trimIndent()

    private fun line(name: String): List<IRComponent> =
        SlotComposer.compose(IRDocumentDecoder.decode(fixture)).first { it.name == name }.children.orEmpty()

    private fun align(c: IRComponent) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "AlignSelf" }?.data)

    @Test
    fun `an auto margin along the line takes the free space before justify-content`() {
        val ends = line("FMA_Row_MiddleLeft_Gap").map { FlexAutoMargins.ends(it, horizontal = true) }
        // 300 px, three items of 50 and two gaps of 10: 130 px are free, all before the second item.
        assertArrayEquals(intArrayOf(0, 190, 250), FlexAutoMargins.mainOffsets(intArrayOf(50, 50, 50), ends, 300, 10))
        // No room left, or no auto margin: justify-content places the items.
        assertNull(FlexAutoMargins.mainOffsets(intArrayOf(50, 50, 50), ends, 170, 10))
        assertNull(FlexAutoMargins.mainOffsets(intArrayOf(50), listOf(FlexAutoMargins.Ends(false, false)), 300, 0))
    }

    @Test
    fun `the free space is shared equally between the auto margins of the line`() {
        val both = FlexAutoMargins.Ends(true, true)
        val before = FlexAutoMargins.Ends(true, false)
        // 200 px in three shares: 66.7, 133.3, 200.
        assertArrayEquals(intArrayOf(67, 250), FlexAutoMargins.mainOffsets(intArrayOf(50, 50), listOf(both, before), 300, 0))
    }

    @Test
    fun `an auto margin across the line is an align-self and wins over the declared one`() {
        val items = FlexAutoMargins.items(line("FMA_Row_Cross"), rowAxis = true, rtl = false)
        assertEquals(listOf("FLEX_END", "CENTER", "FLEX_START"), items.map(::align))
        items.forEach { item -> assertEquals(0, item.properties.count { it.type.startsWith("Margin") }) }
        val column = line("FMA_Column")
        assertEquals(listOf("CENTER", "FLEX_END", null), FlexAutoMargins.items(column, rowAxis = false, rtl = false).map(::align))
        assertEquals(listOf("CENTER", "FLEX_START", null), FlexAutoMargins.items(column, rowAxis = false, rtl = true).map(::align))
    }

    @Test
    fun `a line without an auto margin and an absolute child stay as they are`() {
        val plain = line("FMA_Row_MiddleLeft_Gap").filter { it.name != "b" }
        assertSame(plain, FlexAutoMargins.items(plain, rowAxis = true, rtl = false))
        val absolute = SlotComposer.compose(IRDocumentDecoder.decode(
            fixture.replace("{\"type\":\"MarginLeft\"", "{\"type\":\"Position\",\"data\":\"ABSOLUTE\"},{\"type\":\"MarginLeft\"")
        )).first { it.name == "FMA_Row_MiddleLeft_Gap" }.children.orEmpty()
        assertSame(absolute, FlexAutoMargins.items(absolute, rowAxis = true, rtl = false))
    }
}
