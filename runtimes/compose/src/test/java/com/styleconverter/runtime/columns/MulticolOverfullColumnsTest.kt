package com.styleconverter.runtime.columns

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
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 56 repair R4: a balanced multicol box whose plain blocks cannot fit in
 * its columns. The O rows are the same in MulticolOverfullColumnsTests.swift.
 *
 * The document is the per-test IR of css-view-transitions
 * fragmented-during-transition-skips in run wave56-probe, verbatim except that
 * ids and names are shortened. Its reference: column one light green; column
 * two 450px light green, then 50px dark green.
 */
class MulticolOverfullColumnsTest {

    private val document = """
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"container","name":"container","properties":[{"type":"Width","data":{"type":"length","px":500}},{"type":"Height","data":{"type":"length","px":500}},{"type":"ColumnCount","data":2},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"role":"ws-after"}},{"id":"spacer","name":"spacer","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":950}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"container"},"meta":{"role":"ws-after"}},{"id":"target","name":"target","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"ViewTransitionName","data":{"type":"named","name":"target"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"container"}},{"id":"unrelated","name":"unrelated","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"ViewTransitionName","data":{"type":"named","name":"unrelated"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6784313725490196,"g":0.8470588235294118,"b":0.9019607843137255},"original":{"r":173,"g":216,"b":230}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]}]}
    """

    private val container: IRComponent
        get() = SlotComposer.compose(IRDocumentDecoder.decode(document)).first()

    // ── The count ────────────────────────────────────────────────────────

    @Test
    fun `O1 content taller than all columns needs overflow columns`() {
        // 950 + 200 in 500px columns: two full ones and one of 150px.
        assertEquals(3, MulticolOverfullColumns.columnCount(listOf(950, 200), 500, 2))
    }

    @Test
    fun `O2 content that fits is left to balance`() {
        // css-masking clip-path-columns-shape-001: 100 + 100 fills 2 x 100 exactly.
        assertNull(MulticolOverfullColumns.columnCount(listOf(100, 100), 100, 2))
        // One pixel more does not fit any longer.
        assertEquals(3, MulticolOverfullColumns.columnCount(listOf(100, 101), 100, 2))
    }

    @Test
    fun `O3 no usable height, one column, or absurdly many columns answer null`() {
        assertNull(MulticolOverfullColumns.columnCount(listOf(950, 200), 0, 2))
        assertNull(MulticolOverfullColumns.columnCount(listOf(950, 200), 500, 1))
        assertNull(MulticolOverfullColumns.columnCount(listOf(6500), 100, 2))
    }

    // ── The plain block ──────────────────────────────────────────────────

    @Test
    fun `O4 the live boxes are plain blocks`() {
        assertTrue(container.children!!.all { MulticolOverfullColumns.isPlainBlock(it) })
        // Nothing but a height is one too; without a height it is not.
        assertTrue(plain())
        assertFalse(MulticolOverfullColumns.isPlainBlock(IRComponent(id = "a", name = "a")))
    }

    @Test
    fun `O5 anything with a break rule or an inside is not plain`() {
        assertFalse(plain("BreakInside", "\"AVOID\""))
        assertFalse(plain("Contain", "[\"SIZE\"]"))
        assertFalse(plain("Float", "\"LEFT\""))
        assertFalse(plain("Position", "\"RELATIVE\""))
        assertFalse(plain("OverflowY", "\"HIDDEN\""))
        assertFalse(plain("Display", "\"INLINE_BLOCK\""))
        assertFalse(plain("BorderTopWidth", """{"px":10}"""))
        assertFalse(plain("PaddingBottom", """{"px":1}"""))
        assertFalse(plain("MarginTop", """{"px":1}"""))
        val box = container.children!!.first()
        assertFalse(MulticolOverfullColumns.isPlainBlock(box.copy(_text = "line")))
        assertFalse(MulticolOverfullColumns.isPlainBlock(box.copy(children = listOf(box))))
        assertFalse("an image is never cut", MulticolOverfullColumns.isPlainBlock(box.copy(_tag = "img")))
    }

