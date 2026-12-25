package com.styleconverter.runtime.layout

// Wave 56 (lane L15, U4) — a lone empty inline-block stands on a line box.
// The document is the first block of selectors/has-style-sharing-001's
// per-test IR from the wave-56 opening run, verbatim: a green 1em-padded
// <div> around a 1em x 1em inline-block <span>.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoleInlineBlockStrutTest {

    /** Decode + compose a captured v2 document through the production path; its first root. */
    private fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** One property from its wire JSON. */
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** ComponentRenderer.kt, found by walking up to the repo root (the SeamReachabilityTest idiom:
     *  a @Composable seam cannot execute in this module's plain JVM tests). */
    private fun rendererSource(): String {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, anchor).readText()
    }

    @Test
    fun `the 16px box makes a 20px line`() {
        val spec = SoleInlineBlockStrut.spec(root(DOC))!!
        assertEquals(listOf(InlineAtomFlow.Segment(listOf(0), isRun = true)), SoleInlineBlockStrut.segments(root(DOC)))
        // The packer the renderer's InlineFlowLayout calls, with 1em = 16px measured.
        val line = InlineAtomFlow.layout(
            widths = listOf(16.0), heights = listOf(16.0), descents = listOf(spec.descentPx),
            marginStarts = listOf(0.0), marginEnds = listOf(0.0), availableWidth = 294.0, gapPx = 4.0,
            strutAscentPx = UAWidgetIntrinsics.STRUT_ASCENT_PX, strutDescentPx = UAWidgetIntrinsics.STRUT_DESCENT_PX,
        )
        // 16 ascent + 4 descent: the reference's green box is 16 + 20 + 16 = 52px (rows 32..84).
        assertEquals(20.0, line.height, 0.0)
        // The box stands on the baseline, so it stays at the top of its line.
        assertEquals(0.0, line.y[0], 0.0)
    }

    @Test
    fun `parents and children outside the gate keep the block loop`() {
        val div = root(DOC)
        fun plus(vararg p: IRProperty) = SoleInlineBlockStrut.spec(div.copy(properties = div.properties + p))
        fun child(vararg p: IRProperty) = SoleInlineBlockStrut.spec(
            div.copy(children = div.children!!.map { it.copy(properties = it.properties + p) }))
        assertNotNull(plus())
        // No paint, a declared height, other line metrics, or no line at all (flex).
        assertNull(SoleInlineBlockStrut.spec(div.copy(properties = div.properties.filter { it.type != "BackgroundColor" })))
        assertNull(plus(prop("Height", """{"type":"length","px":100}""")))
        assertNull(plus(prop("LineHeight", """{"multiplier":1,"original":{"type":"number","value":1}}""")))
        assertNull(plus(prop("FontSize", """{"px":25,"original":{"type":"length","px":25}}""")))
        assertNull(plus(prop("Display", "\"FLEX\"")))
        // The child leaves the baseline, the flow, or brings its own line.
        assertNull(child(prop("VerticalAlign", """{"type":"keyword","value":"TOP"}""")))
        assertNull(child(prop("Position", "\"ABSOLUTE\"")))
        assertNull(SoleInlineBlockStrut.spec(div.copy(children = div.children!!.map { it.copy(_text = "x") })))
        // Two boxes are InlineBlockAtom's case, not this one.
        assertNull(SoleInlineBlockStrut.spec(div.copy(children = div.children!! + div.children!!)))
    }

    @Test
    fun `the block loop consults the gate for the run and for its geometry`() {
        val source = rendererSource()
        assertTrue(source.contains("?: com.styleconverter.runtime.layout.SoleInlineBlockStrut.segments(component)"))
        assertTrue(source.contains("?: com.styleconverter.runtime.layout.SoleInlineBlockStrut.spec(component)"))
    }

    private companion object {
        val DOC = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__selectors__has-style-sharing-001__0-159","name":"wpt__selectors__has-style-sharing-001__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"PaddingTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}}],"meta":{"role":"ws-after"}},
{"id":"has-style-sharing-001__0__0-160","name":"has-style-sharing-001__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.7529411764705882,"b":0.796078431372549},"original":"pink"}}],"slot":{"parent":"wpt__selectors__has-style-sharing-001__0-159"},"meta":{"sourceTag":"span"}}]}
""".trim()
    }
}
