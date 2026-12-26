package com.styleconverter.runtime.columns

// Wave 56 lane L17 (U3-spanner-slices) — the G-table: a multicol container
// with a painted spanner slices the segment on each side of it.
//
// The live rows are the per-test IR of tools/titan/runs/wave56-open
// (css-multicol column-balancing-paged-001-print and baseline-007): child
// properties verbatim. What the reference of the first one shows: a 288px
// yellow box split 144 + 144 over two 171px columns, a 192px spanner, a
// 288px pink box split the same way — 480px in all. wave56-open Android
// painted each box whole in column one (f 0.9658).
//
// Twin: MulticolSegmentSlicesTests.swift carries the same G rows.

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.columns.FragmentGeometry.Fragment
import com.styleconverter.runtime.columns.MulticolSpannerFlow.Child
import com.styleconverter.runtime.columns.MulticolSpannerFlow.Role
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MulticolSegmentSlicesTest {

    // ── The pure G-table ─────────────────────────────────────────────────

    private fun flow(h: Int, explicit: Boolean = true) = Child(h, Role.FLOW, explicit)
    private fun spanner(h: Int) = Child(h, Role.SPANNER, true)

    /** The paged-001-print container: 358 wide, two 171px columns, 16px gap. */
    private fun plan(vararg children: Child, columns: Int = 2) =
        MulticolSegmentSlices.plan(children.toList(), columns, 171, 16, 358)

    @Test
    fun `G1 a box on each side of the spanner is cut in half`() {
        val p = plan(flow(288), spanner(192), flow(288))!!
        assertEquals("the strip stacks all three", listOf(0, 288, 480), p.stripOffsetsPx)
        assertEquals(480, p.containerBlockSizePx)
        assertEquals(
            listOf(
                Fragment(0, 0, 0, 171, 144, 0, 0),
                Fragment(1, 187, 0, 171, 144, 187, -144),
                // The spanner: whole, full width, from strip 288 to 144.
                Fragment(0, 0, 144, 358, 192, 0, -144),
                // The second box starts at strip 480 and shows at 336.
                Fragment(0, 0, 336, 171, 144, 0, -144),
                Fragment(1, 187, 336, 171, 144, 187, -288)
            ),
            p.fragments
        )
    }

    @Test
    fun `G2 the container height is the spanner plan's`() {
        // Both passes must agree, or the box would change size when it slices.
        val children = listOf(flow(99), spanner(20), flow(20))
        assertEquals(
            MulticolSpannerFlow.plan(children, 3).containerBlockSizePx,
            MulticolSegmentSlices.plan(children, 3, 100, 10, 320)!!.containerBlockSizePx
        )
    }

    @Test
    fun `G3 nothing cut keeps the whole-child placement`() {
        // Two boxes that fill one column each.
        assertNull(plan(flow(50), flow(50), spanner(20)))
        assertNull(plan(spanner(20)))
    }

    @Test
    fun `G4 a cut among several children is refused`() {
        // Their balance point is a box edge, not half of the total.
        assertNull(plan(flow(70), flow(35), flow(15), spanner(10)))
        // A content-sized box has line boxes the cut would tear.
        assertNull(plan(flow(288, explicit = false), spanner(192)))
    }

    @Test
    fun `G5 other owners keep their shapes`() {
        assertNull("no spanner", plan(flow(288), flow(288)))
        assertNull("one column", plan(flow(288), spanner(192), columns = 1))
        assertNull("abspos anchor", plan(flow(288), spanner(10), Child(100, Role.STATIC)))
        assertNull("forced break", plan(Child(288, Role.FLOW_BREAK_AFTER, true), spanner(10)))
    }

    @Test
    fun `G6 the last band stops where the box stops`() {
        // 100px over three columns balance at 34px, so column three holds only
        // 32px; a full band there would show the spanner's first 2px as well.
        val p = MulticolSegmentSlices.plan(listOf(flow(100), spanner(20)), 3, 100, 10, 320)!!
        assertEquals(
            listOf(
                Fragment(0, 0, 0, 100, 34, 0, 0),
                Fragment(1, 110, 0, 100, 34, 110, -34),
                Fragment(2, 220, 0, 100, 32, 220, -68),
                // The spanner still starts below the full column height.
                Fragment(0, 0, 34, 320, 20, 0, -66)
            ),
            p.fragments
        )
        assertEquals(54, p.containerBlockSizePx)
    }

    @Test
    fun `G7 a box behind the last spanner is sliced on its own`() {
        // css-multicol baseline-003 and -004: text spanners, then the 20px box
        // of a br. baseline-006 and -007 end the same way. The box paints
        // nothing, so these documents take this path without a visible change.
        val p3 = MulticolSegmentSlices.plan(listOf(spanner(18), flow(20)), 3, 100, 10, 320)!!
        assertEquals(listOf(0, 18), p3.stripOffsetsPx)
        assertEquals("7 + 7 + 6", listOf(18, 7, 7, 6), p3.fragments.map { it.clipHeight })
        assertEquals(25, p3.containerBlockSizePx)
        // The container keeps the size the whole-child placement gave it.
        assertEquals(25, MulticolSpannerFlow.plan(listOf(spanner(18), flow(20)), 3).containerBlockSizePx)
        assertNotNull(MulticolSegmentSlices.plan(listOf(spanner(32), spanner(18), flow(20)), 3, 100, 10, 320))
    }

    // ── The measure pass on the live document ────────────────────────────

    /** Fixed-size placeable that records where it was placed. */
    private class FakePlaceable(w: Int, h: Int, val placedAt: MutableList<IntOffset>) : Placeable() {
        init { measuredSize = IntSize(w, h) }
        override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
        override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
            placedAt += position
        }
    }

    /** A box of declared height [h] that fills the offered width. */
    private class FakeMeasurable(val h: Int, val placedAt: MutableList<IntOffset>) : Measurable {
        override val parentData: Any? = null
        override fun measure(constraints: Constraints): Placeable =
            FakePlaceable(constraints.maxWidth, h, placedAt)
        override fun minIntrinsicWidth(height: Int) = 0
        override fun maxIntrinsicWidth(height: Int) = 0
        override fun minIntrinsicHeight(width: Int) = h
        override fun maxIntrinsicHeight(width: Int) = h
    }

    private val scope = object : MeasureScope {
        override val density = 1f
        override val fontScale = 1f
        override val layoutDirection = LayoutDirection.Ltr
    }

    /** The inner multicol's children, properties verbatim (ids shortened). */
    private fun pagedChildren(): List<IRComponent> = listOf(
        component("207", "block1", """[["Height",{"type":"length","px":288}]]"""),
        component("208", "spanner", """[["ColumnSpan","ALL"],["Height",{"type":"length","px":192}]]"""),
        component("209", "block2", """[["Height",{"type":"length","px":288}]]""")
    )

    private fun component(id: String, text: String, properties: String) = IRComponent(
        id = id, name = "div", _text = text,
        properties = (Json.parseToJsonElement(properties) as kotlinx.serialization.json.JsonArray).map {
            val pair = it as kotlinx.serialization.json.JsonArray
            IRProperty((pair[0] as kotlinx.serialization.json.JsonPrimitive).content, pair[1])
        }
    )

    /** Runs the real measure + placement; returns (height, fragments, placements). */
    private fun measure(definiteHeight: Boolean): Triple<Int, List<Fragment>, List<IntOffset>>? {
        val bridge = mutableStateOf<List<Fragment>>(emptyList())
        val placedAt = mutableListOf<IntOffset>()
        val result = with(MulticolSpannerFlowMeasure) {
            scope.measureSpannerFlow(
                measurables = listOf(288, 192, 288).map { FakeMeasurable(it, placedAt) },
                constraints = Constraints(maxWidth = 358),
                childSpecs = MulticolSpannerFlow.specsFor(pagedChildren()),
                usedCount = 2, columnWidthPx = 171, gapPx = 16,
                definiteBlockSize = definiteHeight, fragmentationAllowed = true,
                fragmentsBridge = bridge, logFallback = {}
            )
        } ?: return null
        result.placeChildren()
        return Triple(result.height, bridge.value, placedAt)
    }

    @Test
    fun `the live paged-001-print children are measured into five bands`() {
        val (height, fragments, placedAt) = measure(definiteHeight = false)!!
        assertEquals(480, height)
        assertEquals("two bands, the spanner, two bands", 5, fragments.size)
        assertEquals("each child is placed once, in the strip",
            listOf(IntOffset(0, 0), IntOffset(0, 288), IntOffset(0, 480)), placedAt)
    }

    // Wave 58 (L25 U2): css-multicol/baseline-006, a 99px box over three columns
    // and then the spanner with the word, 20px high, its baseline 15px down.
    @Test
    fun `the first baseline is where the replay paints the line`() {
        val p = plan(flow(99), spanner(20), columns = 3)!!
        assertEquals("33px of columns, then the line", 48, MulticolSegmentSlices.firstBaseline(p, listOf(null, 15)))
        assertNull("no line, no baseline", MulticolSegmentSlices.firstBaseline(p, listOf(null, null)))
    }

    @Test
    fun `a definite height keeps the whole-child placement`() {
        val (_, fragments, placedAt) = measure(definiteHeight = true)!!
        assertEquals(emptyList<Fragment>(), fragments)
        assertNotNull(placedAt.find { it == IntOffset(0, 144) })
    }
}