    /** A 50px box plus one more declaration. */
    private fun plain(type: String = "Width", json: String = """{"type":"length","px":5}""") =
        MulticolOverfullColumns.isPlainBlock(
            IRComponent(
                id = "a", name = "a", properties = listOf(
                    IRProperty("Height", Json.parseToJsonElement("""{"type":"length","px":50}""")),
                    IRProperty(type, Json.parseToJsonElement(json))
                )
            )
        )

    // ── The measure pass on the live document ────────────────────────────

    /** Fixed-size placeable that records where it was placed. */
    private class FakePlaceable(w: Int, h: Int, val placedAt: MutableList<IntOffset>) : Placeable() {
        init { measuredSize = IntSize(w, h) }
        override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
        override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
            placedAt += position
        }
    }

    /** A box of declared height [h]; a second measure is a crash, as in Compose. */
    private class FakeMeasurable(val h: Int, val placedAt: MutableList<IntOffset>) : Measurable {
        var measured = 0
        override val parentData: Any? = null
        override fun measure(constraints: Constraints): Placeable {
            check(++measured == 1) { "measured twice" }
            return FakePlaceable(constraints.maxWidth, h, placedAt)
        }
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

    /** Runs the real pass on [heights]; null when it declines. */
    private fun measure(
        heights: List<Int>,
        children: List<IRComponent> = container.children!!,
        fillAuto: Boolean = false,
        overflowColumnsShown: Boolean = true
    ): Pair<List<Fragment>, List<IntOffset>>? {
        val bridge = mutableStateOf<List<Fragment>>(emptyList())
        val placedAt = mutableListOf<IntOffset>()
        val measurables = heights.map { FakeMeasurable(it, placedAt) }
        val result = with(MulticolRunFragmentMeasure) {
            scope.measureRunFragment(
                measurables = measurables,
                constraints = Constraints(maxWidth = 500, minHeight = 500, maxHeight = 500),
                childSpecs = MulticolSpannerFlow.specsFor(children),
                columnFillAuto = fillAuto, fragmentationAllowed = true,
                usedCount = 2, columnWidthPx = 242, gapPx = 16,
                overflowColumnsShown = overflowColumnsShown,
                columnBlockSizePx = 500, fragmentsBridge = bridge, logFallback = {}
            )
        }
        if (result == null) {
            // The caller measures next, so a declined pass must not have.
            assertTrue(measurables.all { it.measured == 0 })
            return null
        }
        result.placeChildren()
        assertEquals(500, result.height)
        return bridge.value to placedAt
    }

    @Test
    fun `the live document fills its columns like the reference`() {
        val (fragments, placedAt) = measure(listOf(950, 200))!!
        // One strip, no gap: the dark box starts 50px above the end of column two.
        assertEquals(listOf(IntOffset(0, 0), IntOffset(0, 950)), placedAt)
        assertEquals(
            listOf(
                Fragment(0, 0, 0, 242, 500, 0, 0),
                Fragment(1, 258, 0, 242, 500, 258, -500),
                // The overflow column (css-multicol-1 §8.2), past the 390px canvas.
                Fragment(2, 516, 0, 242, 500, 516, -1000)
            ),
            fragments
        )
    }

    @Test
    fun `balance keeps the whole-child spread everywhere else`() {
        // The content fits.
        assertNull(measure(listOf(400, 200)))
        // `continue: discard` makes no overflow columns.
        assertNull(measure(listOf(950, 200), overflowColumnsShown = false))
        // A child that is not a plain block.
        val (first, second) = container.children!!
        assertNull(measure(listOf(950, 200), listOf(first, second.copy(_text = "line"))))
    }

    @Test
    fun `fill auto still moves an empty box whole`() {
        // Unchanged by this repair: css-break background-image-006 passes on it.
        val (fragments, placedAt) = measure(listOf(950, 200), fillAuto = true)!!
        assertEquals(listOf(IntOffset(0, 0), IntOffset(0, 1000)), placedAt)
        assertEquals(2, fragments.size)
    }
}
