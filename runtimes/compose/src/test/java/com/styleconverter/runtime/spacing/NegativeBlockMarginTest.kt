package com.styleconverter.runtime.spacing

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 — a negative top or bottom margin takes room away from the box
 * ([NegativeBlockMargin], [MarginApplier.applyBlockPull]). Boxes verbatim from
 * the wave57-final per-test IR. Swift twin: NegativeBlockMarginRasterTests.
 */
class NegativeBlockMarginTest {

    /** Decode + slot-compose as the harness does; the first root. */
    private fun root(componentsJson: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).first()

    /** The pull [box] gets from the margins on its wire. */
    private fun pull(box: IRComponent): Modifier = MarginApplier.applyBlockPull(
        Modifier, MarginExtractor.extract(box.properties.map { it.type to it.data }))

    /** What [measure] saw: the height reported and the constraints handed on. */
    private class Outcome(val height: Int, val offered: Constraints)

    /** Run the real modifier over a box that wants [wanted] px of height. */
    private fun measure(pull: Modifier, wanted: Int, incoming: Constraints = Constraints()): Outcome {
        var offered = Constraints()
        val box = object : Measurable {
            override val parentData: Any? = null
            override fun measure(constraints: Constraints): Placeable {
                offered = constraints
                return object : Placeable() {
                    init { measuredSize = IntSize(100, wanted.coerceIn(constraints.minHeight, constraints.maxHeight)) }
                    override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
                    override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) = Unit
                }
            }
            override fun minIntrinsicWidth(height: Int) = 100
            override fun maxIntrinsicWidth(height: Int) = 100
            override fun minIntrinsicHeight(width: Int) = wanted
            override fun maxIntrinsicHeight(width: Int) = wanted
        }
        val node = (pull as ModifierNodeElement<*>).create() as LayoutModifierNode
        val result = with(node) { scope.measure(box, incoming) }
        return Outcome(result.height, offered)
    }

    private val scope = object : MeasureScope {
        override val density = 1f
        override val fontScale = 1f
        override val layoutDirection = LayoutDirection.Ltr
    }

    @Test
    fun `the underlay of unset-val-001 takes no room, so the next box covers it`() {
        val under = root(UNSET_VAL_001).children!!.first()
        assertEquals(0, measure(pull(under), 100).height)
    }

    @Test
    fun `the cell of s-11-1-1b-002 is 20 px high, so the table's clip takes the red strip`() {
        val box = root(CELL_002).children!!.first()
        // 25 px of black and 10 px of red border, less 15: what Chrome reports for the td.
        assertEquals(20, measure(pull(box), 35).height)
        // The row offers the 20 px it was told; the box still gets its 35.
        val inRow = measure(pull(box), 35, Constraints(maxHeight = 20))
        assertEquals(35, inRow.offered.maxHeight)
        assertEquals(20, inRow.height)
        // A parent that insists on a height insists on the margin box.
        val fixed = measure(pull(box), 35, Constraints(minHeight = 50, maxHeight = 50))
        assertEquals(65, fixed.offered.minHeight)
        assertEquals(50, fixed.height)
    }

    @Test
    fun `a box pulled by more than its height leaves none`() {
        assertEquals(0, NegativeBlockMargin.reportedHeight(10, -15, 0))
        assertEquals(5, NegativeBlockMargin.reportedHeight(20, -5, -10))
    }

    @Test
    fun `a box without a negative block margin keeps its chain`() {
        fun margin(json: String) = root("""{"id":"a","name":"a","properties":[$json]}""")
        assertSame(Modifier, pull(margin("""{"type":"MarginTop","data":{"px":15}}""")))
        assertSame(Modifier, pull(margin("""{"type":"MarginLeft","data":{"px":-15}}""")))
        // The collapse plan and the page's root stack replace the declared margin.
        val box = root(CELL_002).children!!.first()
        assertSame(Modifier, MarginApplier.applyBlockPull(
            Modifier, MarginExtractor.extract(box.properties.map { it.type to it.data }),
            collapsed = CollapsedMargin(0f, 0f)))
    }

    /**
     * Wave 58 review: `padding-bottom: 99999px; margin-bottom: -99999px` on a
     * 1080x2400 screen at density 3. MUST FAIL without the bound in `offered`:
     * Constraints throws "Can't represent a width of 1080 and height of 302397".
     */
    @Test
    fun `a huge negative margin is bounded to what Constraints can hold`() {
        val screen = Constraints(maxWidth = 1080, maxHeight = 2400)
        val offered = NegativeBlockMargin.offered(screen, topPx = 0, bottomPx = -299997)
        assertEquals(Constraints.Infinity, offered.maxHeight)
        assertEquals(1080, offered.maxWidth)
        // A demand grows the same way, and stays below the maximum.
        val exact = NegativeBlockMargin.offered(Constraints.fixed(1080, 2400), 0, -299997)
        assertEquals(262142, exact.minHeight)
        assertEquals(1080, exact.minWidth)
        // Beside a width that needs more bits the height gives way, the width does not.
        val wide = NegativeBlockMargin.offered(Constraints(maxWidth = 9000, maxHeight = 2400), 0, -299997)
        assertEquals(9000, wide.maxWidth)
        assertEquals(Constraints.Infinity, wide.maxHeight)
        // Two extreme margins do not wrap around Int.
        val both = NegativeBlockMargin.offered(screen, Int.MIN_VALUE, Int.MIN_VALUE)
        assertEquals(Constraints.Infinity, both.maxHeight)
        assertEquals(0, NegativeBlockMargin.reportedHeight(100, Int.MIN_VALUE, Int.MIN_VALUE))
        // The real modifier, as a parent with a bounded height runs it.
        val pull = NegativeBlockMargin.modifier(0.dp, (-299997).dp)
        assertEquals(3, measure(pull, 300000, screen).height)
        // The ordinary sums are what they were.
        assertEquals(Constraints(maxWidth = 250, minHeight = 35, maxHeight = 715),
            NegativeBlockMargin.offered(Constraints(maxWidth = 250, minHeight = 20, maxHeight = 700), -15, 0))
        assertEquals(Constraints(maxWidth = 250), NegativeBlockMargin.offered(Constraints(maxWidth = 250), -15, 0))
    }

    @Test
    fun `equal height columns keep their content height`() {
        val pull = NegativeBlockMargin.modifier(0.dp, (-299997).dp)
        assertEquals(100, measure(pull, 299997 + 100, Constraints(maxWidth = 1080, maxHeight = 2400)).height)
    }

    @Test
    fun `a long page loses only its margin`() {
        val pull = NegativeBlockMargin.modifier(0.dp, (-60).dp)
        assertEquals(399940, measure(pull, 400000, Constraints(maxWidth = 1080)).height)
    }

    @Test
    fun `the pull lies outside everything that draws the box`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/StyleApplier.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        val zoom = source.indexOf("result = ZoomApplier.applyZoom(")
        val pull = source.indexOf("MarginApplier.applyBlockPull(")
        assertTrue(zoom in 1 until pull && pull < source.indexOf("TransformApplier.applyTransforms("))
    }

    private companion object {
        /** css-cascade/unset-val-001: a red square, its green underlay, a transparent box. */
        val UNSET_VAL_001 = """
            {"id":"wpt__css-cascade__unset-val-001__1-188","name":"wpt__css-cascade__unset-val-001__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
            {"id":"unset-val-001__1__0-189","name":"unset-val-001__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":-100}}],"slot":{"parent":"wpt__css-cascade__unset-val-001__1-188"},"meta":{"role":"ws-after"}},
            {"id":"unset-val-001__1__1-190","name":"unset-val-001__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Color","data":{"original":"unset"}},{"type":"BackgroundColor","data":{"original":"unset"}},{"type":"FontSize","data":{"px":40,"original":{"type":"length","px":40}}},{"type":"TextAlign","data":"CENTER"}],"slot":{"parent":"wpt__css-cascade__unset-val-001__1-188"},"text":"XX"}
        """.trimIndent()
        val CELL_002 = """
            {"id":"css21-errata__s-11-1-1b-002__1__1__0-138","name":"css21-errata__s-11-1-1b-002__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"meta":{"sourceTag":"td"}},
            {"id":"css21-errata__s-11-1-1b-002__1__1__0__0-139","name":"css21-errata__s-11-1-1b-002__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":25}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-15}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-002__1__1__0-138"}}
        """.trimIndent()
    }
}
