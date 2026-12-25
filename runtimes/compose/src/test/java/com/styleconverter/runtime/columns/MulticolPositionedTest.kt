package com.styleconverter.runtime.columns

// Wave 57 lane L7 (U3-painted-extent) — the columns are cut from what is
// painted: overflow, and the absolute boxes inside a relative one. Same P rows
// as MulticolPositionedTests.swift, which also checks the pixels (Compose needs
// a device for that).
//
// Documents: per-test IR of run wave57-open without the prose line, verbatim
// except that the test's name in ids and names is shortened to "t". The
// reference of all three is a green 100x100 square.

import com.styleconverter.runtime.columns.MulticolInkExtent.Extent
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MulticolPositionedTest {

    /** The multicol container of a document, as the renderer composes it. */
    private fun container(json: String): IRComponent =
        MulticolPositioned.placingStatics(SlotComposer.compose(IRDocumentDecoder.decode(json)).first())
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun extent(c: IRComponent) = MulticolInkExtent.extentOf(c, positioned = true)

    @Test
    fun `P1 an absolute box adds paint but no flow`() {
        val box = container(SPAN_001).children!![0]
        assertEquals(Extent(100.0, 200.0), extent(box))
        // The column strip keeps refusing positioned boxes.
        assertNull(MulticolInkExtent.extentOf(box))
    }

    @Test
    fun `P2 without top it sits below its siblings`() {
        val box = container(SPAN_002).children!![0]
        val top = box.children!![1].properties.last { it.type == "Top" }
        assertEquals(100.0, MulticolInkExtent.absolutePx(top)!!, 0.0)
        assertEquals(Extent(100.0, 200.0), extent(box))
        // Nothing to place: the same instance.
        val done = container(SPAN_001)
        assertSame(done, MulticolPositioned.placingStatics(done))
    }

    @Test
    fun `P3 a moved box paints away from its place`() {
        val boxes = container(OFFSET_RELPOS).children!!
        assertEquals(Extent(0.0, 200.0), extent(boxes[0]))
        assertEquals(Extent(75.0, 100.0, topPx = 0.0, shifted = true), extent(boxes[1]))
    }

    @Test
    fun `P4 other insets end the proof`() {
        val relative = prop("Position", "\"RELATIVE\"")
        /** One absolute box in a relative one. */
        fun nested(child: List<IRProperty>, vararg parent: IRProperty = arrayOf(relative)) = extent(IRComponent(
            id = "p", name = "p", properties = parent.toList(), children = listOf(IRComponent(
                id = "c", name = "c", properties = listOf(prop("Position", "\"ABSOLUTE\"")) + child))))
        val height = prop("Height", """{"type":"length","px":50}""")
        val top = prop("Top", """{"px":10}""")
        assertEquals(Extent(0.0, 60.0), nested(listOf(height, top)))
        assertNull("an automatic height", nested(listOf(top)))
        assertNull("placed by another box", nested(listOf(height, top), prop("Orphans", "2")))
        for (other in listOf(prop("Bottom", """{"px":0}"""), prop("Right", """{"px":0}"""),
            prop("Left", """{"px":5}"""), prop("Top", """{"type":"percentage","value":50}""")))
            assertNull(other.toString(), nested(listOf(height, top, other)))
        assertNull(nested(listOf(height, top), prop("Position", "\"STICKY\"")))
        assertNull(nested(listOf(height, top), relative, prop("Left", """{"px":5}""")))
    }

    @Test
    fun `P5 what one strip cannot show`() {
        fun shows(e: Extent, y: Double) = MulticolPositioned.stripShows(e, y, 100.0)
        assertTrue(shows(Extent(100.0, 200.0), 0.0))
        assertFalse("paints into the column before", shows(Extent(50.0, 50.0, topPx = -10.0), 100.0))
        assertTrue(shows(Extent(75.0, 100.0, shifted = true), 0.0))
        assertFalse("a moved box across an edge", shows(Extent(75.0, 100.0, shifted = true), 50.0))
    }

    @Test
    fun `the segment balances its paint`() {
        for (json in listOf(SPAN_001, SPAN_002)) {
            val specs = MulticolSpannerFlow.specsFor(container(json).children)
            val plan = MulticolSegmentSlices.plan(
                // The measured heights: 100, the empty spanner, 100.
                specs.zip(listOf(100, 0, 100)) { s, h ->
                    MulticolSpannerFlow.Child(h, s.role, s.explicitBlockSize, s.paint)
                }, columnCount = 2, columnWidthPx = 50, columnGapPx = 0, containerWidthPx = 100)!!
            // 200px of paint: two columns of 100px. The segment below the
            // spanner starts after that paint, in the strip and on the page.
            assertEquals(listOf(0, 200, 200), plan.stripOffsetsPx)
            assertEquals(listOf(0, 0, 100, 100), plan.fragments.map { it.clipTop })
            assertEquals(listOf(0, -100, -100, -150), plan.fragments.map { it.translateY })
            assertEquals(150, plan.containerBlockSizePx)
        }
    }

    @Test
    fun `the run fills columns with its paint`() {
        val specs = MulticolSpannerFlow.specsFor(container(OFFSET_RELPOS).children)
        val plan = MulticolRunFragment.runPlan(
            listOf(0, 75), columnBlockSizePx = 100, columnWidthPx = 50, columnGapPx = 0, columnCount = 2,
            inkPx = specs.map { it.paint!!.inkPx.toInt() })
        assertEquals(listOf(0, 0), plan.yOffsetsPx)
        assertEquals(listOf(0, -100), plan.fragments.map { it.translateY })
    }

    @Test
    fun `only boxes that are sliced keep their overflow`() {
        fun ids(c: IRComponent) = MulticolPositioned.overflowingBoxes(c, MulticolSpannerFlow.specsFor(c.children))
        val run = container(OFFSET_RELPOS)
        assertEquals(run.children!!.map { it.id }.toSet(), ids(run))
        assertEquals(setOf(container(SPAN_001).children!![0].id), ids(container(SPAN_001)))
        // Under `column-fill: balance` the run does not read the paint.
        assertEquals(emptySet<String>(), ids(run.copy(properties = run.properties.filter { it.type != "ColumnFill" })))
    }

    private companion object {
        /** css-multicol column-balancing-with-span-and-oof-001: `top: 0`, 200px. */
        const val SPAN_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-211","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}}]},{"id":"t__1__0-212","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"t__1-211"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0-213","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0-212"},"meta":{"role":"ws-after"}},{"id":"t__1__0__1-214","name":"t__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":200}},{"type":"Top","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-212"}},{"id":"t__1__1-215","name":"t__1__1","properties":[{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"t__1-211"},"meta":{"role":"ws-after"}},{"id":"t__1__2-216","name":"t__1__2","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1-211"}}]}"""
        /** css-multicol column-balancing-with-span-and-oof-002: no `top`, 100px. */
        const val SPAN_002 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-218","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}}]},{"id":"t__1__0-219","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"t__1-218"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0-220","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-219"},"meta":{"role":"ws-after"}},{"id":"t__1__0__1-221","name":"t__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-219"}},{"id":"t__1__1-222","name":"t__1__1","properties":[{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"t__1-218"},"meta":{"role":"ws-after"}},{"id":"t__1__2-223","name":"t__1__2","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1-218"}}]}"""
        /**
         * css-break abspos-in-offset-relpos: 200px in a 0px box, then a box
         * moved down by 25px with an absolute box moved up by 25px.
         */
        const val OFFSET_RELPOS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-002","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"t__1__0-003","name":"t__1__0","properties":[{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"t__1-002"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0-004","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0-003"},"meta":{"role":"ws-after"}},{"id":"t__1__0__1-005","name":"t__1__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-003"}},{"id":"t__1__1-006","name":"t__1__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":25}},{"type":"Height","data":{"type":"length","px":75}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"t__1-002"}},{"id":"t__1__1__0-007","name":"t__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-25}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__1-006"}}]}"""
    }
}
