package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.grid.AbsposGridTracks.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 59 (lane L8, U7): the grid area of an absolute child. Twin: SwiftUI AbsposGridTracksTests.swift. */
class AbsposGridTracksTest {

    /** fixtures/properties/layout/grid-abspos-area.json as converted. */
    private val fixture = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"gaa_fr-001","name":"GAA_Fr","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"px":60.0},{"fr":1.0},{"fr":2.0}]},{"type":"GridTemplateRows","data":[{"px":20.0},{"fr":1.0}]},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
        {"id":"a-002","name":"a","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"gaa_fr-001"}},
        {"id":"b-003","name":"b","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":4}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"JustifySelf","data":{"type":"center"}},{"type":"AlignSelf","data":"END"},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"gaa_fr-001"}},
        {"id":"c-004","name":"c","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":4}},{"type":"Left","data":{"px":10.0}},{"type":"Top","data":{"px":0.0}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":10.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"gaa_fr-001"}},
        {"id":"gaa_auto-005","name":"GAA_Auto","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"px":100.0},"auto","auto"]},{"type":"GridTemplateRows","data":[{"px":60.0}]},{"type":"BackgroundColor","data":{"srgb":{"r":0.21568627450980393,"g":0.2549019607843137,"b":0.3176470588235294},"original":"#374151"}}]},
        {"id":"a-006","name":"a","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"gaa_auto-005"}},
        {"id":"b-007","name":"b","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":4}},{"type":"JustifySelf","data":{"type":"end"}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"gaa_auto-005"}},
        {"id":"gaa_named-008","name":"GAA_Named","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"px":80.0},{"px":220.0}]},{"type":"GridTemplateRows","data":[{"px":30.0},{"px":30.0}]},{"type":"GridTemplateAreas","data":{"type":"areas","rows":[["side","head"],["side","main"]]}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
        {"id":"a-009","name":"a","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"name","name":"main"}},{"type":"GridRowEnd","data":{"type":"name","name":"main"}},{"type":"GridColumnStart","data":{"type":"name","name":"main"}},{"type":"GridColumnEnd","data":{"type":"name","name":"main"}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"gaa_named-008"}},
        {"id":"b-010","name":"b","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"name","name":"side"}},{"type":"GridRowEnd","data":{"type":"name","name":"side"}},{"type":"GridColumnStart","data":{"type":"name","name":"side"}},{"type":"GridColumnEnd","data":{"type":"name","name":"side"}},{"type":"JustifySelf","data":{"type":"center"}},{"type":"AlignSelf","data":"CENTER"},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"gaa_named-008"}}
        ]}
    """.trimIndent()

    /** Left and top of every child in its 300 x 60 px container. */
    private fun places(name: String): List<Pair<Double, Double>> {
        val grid = SlotComposer.compose(IRDocumentDecoder.decode(fixture)).first { it.name == name }
        fun px(c: IRComponent, type: String) = ValueExtractors.extractDp(c.properties.last { it.type == type }.data)!!.value.toDouble()
        return grid.children.orEmpty().map { child ->
            val plan = AbsposGridArea.plan(
                AbsposGridTracks.container(grid.properties, 300.0, 60.0, 0.0, 0.0, hasItems = false),
                AbsposGridTracks.child(grid.properties, child.properties), 0.0, 0.0)
            plan.x.low(px(child, "Width"), 300.0) to plan.y.low(px(child, "Height"), 60.0)
        }
    }

    @Test
    fun `fr tracks share what the px tracks leave`() {
        // 60, 80 and 160 px wide; the second row is 40 px high. The third child keeps its own insets.
        val (a, b, c) = places("GAA_Fr")
        assertEquals(60.0 to 0.0, a)
        assertEquals(140.0 + 65.0 to 40.0, b)
        assertEquals(140.0, c.first, 0.0)
    }

    @Test
    fun `auto tracks without items share the rest equally`() {
        assertEquals(listOf(100.0 to 0.0, 270.0 to 0.0), places("GAA_Auto"))
    }

    @Test
    fun `a name is the first and the last line of its area`() {
        assertEquals(listOf(80.0 to 30.0, 25.0 to 20.0), places("GAA_Named"))
    }

    @Test
    fun `items make an auto track unknown, a small factor leaves space free`() {
        assertNull(AbsposGridTracks.pixels(listOf(Track.Px(10.0), Track.Auto), 100.0, 0.0, hasItems = true, stretch = true))
        assertEquals(listOf(10.0, 40.0), AbsposGridTracks.pixels(listOf(Track.Px(10.0), Track.Fr(0.5)), 100.0, 10.0, hasItems = true, stretch = true))
        assertEquals(listOf(0.0), AbsposGridTracks.pixels(listOf(Track.Auto), 100.0, 0.0, hasItems = false, stretch = false))
    }
}
