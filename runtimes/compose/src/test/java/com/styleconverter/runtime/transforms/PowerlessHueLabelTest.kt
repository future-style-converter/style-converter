package com.styleconverter.runtime.transforms

// Wave 56 (lane L10, U3) — the label beside each box of css-images/gradient/
// gradient-powerless-hue-{hsl,hwb,lch,oklch}. Three separate faults put it
// inside the box and the boxes 72 px apart; each has its own test here.
// Property lists are verbatim from the converted hsl document (`__1`, its
// `__1__0` row and that row's label), minus the gradient.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.layout.position.EndInsetAnchor
import com.styleconverter.runtime.layout.position.FlexRowEndInset
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerlessHueLabelTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun px(type: String, n: Int) = p(type, """{"px":$n}""")

    private val label = listOf(
        p("Position", "\"ABSOLUTE\""),
        px("Right", -10),
        p("Transform", """{"type":"functions","list":[{"fn":"translateX","x":{"original":{"v":100,"u":"PERCENT"}}}]}"""),
    )
    private val row = listOf(
        p("Display", "\"FLEX\""), p("AlignItems", "\"CENTER\""),
        p("Width", """{"type":"length","px":200}"""), p("Height", """{"type":"length","px":50}"""),
        p("Position", "\"RELATIVE\""),
    ) + listOf("Top", "Right", "Bottom", "Left").flatMap {
        listOf(px("Border${it}Width", 1), p("Border${it}Style", "\"SOLID\""), px("Margin$it", 10))
    }

    private fun functions(props: List<IRProperty>) =
        TransformExtractor.extractTransformConfig(props.map { it.type to it.data })

    // ── 1. translateX(100%) ──

    @Test fun `a list percentage becomes a fraction of the own box`() {
        val fn = functions(label).functions.single() as TransformFunction.Translate
        assertEquals(1f, fn.xFraction, 0f)
        assertEquals(0f, fn.x.value, 0f)
        // On the 4x4 route a 40-wide label moves 40 device px.
        assertEquals(40f, TransformMatrixComposer.functionMatrix(fn, 1f, 40f, 20f).at(0, 3), 0f)
    }

    @Test fun `the ordered route keeps the fraction`() {
        val steps = TransformListComposer.stepsFor(functions(listOf(p("Transform",
            """{"type":"functions","list":[{"fn":"translateX","x":{"original":{"v":100,"u":"PERCENT"}}},{"fn":"rotate","a":{"deg":45}}]}"""))))!!
        assertEquals(TransformListComposer.Step.Translate(0f, 0f, 1f, 0f), steps.first())
    }

    @Test fun `the graphicsLayer and canvas routes read the fraction`() {
        // Both live inside draw/layer lambdas no JVM test can run.
        val src = File("src/main/java/com/styleconverter/runtime/transforms/TransformApplier.kt").readText()
        assertTrue(src.contains("totalTranslationX += fn.x.toPx() + fn.xFraction * size.width"))
        assertTrue(src.contains("translateX * density + translateXFraction * size.width"))
    }

    @Test fun `a percentage counts under backdrop-filter too`() {
        // filter-effects/backdrop-filter-image-size-filter-size-mismatch. Held at 0 until wave 59, because the blur
        // then read the frame beside the page; the backdrop ends at the page now (BackdropSampleGeometry).
        val moved = functions(listOf(
            p("BackdropFilter", """[{"fn":"blur","r":{"px":10}}]"""),
            p("Transform", """{"type":"functions","list":[{"fn":"translate","x":{"original":{"v":-25,"u":"PERCENT"}},"y":{"px":0}}]}"""),
        )).functions.single() as TransformFunction.Translate
        assertEquals(-0.25f, moved.xFraction, 0f)
    }

    // ── 2. right: -10px in a flex row ──

    private fun edge(
        container: List<IRProperty> = row, child: List<IRProperty> = label, width: Double? = 200.0,
        only: Boolean = true, ltr: Boolean = true, justify: Boolean = false,
    ) = FlexRowEndInset.endEdgePx(container, child, width, only, ltr, justify)

    @Test fun `the label's end edge is put on the row's end edge`() {
        assertEquals(200f, edge()!!, 0f)
        // A 40-wide label: placed at 160, then −(−10) and +100% → 210.
        assertEquals(160, EndInsetAnchor.placePx(edge(), 40))
    }

    @Test fun `every row whose end edge is not exactly known keeps the start anchor`() {
        assertNull(edge(width = null))
        assertNull(edge(only = false))
        assertNull(edge(ltr = false))
        assertNull(edge(justify = true))
        assertNull(edge(container = row + px("PaddingLeft", 5)))
        assertNull(edge(container = row + p("BoxSizing", "\"BORDER_BOX\"")))
        // `left` wins over `right` (flexbox-abspos-child-002 has both).
        assertNull(edge(child = label + px("Left", 0)))
    }

    @Test fun `the Row loop hands the edge to the static measure`() {
        val src = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
            .readText().replace(Regex("\\s+"), " ")
        assertTrue(src.contains("endEdgeXDp = com.styleconverter.runtime.layout.position.FlexRowEndInset.endEdgePx("))
        assertTrue(src.contains(".placePx(endEdgeXDp?.let { it * density }, placeable.width)"))
    }

    // ── 3. the 10px margins between the rows ──

    private fun li(id: String, props: List<IRProperty>) = IRComponent(
        id = id, name = id, properties = props, _tag = "li",
        children = listOf(IRComponent(id = "$id-t", name = "t", properties = label, _text = "rgba()")),
    )
    private fun ol(vararg items: IRComponent) =
        IRComponent(id = "ol", name = "ol", properties = emptyList(), children = items.toList(), _tag = "ol")

    @Test fun `rows of a list without markers collapse their margins`() {
        val plan = ComponentRenderer.blockCollapsePlanFor(ol(li("a", row), li("b", row)), uaBlockMargins = true).plan!!
        // 52px border box + ONE 10px gap = the 62px pitch of the reference.
        assertEquals(0f, plan.perChild[0].topPx, 0f)
        assertEquals(10f, plan.perChild[0].bottomPx + plan.perChild[1].topPx, 0f)
    }

    @Test fun `one item with a marker keeps the list's bail`() {
        val marked = li("b", row.filterNot { it.type == "Display" })
        assertNull(ComponentRenderer.blockCollapsePlanFor(ol(li("a", row), marked), uaBlockMargins = true).plan)
    }
}
