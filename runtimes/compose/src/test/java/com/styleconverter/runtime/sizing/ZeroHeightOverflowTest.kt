package com.styleconverter.runtime.sizing

// Wave 56 (lane L11, U5-definite-height) — the content of a 0px-high block
// overflows instead of being clamped to nothing. One corpus document: css-view-
// transitions/empty-render-target-capture (the carrier). The float, spanner,
// multicol and flex cases are synthetic variants of it.
// Reference: a green 100×100 square; Android painted nothing (0.9565).
//
// SEEN FAILING without the fix: with `applies` returning false the first test
// fails; with `contentConstraints` returning its input the measuring test
// reports a 0px child; with the renderer call removed the seam test fails.

import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeroHeightOverflowTest {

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

    private val container by lazy { box(EMPTY_TARGET, "wpt__css-view-transitions__empty-render-target-capture__1-") }
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun applies(p: List<IRProperty>, c: IRComponent = container, multicol: Boolean = false) =
        ZeroHeightOverflow.applies(p, c, multicol)
    /** The container's only child with [extra] declarations. */
    private fun withChild(vararg extra: IRProperty) = container.copy(
        children = container.children!!.map { it.copy(properties = it.properties + extra) })

    @Test
    fun `the 0 by 0 block of the corpus document needs the rule`() {
        assertTrue(applies(container.properties))
    }

    @Test
    fun `the child is measured at its own 100px`() {
        // What `height(0.dp)` hands down, then what `height(100.dp)` makes of
        // it: the coercion that lost the child, and the same step after the fix.
        val clamped = Constraints(0, 390, 0, 0)
        assertEquals(0, 100.coerceIn(clamped.minHeight, clamped.maxHeight))
        val free = ZeroHeightOverflow.contentConstraints(clamped)
        assertEquals(100, 100.coerceIn(free.minHeight, free.maxHeight))
        // The inline axis is not touched, nor is a box with room.
        assertEquals(390, free.maxWidth)
        val roomy = Constraints(0, 390, 0, 50)
        assertEquals(roomy, ZeroHeightOverflow.contentConstraints(roomy))
    }

    @Test
    fun `every other box keeps its clamp`() {
        val p = container.properties
        assertFalse("50px high", applies(p + prop("Height", """{"type":"length","px":50}""")))
        assertFalse("clips", applies(p + prop("OverflowY", "\"HIDDEN\"")))
        assertFalse("flex", applies(p + prop("Display", "\"FLEX\"")))
        assertFalse("multicol", applies(p + prop("ColumnCount", """{"type":"count","value":2}""")))
        assertFalse("inside a multicol", applies(p, multicol = true))
        assertFalse("float", applies(p, withChild(prop("Float", "\"LEFT\""))))
        assertFalse("spanner", applies(p, withChild(prop("ColumnSpan", "\"ALL\""))))
        assertFalse("auto child", applies(p, withChild(prop("Height", "\"auto\""))))
        assertFalse("no children", applies(p, container.copy(children = null)))
    }

    /** Wave 56 (R1): wave56-probe's css-pseudo/first-letter-list-item-dynamic-001,
     *  the div around the floated "X". Seen failing without the text rule. */
    @Test
    fun `a 0px box that holds only text needs the rule`() {
        val x = box(DYNAMIC_X, "x1__1-")
        assertTrue(applies(x.properties, x))
        assertFalse("20px high", applies(x.properties + prop("Height", """{"type":"length","px":20}"""), x))
        assertFalse("clips", applies(x.properties + prop("OverflowY", "\"HIDDEN\""), x))
        assertFalse("vertical", applies(x.properties + prop("WritingMode", "\"VERTICAL_RL\""), x))
        assertFalse("inside a multicol", applies(x.properties, x, multicol = true))
        // Its empty fixed sibling has nothing to show.
        val empty = box(DYNAMIC_X, "x1__0-")
        assertFalse("no text", applies(empty.properties, empty))
    }

    /** Wave 58 (L9 U4): css-anchor-position/anchor-function-chain-pseudo-elements, a
     *  500 by 0 box in flow whose `::after` was mounted as its only child. */
    @Test
    fun `a 0px box in flow that holds only placed boxes needs the rule`() {
        val square = """{"position":"absolute","left":"0px","top":"0px","width":"50px","height":"50px",
            "content":"\"\"","background-color":"#cce7cc"}"""
        fun host(position: String, decls: String) = SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"h","name":"h","properties":[
                {"type":"Position","data":"$position"},{"type":"Width","data":{"type":"length","px":500}},
                {"type":"Height","data":{"type":"length","px":0}},{"type":"Display","data":"BLOCK"}],
                "pseudos":{"after":{"properties":$decls}}}]}"""))[0]
        host("STATIC", square).let { assertTrue(applies(it.properties, it)) }
        // A positioned box measures its own absolute boxes without a limit.
        host("RELATIVE", square).let { assertFalse(applies(it.properties, it)) }
        // At its static place the box is still laid out in the flow.
        host("STATIC", square.replace("\"left\":\"0px\",", "")).let { assertFalse(applies(it.properties, it)) }
    }

    @Test
    fun `the renderer chains it innermost, in capture mode only`() {
        assertTrue(rendererSource.contains(
            "sizedModifier.then(if (zeroHeightOverflow) Modifier.zeroHeightOverflow() else Modifier)"))
        assertTrue(rendererSource.contains("val zeroHeightOverflow = LocalWptCaptureMode.current &&"))
    }

    private companion object {
        /** wave56-probe per-test IR, the list item; names shortened, 0px borders and paddings left out. */
        const val DYNAMIC_X = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r1-147","name":"r1","properties":[{"type":"Display","data":"LIST_ITEM"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"}]},{"id":"x1__0-148","name":"x1__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Top","data":{"px":52}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"r1-147"}},{"id":"x1__1-149","name":"x1__1","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"r1-147"},"text":"X"}]}"""

        /** wave56-open per-test IR, verbatim. */
        const val EMPTY_TARGET = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-view-transitions__empty-render-target-capture__0-186","name":"wpt__css-view-transitions__empty-render-target-capture__0","properties":[{"type":"ViewTransitionName","data":{"type":"none"}}],"meta":{"role":"body-root"}},{"id":"wpt__css-view-transitions__empty-render-target-capture__1-187","name":"wpt__css-view-transitions__empty-render-target-capture__1","properties":[{"type":"ViewTransitionName","data":{"type":"named","name":"container"}},{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},{"id":"empty-render-target-capture__0__0-188","name":"empty-render-target-capture__0__0","properties":[{"type":"ViewTransitionName","data":{"type":"named","name":"child"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"WillChange","data":[{"type":"property-name","name":"opacity"}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-view-transitions__empty-render-target-capture__1-187"}}]}"""
    }
}
