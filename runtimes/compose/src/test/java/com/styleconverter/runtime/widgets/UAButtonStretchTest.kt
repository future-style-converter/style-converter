package com.styleconverter.runtime.widgets

// Wave 56 (lane L11, U4-button-fill) — a button stretched between its insets
// is painted at the stretched size. Document: css-position/position-absolute-
// semi-replaced-stretch-button of the opening run, verbatim. Reference: a
// 144×94 button (columns 27–170, rows 27–120), label ink from column 81,
// baseline 52px below the top of the box.
//
// SEEN FAILING without the fix: with `usedBox` returning null the corpus test
// fails; with the renderer call removed, the seam test fails.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.layout.position.AbsposInsetStretch
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UAButtonStretchTest {

    /** ComponentRenderer.kt, found by walking up from the JVM working dir. */
    private val rendererSource: String by lazy {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/" +
            "core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "repo root not found" }, anchor).readText()
    }

    /** The composed tree of one document, and a box of it by id prefix. */
    private fun box(json: String, idPrefix: String): IRComponent {
        fun walk(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap { walk(it) }
        return SlotComposer.compose(IRDocumentDecoder.decode(json)).flatMap { walk(it) }
            .first { it.id.startsWith(idPrefix) }
    }

    private val button by lazy { box(STRETCH_BUTTON, "position-absolute-semi-replaced-stretch-button__0__0-") }
    /** As the renderer has it at the mount hook: the 150×100 padding box minus
     *  the 3px insets, appended by the stretch. */
    private val stretched by lazy {
        AbsposInsetStretch.inject(button.properties, ContainingBlock(150f, 100f), button._tag)
    }
    private val spec by lazy { requireNotNull(UAWidgetsResolve.resolve(button)) }
    private val measure: (String) -> Float = { UAControlFontMetrics.advance(it, UAWidgetsGeometry.FONT) }

    @Test
    fun `the button fills its 144 by 94 box with a centred label`() {
        val (w, h) = requireNotNull(UAButtonStretch.usedBox(spec, stretched))
        assertEquals(144f to 94f, w to h)
        val ops = UAButtonStretch.plan(spec, w, h, measure)
        val fill = ops[0] as UAWidgetOp.FillRRect
        assertEquals(144f to 94f, fill.w to fill.h)
        val label = ops[2] as UAWidgetOp.Label
        assertEquals("button", label.text)
        assertEquals((144f - measure("button")) / 2f, label.x, 0.001f)
        assertEquals(52f, label.baseline, 0f)
    }

    @Test
    fun `at the natural height the baseline is the pinned one`() {
        assertEquals(UAWidgetsGeometry.LABEL_BASELINE_Y, UAButtonStretch.labelBaseline(21f), 0f)
    }

    @Test
    fun `every other control keeps its natural size`() {
        fun none(p: List<IRProperty>, s: UAWidgetsGeometry.Spec = spec) =
            assertNull(UAButtonStretch.usedBox(s, p))
        none(button.properties)                                  // auto: nothing stretched it
        none(stretched.filter { it.type != "Bottom" })           // one inset missing
        none(stretched.filter { it.type != "Position" })         // in flow
        none(stretched + IRProperty("PaddingLeft", stretched.first { it.type == "Left" }.data))
        // Wave 57: a text field stretches now (UAControlStretchTest); a checkbox does not.
        none(stretched, spec.copy(kind = UAWidgetsGeometry.Kind.CHECKBOX))
    }

    @Test
    fun `the renderer paints the used box`() {
        assertTrue(rendererSource.contains(".usedBox(spec, component.properties)?.let { box ->"))
    }

    private companion object {
        /** wave56-open per-test IR, verbatim. */
        const val STRETCH_BUTTON = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-semi-replaced-stretch-button__0-135","name":"wpt__css-position__position-absolute-semi-replaced-stretch-button__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":3}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"MarginTop","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginLeft","data":{"px":5}}]},{"id":"position-absolute-semi-replaced-stretch-button__0__0-136","name":"position-absolute-semi-replaced-stretch-button__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Top","data":{"px":3}},{"type":"Right","data":{"px":3}},{"type":"Bottom","data":{"px":3}},{"type":"Left","data":{"px":3}},{"type":"OutlineWidth","data":{"type":"length","px":2}},{"type":"OutlineStyle","data":"SOLID"},{"type":"OutlineColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"Width","data":"auto"},{"type":"Height","data":"auto"}],"slot":{"parent":"wpt__css-position__position-absolute-semi-replaced-stretch-button__0-135"},"text":"button","meta":{"sourceTag":"button"}}]}"""
    }
}
