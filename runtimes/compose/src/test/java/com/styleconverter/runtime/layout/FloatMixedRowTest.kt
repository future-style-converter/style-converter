package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Left and right floats beside each other (CSS 2.1 §9.5.1; twin of iOS FloatMixedRowTests). */
class FloatMixedRowTest {
    private fun box(vararg props: Pair<String, String>) =
        IRComponent(id = "b", name = "b", properties = props.map { IRProperty(it.first, Json.parseToJsonElement(it.second)) })

    private fun float(side: String, width: String = """{"type":"length","px":50}""") = box("Float" to "\"$side\"", "Width" to width)

    // css-contain/contain-inline-size-bfc-floats-001: right, left, right, then a block.
    @Test
    fun `floats of both sides are one run, the block behind them is not`() {
        val run = ComponentRenderer.blockFloatSegments(listOf(float("RIGHT"), float("LEFT"), float("RIGHT"), box()))!!
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), run.map { it.indices })
        assertEquals(setOf(0, 2), run[0].rights)
        // One side alone keeps its run, and a lone float its path.
        assertEquals(emptySet<Int>(), ComponentRenderer.blockFloatSegments(listOf(float("LEFT"), float("LEFT")))!![0].rights)
        assertNull(ComponentRenderer.blockFloatSegments(listOf(float("LEFT"), box(), float("RIGHT"))))
        // 30% needs the containing block, which a run does not hand on.
        assertNull(ComponentRenderer.blockFloatSegments(listOf(float("LEFT"), float("RIGHT", """{"type":"percentage","value":30}"""))))
    }

    /**
     * CSS2/floats-clear/adjoining-float-nested-forced-clearance-002: a box two levels down clears the left float
     * (10 px high) and stands beside the right one (20 px); one row for both would push it below the right one too.
     */
    @Test
    fun `a box that clears one side keeps the floats before it apart`() {
        val container = SlotComposer.compose(IRDocumentDecoder.decode(CLEARS_LEFT)).single()
        val plan = ComponentRenderer.blockFloatSegments(container.children!!)
        assertEquals(true, plan.orEmpty().all { it.rights.isEmpty() })
        // The page header: what follows clears both, so one row is right.
        val header = ComponentRenderer.blockFloatSegments(listOf(float("LEFT"), float("RIGHT"), box("Clear" to "\"BOTH\"")))!!
        assertEquals(setOf(1), header[0].rights)
        // A float that clears stands below the other one.
        assertNull(ComponentRenderer.blockFloatSegments(listOf(float("LEFT"), box("Float" to "\"RIGHT\"", "Clear" to "\"BOTH\""))))
    }

    /** CSS2/floats-clear/floats-clear-multicol-000: the strip of a multi-column box places its two floats itself. */
    @Test
    fun `floats that a clearance plan places are no run`() {
        val floats = listOf(float("LEFT").copy(id = "l"), float("RIGHT").copy(id = "r"))
        val strip = FloatClearancePlan(setOf("box", "l", "r"),
            listOf("l", "r").associateWith { ClearanceAdjustment(zeroFlowHeight = true) })
        assertNull(ComponentRenderer.blockFloatSegments(floats, clearance = strip))
        assertEquals(setOf(1), ComponentRenderer.blockFloatSegments(floats)!![0].rights)
    }

    private companion object {
        const val CLEARS_LEFT = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-002__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__0-181","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__1-182","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__1","properties":[{"type":"Float","data":"RIGHT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2-183","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2","properties":[],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0-184","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0","properties":[{"type":"Clear","data":"LEFT"}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2-183"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0","properties":[],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0-184"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__0-186","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__0","properties":[{"type":"MarginBottom","data":{"px":40}},{"type":"MarginTop","data":{"px":-20}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__1-187","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__1","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__2-188","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__2","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":80}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185"}}]}"""
    }

    @Test
    fun `each float goes to its own edge, and below when the line is full`() {
        fun at(widths: List<Double>, line: Double?) =
            FloatMixedRow.layout(listOf(true, false, true), widths, listOf(40.0, 30.0, 40.0), line, 0.0)
        val one = at(listOf(60.0, 70.0, 80.0), 300.0)
        assertEquals(listOf(240.0, 0.0, 160.0), one.x)
        assertEquals(listOf(0.0, 0.0, 0.0), one.y)
        assertEquals(40.0, one.height, 0.0)
        val two = at(listOf(60.0, 70.0, 80.0), 200.0)
        assertEquals(listOf(140.0, 0.0, 120.0), two.x)
        assertEquals(listOf(0.0, 0.0, 40.0), two.y)
        assertEquals(210.0, at(listOf(60.0, 70.0, 80.0), null).width, 0.0)
    }
}
