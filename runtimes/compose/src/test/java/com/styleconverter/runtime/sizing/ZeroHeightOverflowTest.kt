package com.styleconverter.runtime.sizing

// Wave 56 (lane L11, U5-definite-height), wave 58 (L2 U1, U3, U9) — content higher
// than its block overflows instead of being clamped. The spanner, multicol and
// flex cases are synthetic variants of empty-render-target-capture.
// Reference: a green 100×100 square; Android painted nothing (0.9565).
//
// SEEN FAILING without the fix: with `applies` returning false the first test
// fails; with `contentConstraints` returning its input the measuring test
// reports a 0px child; with the renderer call removed the seam test fails.

import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.CorpusTree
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
        // The inline axis is not touched.
        assertEquals(390, free.maxWidth)
    }

    @Test
    fun `every other box keeps its clamp`() {
        val p = container.properties
        assertFalse("as high as its content", applies(p + prop("Height", """{"type":"length","px":100}""")))
        assertFalse("scrolls", applies(p + prop("OverflowY", "\"SCROLL\"")))
        assertFalse("flex", applies(p + prop("Display", "\"FLEX\"")))
        assertFalse("multicol", applies(p + prop("ColumnCount", """{"type":"count","value":2}""")))
        assertFalse("inside a multicol", applies(p, multicol = true))
        assertFalse("vertical", applies(p + prop("WritingMode", "\"VERTICAL_RL\"")))
        assertFalse("percentage", applies(p, withChild(prop("Height", """{"type":"percentage","value":50}"""))))
        assertFalse("spanner", applies(p, withChild(prop("ColumnSpan", "\"ALL\""))))
        assertFalse("auto child", applies(p, withChild(prop("Height", "\"auto\""))))
        assertFalse("no children", applies(p, container.copy(children = null)))
    }

    /** Wave 58 (L2 U1). Seen failing with the rule for a lone absolute child removed. */
    @Test
    fun `a 0px block shows its positioned after box`() {
        val host = box(CHAIN, "an__1__0-")
        assertEquals(listOf("ABSOLUTE"), host.children!!.map { c ->
            c.properties.first { it.type == "Position" }.data.toString().trim('"') })
        assertTrue(applies(host.properties, host))
        // Two of them would be stacked; a positioned host has its own slots.
        assertFalse(applies(host.properties, host.copy(children = host.children!! + host.children!!)))
        assertFalse(applies(host.properties + prop("Position", "\"ABSOLUTE\""), host))
    }

    /** Wave 58 (L2 U3). Seen failing with the old limit to 0px boxes. */
    @Test
    fun `a block lower than its content keeps the content whole`() {
        // 100px of content box and 10px of borders in 100px.
        val bordered = box(OVERFLOW, "ov__0-")
        assertEquals(110.0, ContentHeightFloor.of(bordered.properties, bordered.children!!)!!, 0.0)
        assertTrue(applies(bordered.properties, bordered))
        assertFalse("scrolls", applies(bordered.properties + prop("OverflowY", "\"SCROLL\""), bordered))
        assertFalse("inside a multicol", applies(bordered.properties, bordered, multicol = true))
        // A 50px float in 10px; the box around both has no height to overflow.
        val floated = box(FLOATED, "fl__3__0__0-")
        assertTrue(applies(floated.properties, floated))
        val around = box(FLOATED, "fl__3__0-")
        assertFalse(applies(around.properties, around))
        // An absolute box that counts from the bottom needs the limit.
        val bottom = IRComponent(id = "b", name = "b", properties = listOf(
            prop("Position", "\"ABSOLUTE\""), prop("Bottom", """{"px":0}""")))
        assertFalse(applies(bordered.properties, bordered.copy(children = bordered.children!! + bottom)))
    }

    /** Wave 58 (L40 U2): css-lists/change-list-style-type-002, `<li><div><p>text` with
     *  16px above and below the <p>, all three boxes 20px high. Must fail with `of` in place of `withMargins`. */
    @Test
    fun `a margin does not take the height of the box it stands on`() {
        val item = CorpusTree.parents("css-lists", "change-list-style-type-002") {
            it.children!!.singleOrNull()?.children?.size == 1 }.single()
        val div = item.children!!.single()
        assertTrue(applies(div.properties, div))
        // 20px of text and no margin fit in 20px.
        val flat = div.copy(children = div.children!!.map { p ->
            p.copy(properties = p.properties.filterNot { it.type.startsWith("Margin") }) })
        assertFalse(applies(flat.properties, flat))
        // Neighbours share the larger margin, floats and rows have none.
        val two = div.children!! + div.children!!
        assertEquals(48.0, ContentHeightFloor.marginsPx(two), 0.0)
    }

    /** Wave 58 (L2 U9). Must fail when CLIP and HIDDEN are refused. */
    @Test
    fun `a clipping box does not shorten a child that is moved up`() {
        // 100px, moved up by 20px, in 50px: it covers the whole box.
        val clip = box(CLIPPED, "c2__0-")
        assertTrue(applies(clip.properties, clip))
        assertTrue(applies(clip.properties.filter { it.type != "OverflowX" && it.type != "OverflowY" } +
            prop("OverflowX", "\"HIDDEN\"") + prop("OverflowY", "\"HIDDEN\""), clip))
        assertFalse(applies(clip.properties + prop("OverflowY", "\"AUTO\""), clip))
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
            "sizedModifier.then(if (zeroHeightOverflow || stackedShares.overflows) Modifier.zeroHeightOverflow() else Modifier)"))
        assertTrue(rendererSource.contains("val zeroHeightOverflow = LocalWptCaptureMode.current &&"))
    }

    private companion object {
        // wave57-final per-test IR of the four pages, only the properties read here, names shortened.
        const val CHAIN = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"an__1-529","name":"an__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":500}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}]},{"id":"an__1__0-530","name":"an__1__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":500}},{"type":"Height","data":{"type":"length","px":0}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"an__1-529"},"meta":{"role":"ws-after"},"pseudos":{"after":{"properties":{"position":"absolute","left":"0px","anchor-name":"--box","width":"50px","height":"50px","content":"\"\"","background-color":"#cce7cc","top":"0px"}},"before":{"properties":{"background-color":"#cce7cc"}}}}]}"""
        const val CLIPPED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"c2__0-004","name":"c2__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"OverflowX","data":"CLIP"},{"type":"OverflowY","data":"CLIP"}],"meta":{"role":"ws-after"}},{"id":"c2__0__0-005","name":"c2__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":-20}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"c2__0-004"}}]}"""
        const val OVERFLOW = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"ov__0-229","name":"ov__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"meta":{"role":"ws-after"}},{"id":"ov__0__0-230","name":"ov__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Position","data":"RELATIVE"},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"ov__0-229"}}]}"""
        const val FLOATED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__fl__3-201","name":"fl__3","properties":[],"meta":{"sourceTag":"span"}},{"id":"fl__3__0-202","name":"fl__3__0","properties":[{"type":"Clear","data":"BOTH"}],"slot":{"parent":"wpt__css2__fl__3-201"}},{"id":"fl__3__0__0-203","name":"fl__3__0__0","properties":[{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"fl__3__0-202"}},{"id":"fl__3__0__0__0-204","name":"fl__3__0__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"fl__3__0__0-203"}}]}"""

        /** wave56-probe per-test IR, the list item; names shortened, 0px borders and paddings left out. */
        const val DYNAMIC_X = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r1-147","name":"r1","properties":[{"type":"Display","data":"LIST_ITEM"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"}]},{"id":"x1__0-148","name":"x1__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Top","data":{"px":52}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"r1-147"}},{"id":"x1__1-149","name":"x1__1","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"r1-147"},"text":"X"}]}"""

        /** wave56-open per-test IR, verbatim. */
        const val EMPTY_TARGET = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-view-transitions__empty-render-target-capture__0-186","name":"wpt__css-view-transitions__empty-render-target-capture__0","properties":[{"type":"ViewTransitionName","data":{"type":"none"}}],"meta":{"role":"body-root"}},{"id":"wpt__css-view-transitions__empty-render-target-capture__1-187","name":"wpt__css-view-transitions__empty-render-target-capture__1","properties":[{"type":"ViewTransitionName","data":{"type":"named","name":"container"}},{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},{"id":"empty-render-target-capture__0__0-188","name":"empty-render-target-capture__0__0","properties":[{"type":"ViewTransitionName","data":{"type":"named","name":"child"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"WillChange","data":[{"type":"property-name","name":"opacity"}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-view-transitions__empty-render-target-capture__1-187"}}]}"""
    }
}
