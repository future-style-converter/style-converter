package com.styleconverter.runtime.spacing

// Wave 56, lane L12 (U1) — the two margins of an EMPTY block collapse with each
// other (EmptyBlockMargins), and containment closes the hoist gates (G6).
// Twin: swiftui EmptyBlockMarginsTests.swift. Real wire: the opening run's IR of
// css-contain/contain-content-002 and css-text-decor/
// text-decoration-propagation-04, names shortened, nothing else changed.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmptyBlockMarginsTest {

    /** The composed roots of one IR document. */
    private fun roots(json: String): List<IRComponent> =
        SlotComposer.compose(IRDocumentDecoder.decode(json))

    private val containContent = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-039","name":"r0","properties":[],"text":"Test passes if there are 5 horizontal stripes across the page in this order (from top to bottom): an orange stripe, a blue stripe, a bright green stripe, a blue stripe and then an orange stripe.","meta":{"sourceTag":"p"}},{"id":"r1-040","name":"r1","properties":[{"type":"Contain","data":["CONTENT"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}]},{"id":"c1__0-041","name":"c1__0","properties":[{"type":"Contain","data":["CONTENT"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"r1-040"}},{"id":"c1__0__0-042","name":"c1__0__0","properties":[{"type":"Contain","data":["CONTENT"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}}],"slot":{"parent":"c1__0-041"}},{"id":"c1__0__0__0-043","name":"c1__0__0__0","properties":[{"type":"Contain","data":["NONE"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"c1__0__0-042"}}]}"""

    private val propagation = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-219","name":"r0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"text":"lorem dolor consectetur","meta":{"runs":[{"text":"lorem "},{"child":"c0__0"},{"text":" dolor "},{"child":"c0__1"},{"text":" consectetur"}]}},{"id":"c0__0-220","name":"c0__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"r0-219"},"text":"ipsum","meta":{"role":"ws-after"}},{"id":"c0__1-221","name":"c0__1","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"r0-219"},"text":"sit amet","meta":{"runs":[{"text":"sit "},{"child":"c0__1__0"},{"text":" amet"}]}},{"id":"c0__1__0-222","name":"c0__1__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["LINE_THROUGH"]}],"slot":{"parent":"c0__1-221"}},{"id":"r1-223","name":"r1","properties":[],"text":"adipiscing"}]}"""

    /** The lime box and the empty box inside it. */
    private fun limeAndEmpty(): Pair<IRComponent, IRComponent> {
        val lime = roots(containContent)[1].children!![0].children!![0]
        return lime to lime.children!!.single()
    }

    /** 30 above and 30 below an empty box are 30 in all, not 60. */
    @Test
    fun `contain-content-002 the empty box is 30px tall in all`() {
        val (lime, empty) = limeAndEmpty()
        assertEquals(CollapsedMargin(30f, 0f), EmptyBlockMargins.override(empty, lime, true))
    }

    /** Outside WPT capture an empty component shows a label: never empty. */
    @Test
    fun `off outside WPT capture`() {
        val (lime, empty) = limeAndEmpty()
        assertNull(EmptyBlockMargins.override(empty, lime, false))
    }

    /** The empty div between two lines of text: 1em at the default 16px. */
    @Test
    fun `propagation-04 em margins of the empty div collapse to 16px`() {
        val sit = roots(propagation)[0].children!![1]
        assertEquals(CollapsedMargin(16f, 0f),
            EmptyBlockMargins.override(sit.children!!.single(), sit, true))
        // Its sibling "ipsum" has text, so its two margins stay apart.
        val host = roots(propagation)[0]
        assertNull(EmptyBlockMargins.override(host.children!![0], host, true))
    }

    /** One changed property each: every one of these keeps the edges apart. */
    @Test
    fun `boxes that are not empty blocks are left alone`() {
        val (lime, empty) = limeAndEmpty()
        fun with(type: String, data: String): CollapsedMargin? {
            val extra = com.styleconverter.runtime.core.ir.IRProperty(type, Json.parseToJsonElement(data))
            return EmptyBlockMargins.override(empty.copy(properties = empty.properties + extra), lime, true)
        }
        assertNull(with("Height", """{"type":"length","px":5}"""))
        assertNull(with("PaddingTop", """{"px":1}"""))
        assertNull(with("OverflowX", "\"HIDDEN\""))
        assertNull(with("Position", "\"ABSOLUTE\""))
        assertNull(with("Float", "\"LEFT\""))
        assertNull(with("Clear", "\"BOTH\""))
        assertNull(with("Display", "\"INLINE_BLOCK\""))
        // A zero height is "no height" for §8.3.1.
        assertEquals(CollapsedMargin(30f, 0f), with("Height", """{"type":"length","px":0}"""))
        // A flex parent never collapses its items' margins.
        val flex = lime.copy(properties = lime.properties +
            com.styleconverter.runtime.core.ir.IRProperty("Display", Json.parseToJsonElement("\"FLEX\"")))
        assertNull(EmptyBlockMargins.override(empty, flex, true))
    }

    /** G6: the real `contain: content` box shuts both edges, `none` does not. */
    @Test
    fun `layout or paint containment closes both hoist gates`() {
        fun gates(contain: String) = BlockMarginCollapse.hoistGates(
            listOf("Contain" to Json.parseToJsonElement(contain)))
        for (closing in listOf("[\"CONTENT\"]", "[\"STRICT\"]", "[\"LAYOUT\"]", "[\"PAINT\"]")) {
            assertFalse(closing, gates(closing).top)
            assertFalse(closing, gates(closing).bottom)
        }
        for (open in listOf("[\"NONE\"]", "[\"SIZE\"]", "[\"STYLE\"]")) {
            assertTrue(open, gates(open).top)
            assertTrue(open, gates(open).bottom)
        }
    }

    /**
     * The renderer asks for it. The composition itself needs a device, so the
     * call site is pinned in the source (VerticalBlockFlowSeamWiringTest's way).
     */
    @Test
    fun `the block child branch consults it after the plan`() {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/" +
            "core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir), anchor).readText()
        assertTrue(Regex(
            """\?: collapsePlan\?\.perChild\?\.getOrNull\(index\)\s*(//[^\n]*\s*)*""" +
                """\?: com\.styleconverter\.runtime\.spacing\.EmptyBlockMargins\s*""" +
                """\.override\(child, component, LocalWptCaptureMode\.current\)"""
        ).containsMatchIn(source))
    }
}
