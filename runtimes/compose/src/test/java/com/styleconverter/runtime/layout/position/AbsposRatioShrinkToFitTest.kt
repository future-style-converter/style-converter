package com.styleconverter.runtime.layout.position

// Wave 56 (lane L11, U1-ratio) — the used size of an abspos box sized by its
// aspect-ratio. Documents: css-sizing/aspect-ratio/abspos-007, -008, -014 (and
// -021, which must not change) of the opening run, verbatim. Reference: a green
// 100×100 square in all of them.
//
// SEEN FAILING without the fix: with `AbsposRatioShrinkToFit.inject` returning
// its input, the three corpus tests find no Width; with the renderer call
// removed, the seam test fails.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.Content
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.Size
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AbsposRatioShrinkToFitTest {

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

    /** The renderer's two steps in order: ratio size, then stretch. */
    private fun used(c: IRComponent, cb: ContainingBlock): List<IRProperty> =
        AbsposInsetStretch.inject(AbsposRatioShrinkToFit.inject(c.properties, cb, c), cb, c._tag)

    private fun assertSquare100(out: List<IRProperty>) {
        assertEquals(100.0, px(out, "Width")!!, 0.0)
        assertEquals(100.0, px(out, "Height")!!, 0.0)
    }

    @Test
    fun `abspos-007 takes the width of its block child`() {
        assertSquare100(used(box(ABSPOS_007, "aspect-ratio__abspos-007__1__0-"), ContainingBlock(200f, 200f)))
    }

    @Test
    fun `abspos-008 is capped by its transferred max-height`() {
        // The containing block's width is not declared, hence unknown here.
        val out = used(box(ABSPOS_008, "aspect-ratio__abspos-008__1__0-"), ContainingBlock(null, 100f))
        assertSquare100(out)
        // The percentage is gone: the sizing chain would read it as 390px.
        assertEquals(100.0, px(out, "MaxHeight")!!, 0.0)
    }

    @Test
    fun `abspos-014 uses its contain-intrinsic-size, then the cap`() {
        assertSquare100(used(box(ABSPOS_014, "aspect-ratio__abspos-014__1__0-"), ContainingBlock(null, 100f)))
    }

    @Test
    fun `a stretched, sized, padded or textual box is returned untouched`() {
        fun same(c: IRComponent, p: List<IRProperty> = c.properties) = assertSame(
            p, AbsposRatioShrinkToFit.inject(p, ContainingBlock(200f, 200f), c))
        // abspos-021: both inline insets, so the stretch owns it (S4).
        same(box(ABSPOS_021, "aspect-ratio__abspos-021__1__0-"))
        val c = box(ABSPOS_007, "aspect-ratio__abspos-007__1__0-")
        val child = c.children!!.first().properties.first { it.type == "Width" }
        same(c, c.properties + child)                                   // declared width
        same(c, c.properties + child.copy(type = "PaddingLeft"))        // own band
        same(c, c.properties.filter { it.type != "AspectRatio" })       // no ratio
        same(c.copy(_text = "x"))                                       // text needs layout
        same(c.copy(children = null))                                   // an empty box stays empty
    }

    @Test
    fun `the arithmetic`() {
        fun r(ratio: Double, c: Content, minH: Double? = null, maxH: Double? = null,
              maxW: Double? = null, availableW: Double? = null, auto: Boolean = true): Size? =
            AbsposRatioShrinkToFit.resolve(ratio, c, availableW, null, maxW, minH, maxH, auto)
        // The automatic minimum height: tall content wins over the ratio …
        assertEquals(Size(100.0, 300.0), r(1.0, Content(100.0, 300.0)))
        // … up to max-height, and not at all once min-height is declared.
        assertEquals(Size(50.0, 200.0), r(0.25, Content(100.0, 300.0), maxH = 200.0))
        assertEquals(Size(100.0, 100.0), r(1.0, Content(100.0, 300.0), minH = 0.0, auto = false))
        // min-height through the ratio widens the box.
        assertEquals(Size(100.0, 50.0), r(2.0, Content(10.0, 0.0), minH = 50.0, auto = false))
        // An inline row answers only when the cap binds whatever its spaces add.
        val row = Content(200.0, 0.0, widthIsFloor = true)
        assertEquals(Size(100.0, 100.0), r(1.0, row, maxH = 100.0))
        assertNull(r(1.0, row))
        assertNull(r(1.0, row, maxH = 300.0))
        assertNull(r(1.0, row, maxH = 100.0, availableW = 80.0))
        assertNull(r(1.0, row, maxH = 100.0, maxW = 60.0))
    }

    @Test
    fun `the renderer sizes the ratio before the stretch`() {
        assertTrue(rendererSource.contains(".AbsposRatioShrinkToFit.inject(it, absposCb, component)"))
    }

    private companion object {
        /** wave56-open per-test IR, verbatim. */
        const val ABSPOS_007 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-007__0-059","name":"wpt__css-sizing__aspect-ratio__abspos-007__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-007__1-060","name":"wpt__css-sizing__aspect-ratio__abspos-007__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}}]},{"id":"aspect-ratio__abspos-007__1__0-061","name":"aspect-ratio__abspos-007__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-007__1-060"}},{"id":"aspect-ratio__abspos-007__1__0__0-062","name":"aspect-ratio__abspos-007__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"aspect-ratio__abspos-007__1__0-061"}}]}"""
        const val ABSPOS_008 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-008__0-063","name":"wpt__css-sizing__aspect-ratio__abspos-008__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-008__1-064","name":"wpt__css-sizing__aspect-ratio__abspos-008__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"aspect-ratio__abspos-008__1__0-065","name":"aspect-ratio__abspos-008__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"MaxHeight","data":{"type":"percentage","percentage":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-008__1-064"}},{"id":"aspect-ratio__abspos-008__1__0__0-066","name":"aspect-ratio__abspos-008__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__1-067","name":"aspect-ratio__abspos-008__1__0__1","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__2-068","name":"aspect-ratio__abspos-008__1__0__2","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__3-069","name":"aspect-ratio__abspos-008__1__0__3","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__4-070","name":"aspect-ratio__abspos-008__1__0__4","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__5-071","name":"aspect-ratio__abspos-008__1__0__5","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__6-072","name":"aspect-ratio__abspos-008__1__0__6","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__7-073","name":"aspect-ratio__abspos-008__1__0__7","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__8-074","name":"aspect-ratio__abspos-008__1__0__8","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__9-075","name":"aspect-ratio__abspos-008__1__0__9","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"}}]}"""
        const val ABSPOS_014 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-014__0-092","name":"wpt__css-sizing__aspect-ratio__abspos-014__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-014__1-093","name":"wpt__css-sizing__aspect-ratio__abspos-014__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"aspect-ratio__abspos-014__1__0-094","name":"aspect-ratio__abspos-014__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"MaxHeight","data":{"type":"percentage","percentage":100}},{"type":"MinHeight","data":{"type":"length","px":0}},{"type":"ContainIntrinsicSize","data":{"width":{"type":"length","px":500},"height":{"type":"length","px":500}}},{"type":"Contain","data":["SIZE"]},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-014__1-093"}}]}"""
        const val ABSPOS_021 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-021__0-117","name":"wpt__css-sizing__aspect-ratio__abspos-021__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-021__1-118","name":"wpt__css-sizing__aspect-ratio__abspos-021__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}}]},{"id":"aspect-ratio__abspos-021__1__0-119","name":"aspect-ratio__abspos-021__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"MaxHeight","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-021__1-118"}}]}"""
    }
}
