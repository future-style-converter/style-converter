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
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.columns.FragmentGeometry.Fragment
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57: `column-height` with `column-wrap: nowrap`. The H rows are the same in
 * MulticolColumnHeightTests.swift.
 *
 * The document is the per-test IR of css-multicol/column-height-005, verbatim except that ids and
 * names are shortened. Its reference is a 100px green square, all of the red box covered.
 */
class MulticolColumnHeightTest {

    private val document = """
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"line","name":"line","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"red","name":"red","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"columns","name":"columns","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnHeight","data":{"px":100}},{"type":"ColumnWrap","data":"NOWRAP"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":400}},{"type":"RowGap","data":{"type":"length","px":20}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"red"}},{"id":"tall","name":"tall","properties":[{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"columns"}}]}
    """

    /** The 50 x 400 multicol box inside the red one. */
    private val columns: IRComponent
        get() = SlotComposer.compose(IRDocumentDecoder.decode(document))
            .first { it.name == "red" }.children!!.single()

    private fun config(component: IRComponent = columns) =
        MultiColumnExtractor.extractMultiColumnConfig(component.properties.map { it.type to it.data })

    @Test
    fun `H1 the live box asks for one row of 100px columns`() {
        assertEquals(100.dp, MulticolColumnHeight.singleRowHeight(config()) { error(it) })
    }

    @Test
    fun `H2 rows, rules and an auto height are refused`() {
        val logs = mutableListOf<String>()
        // column-height-001 and most of the family: `column-wrap` left at `auto` makes rows.
        assertNull(MulticolColumnHeight.singleRowHeight(config().copy(columnNowrap = false)) { logs += it })
        assertNull(MulticolColumnHeight.singleRowHeight(config().copy(ruleStyle = ColumnRuleStyle.SOLID)) { logs += it })
        assertEquals(2, logs.size)
        // No column height is not a refusal: every other multicol document says nothing.
        assertNull(MulticolColumnHeight.singleRowHeight(config().copy(columnHeight = null)) { error(it) })
    }

    @Test
    fun `H2b a vertical container and one of unknown width are refused aloud`() {
        assertNull(MulticolColumnHeight.outOfReach(vertical = false, widthKnown = true))
        // Through the pass: the reason is logged, and nothing was measured.
        fun logs(vertical: Boolean, maxWidth: Int): List<String> {
            val logs = mutableListOf<String>()
            val child = FakeMeasurable(mutableListOf())
            assertNull(with(MulticolColumnHeight) {
                scope.measureSingleRow(
                    measurables = listOf(child), constraints = Constraints(maxWidth = maxWidth, maxHeight = 400),
                    childSpecs = MulticolSpannerFlow.specsFor(columns.children!!),
                    config = config().copy(verticalWritingMode = vertical), usedCount = 2, columnWidthPx = 25,
                    gapPx = 0, definiteBlockSize = true, fragmentsBridge = mutableStateOf(emptyList()),
                    logFallback = { logs += it })
            })
            assertEquals(0, child.measured)
            return logs
        }
        assertEquals(listOf("column-height in a vertical writing mode"), logs(vertical = true, maxWidth = 50))
        assertEquals(listOf("column-height in a container of unknown width"),
            logs(vertical = false, maxWidth = Constraints.Infinity))
    }

    @Test
    fun `H3 the number of columns`() {
        assertEquals(4, MulticolColumnHeight.columnCount(400, 100, 2, fillAuto = true))
        assertEquals(5, MulticolColumnHeight.columnCount(401, 100, 2, fillAuto = true))
        // One column holds it.
        assertNull(MulticolColumnHeight.columnCount(100, 100, 2, fillAuto = true))
        // Balancing what fits makes shorter columns; what does not fit fills them.
        assertNull(MulticolColumnHeight.columnCount(150, 100, 2, fillAuto = false))
        assertEquals(3, MulticolColumnHeight.columnCount(250, 100, 2, fillAuto = false))
        // Absurdly many.
        assertNull(MulticolColumnHeight.columnCount(6500, 100, 2, fillAuto = true))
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

    /** The 400px child; its height follows the constraints like `Modifier.height` does. */
    private class FakeMeasurable(val placedAt: MutableList<IntOffset>) : Measurable {
        var measured = 0
        override val parentData: Any? = null
        override fun measure(constraints: Constraints): Placeable {
            check(++measured == 1) { "measured twice" }
            return FakePlaceable(constraints.maxWidth, minOf(400, constraints.maxHeight), placedAt)
        }
        override fun minIntrinsicWidth(height: Int) = 0
        override fun maxIntrinsicWidth(height: Int) = 0
        override fun minIntrinsicHeight(width: Int) = 400
        override fun maxIntrinsicHeight(width: Int) = 400
    }

    private val scope = object : MeasureScope {
        override val density = 1f
        override val fontScale = 1f
        override val layoutDirection = LayoutDirection.Ltr
    }

    /** Runs the pass on [box]: the reported height and the fragments; null when it declines. */
    private fun measure(box: IRComponent = columns, definite: Boolean = true): Pair<Int, List<Fragment>>? {
        val bridge = mutableStateOf<List<Fragment>>(emptyList())
        val placedAt = mutableListOf<IntOffset>()
        val child = FakeMeasurable(placedAt)
        val result = with(MulticolColumnHeight) {
            scope.measureSingleRow(
                measurables = listOf(child),
                constraints = Constraints(maxWidth = 50, maxHeight = 400),
                childSpecs = MulticolSpannerFlow.specsFor(box.children!!),
                config = config(box), usedCount = 2, columnWidthPx = 25, gapPx = 0,
                definiteBlockSize = definite, fragmentsBridge = bridge, logFallback = {}
            )
        }
        if (result == null) {
            // The caller measures next, so a declined pass must not have.
            assertEquals(0, child.measured)
            return null
        }
        assertEquals(50, result.width)
        result.placeChildren()
        assertEquals(listOf(IntOffset(0, 0)), placedAt)
        return result.height to bridge.value
    }

    @Test
    fun `the live document covers the red square with four columns`() {
        // 4 x 25 = 100px wide and 100px tall, starting at the red box's own corner.
        val square = List(4) { i -> Fragment(i, i * 25, 0, 25, 100, i * 25, -i * 100) }
        assertEquals(400 to square, measure())
        // Without a height of its own the box is as tall as the row.
        assertEquals(100 to square, measure(definite = false))
    }

    @Test
    fun `without the two declarations the pass stays out`() {
        for (type in listOf("ColumnHeight", "ColumnWrap")) {
            val box = columns
            assertNull(type, measure(box.copy(properties = box.properties.filter { it.type != type })))
        }
        // A child with text: its lines may not be cut.
        val box = columns
        assertNull(measure(box.copy(children = listOf(box.children!!.single().copy(_text = "line")))))
    }

    @Test
    fun `the layout asks this pass before every other one`() {
        // The measure body is a private composable, so its order is read from the source.
        val rel = "runtimes/compose/src/main/java/com/styleconverter/runtime/columns/MultiColumnApplier.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, rel).exists()) dir = dir.parentFile
        assertNotNull(dir)
        val source = File(dir, rel).readText()
        val own = source.indexOf("measureSingleRow(")
        assertTrue(own > 0 && own < source.indexOf("measureSpannerFlow("))
    }
}
