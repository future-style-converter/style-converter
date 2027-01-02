package com.styleconverter.runtime.layout.position

// Wave 56 (lane L11, U3-table-insets) — an abspos table with zero insets and
// auto margins keeps its content size and is centred. Documents:
// css-position/position-absolute-center-006 and -007 of the opening run,
// verbatim. Reference: a green 100×100 square, both files.
//
// SEEN FAILING without the fix: with `AbsposTableFitContent.inject` returning
// its input, the centring tests report the stretched 200px size and inset 0;
// with the renderer call removed, the seam test fails. The declared-auto test
// reports 200px when `inject` only appends and keeps the `auto` entry.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.table.OwnCell
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AbsposTableFitContentTest {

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

    /** Last declared px of one property. */
    private fun px(p: List<IRProperty>, type: String): Double? =
        (p.lastOrNull { it.type == type }?.let { extractLength(it.data) } as? LengthValue.Exact)?.px

    /** The renderer's three steps in order: content size, stretch, margins. */
    private fun used(c: IRComponent, cb: ContainingBlock): List<IRProperty> =
        AbsposAutoMargin.inject(
            AbsposInsetStretch.inject(AbsposTableFitContent.inject(c.properties, c), cb, c._tag), cb)

    @Test
    fun `center-007 is 100px high and centred on the block axis`() {
        val out = used(box(CENTER_007, "position-absolute-center-007__1__0-"), ContainingBlock(100f, 200f))
        assertEquals(100.0, px(out, "Height")!!, 0.0)
        assertEquals(50.0, px(out, "Top")!!, 0.0)
        // The declared width is not touched.
        assertEquals(100.0, px(out, "Width")!!, 0.0)
    }

    @Test
    fun `center-006 is 100px wide and centred on the inline axis`() {
        val out = used(box(CENTER_006, "position-absolute-center-006__1__0-"), ContainingBlock(200f, 100f))
        assertEquals(100.0, px(out, "Width")!!, 0.0)
        assertEquals(50.0, px(out, "Left")!!, 0.0)
        assertEquals(100.0, px(out, "Height")!!, 0.0)
    }

    @Test
    fun `a declared auto size does not bring the stretch back`() {
        // The wire writes a declared `width: auto` as the string "auto". No
        // corpus table has one; center-006 with a leading one stands in.
        val c = box(CENTER_006, "position-absolute-center-006__1__0-")
        val auto = IRProperty("Width", JsonPrimitive("auto"))
        val out = used(c.copy(properties = listOf(auto) + c.properties), ContainingBlock(200f, 100f))
        assertEquals(100.0, px(out, "Width")!!, 0.0)
        assertEquals(50.0, px(out, "Left")!!, 0.0)
    }

    @Test
    fun `everything outside the rule is returned untouched`() {
        val c = box(CENTER_007, "position-absolute-center-007__1__0-")
        fun same(p: List<IRProperty>, x: IRComponent = c) =
            assertSame(p, AbsposTableFitContent.inject(p, x))
        // Not a table: the stretch is the right answer.
        same(c.properties.filter { it.type != "Display" })
        // No auto margins: rule S5 keeps absolute-tables-008…016.
        same(c.properties.filter { !it.type.startsWith("Margin") })
        // One inset only: nothing stretches.
        same(c.properties.filter { it.type != "Bottom" })
        // A real <table> has UA spacing the wire does not carry.
        same(c.properties, c.copy(_tag = "table"))
        // Text and unsized children need layout.
        same(c.properties, c.copy(_text = "x"))
        same(c.properties, c.copy(children = OwnCell.written(c).map { k ->
            k.copy(properties = k.properties.filter { it.type != "Height" }) }))
    }

    @Test
    fun `the renderer writes the content size before the stretch`() {
        assertTrue(rendererSource.contains(".inject(pctResolved, component),"))
    }

    private companion object {
        /** wave56-open per-test IR, verbatim. */
        const val CENTER_006 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-006__0-063","name":"wpt__css-position__position-absolute-center-006__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-position__position-absolute-center-006__1-064","name":"wpt__css-position__position-absolute-center-006__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginLeft","data":{"px":-50}}]},{"id":"position-absolute-center-006__1__0-065","name":"position-absolute-center-006__1__0","properties":[{"type":"Display","data":"TABLE"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Appearance","data":{"type":"none"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"Left","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"MarginTop","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"MarginLeft","data":"auto"},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-006__1-064"}},{"id":"position-absolute-center-006__1__0__0-066","name":"position-absolute-center-006__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"position-absolute-center-006__1__0-065"}}]}"""
        const val CENTER_007 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-007__0-067","name":"wpt__css-position__position-absolute-center-007__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-position__position-absolute-center-007__1-068","name":"wpt__css-position__position-absolute-center-007__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":200}},{"type":"MarginTop","data":{"px":-50}}]},{"id":"position-absolute-center-007__1__0-069","name":"position-absolute-center-007__1__0","properties":[{"type":"Display","data":"TABLE"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Appearance","data":{"type":"none"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"Top","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"MarginTop","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-007__1-068"}},{"id":"position-absolute-center-007__1__0__0-070","name":"position-absolute-center-007__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"position-absolute-center-007__1__0-069"}}]}"""
    }
}
