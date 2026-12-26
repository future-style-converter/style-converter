package com.styleconverter.runtime.columns

// Wave 57 lane L7 (U2-strip-per-column) — which containers are a strip of text
// and blocks, and how tall the blocks are. Same rows as
// MulticolRunStripTests.swift, which also checks the pixels (Compose needs a
// device for that). Documents: per-test IR of run wave57-open, verbatim except
// that the test's name in ids and names is shortened to "t".

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MulticolRunStripTest {

    /** The multicol containers of a document. */
    private fun containers(json: String): List<IRComponent> =
        SlotComposer.compose(IRDocumentDecoder.decode(json))
            .filter { c -> c.properties.any { it.type.startsWith("Column") } }

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun heightPx(c: IRComponent?) =
        c?.properties?.lastOrNull { it.type == "Height" }?.let { MulticolInkExtent.absolutePx(it) }

    @Test
    fun `the used height replaces the clamp`() {
        val all = containers(MAX_HEIGHT_001)
        assertEquals(4, all.size)
        val line = MulticolStripBalance.Item(24.0, 24.0, isLine = true)
        for (c in all) {
            val strip = MulticolRunStrip.resolve(c)!!
            // `max-height: 160px` around a box of 200 + 2 x 3px border.
            assertEquals(listOf(line, MulticolStripBalance.Item(160.0, 206.0, false), line), strip.items)
            assertEquals(160.0, heightPx(strip.children.single())!!, 0.0)
            assertFalse(strip.children.single().properties.any { it.type == "MaxHeight" })
            // One spec per composed item, in the order they are composed.
            assertEquals(strip.items, strip.specs.map { it.stripItem })
        }
    }

    @Test
    fun `minimum wins over maximum`() {
        fun used(vararg clamps: IRProperty) = heightPx(MulticolRunStrip.withUsedHeight(
            IRComponent(id = "a", name = "a", properties = listOf(prop("PaddingTop", """{"px":5}""")) + clamps)))
        val min = prop("MinHeight", """{"type":"length","px":160}""")
        val max = prop("MaxHeight", """{"type":"length","px":110}""")
        // block-max-height-003: min 160 and max 110.
        assertEquals(160.0, used(min, max)!!, 0.0)
        // The padding is not part of the clamped content height.
        assertEquals(0.0, used(max)!!, 0.0)
        assertNull(used(prop("MaxHeight", """{"type":"percentage","value":50}""")))
    }

    @Test
    fun `other shapes keep their render`() {
        for (json in listOf(MAX_HEIGHT_004, BASELINE_000, BASELINE_005))
            containers(json).forEach { assertNull(it.id, MulticolRunStrip.resolve(it)) }
        // One more declaration ends the proof.
        val c = containers(MAX_HEIGHT_001).first()
        assertNull(MulticolRunStrip.resolve(
            c.copy(properties = c.properties + IRProperty("WordBreak", JsonPrimitive("BREAK_ALL")))))
    }

    @Test
    fun `the renderer composes the strip, and only in capture`() {
        val c = containers(MAX_HEIGHT_001).first()
        val strip = MulticolRunStrip.resolve(c)!!
        val content = MulticolCaptureContent.of(c, capture = true)
        assertEquals(strip.children, content.component.children)
        assertEquals(strip.specs, content.childSpecs)
        assertEquals(strip.children.map { it.id }.toSet(), content.overflowing)
        // Outside capture the container is the one that came in.
        val plain = MulticolCaptureContent.of(c, capture = false)
        assertTrue(plain.component === c && plain.overflowing.isEmpty())
        // css-align-3 §8: a `normal` gap is 1em, here 24px; a declared one stays.
        val config = MultiColumnConfig()
        assertEquals(24f, MulticolCaptureContent.withNormalGap(config, c, true).columnGap?.value)
        assertEquals(null, MulticolCaptureContent.withNormalGap(config, c, false).columnGap)
    }

    @Test
    fun `the renderer and the layout use the strip`() {
        val main = "runtimes/compose/src/main/java/com/styleconverter/runtime/"
        val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .first { File(it, main).exists() }
        val renderer = File(root, main + "core/renderer/ComponentRenderer.kt").readText()
        assertTrue(renderer.contains("columns.MulticolCaptureContent.of(component, multicolCapture)"))
        assertTrue(renderer.contains("childSpecs = multicolContent.childSpecs"))
        assertTrue("the overflow must reach the slices", renderer.contains("Modifier.openHeightOverflow() else Modifier"))
        // Before the pass that would take an auto-height container.
        val applier = File(root, main + "columns/MultiColumnApplier.kt").readText()
        assertTrue(applier.indexOf("measureRunStrip(") in 0 until applier.indexOf("measureSpannerFlow("))
    }

    private companion object {
        /** css-break block-max-height-001: containers of height auto, 100, 70, 50. */
        const val MAX_HEIGHT_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-203","name":"t__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["monospace"]},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Width","data":{"type":"length","px":300}}],"meta":{"role":"body-root"}},{"id":"t__1-204","name":"t__1","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"role":"ws-after","runs":[{"text":"BEFORE "},{"child":"t__0__0"},{"text":" AFTER"}]}},{"id":"t__0__0-205","name":"t__0__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__1-204"}},{"id":"t__0__0__0-206","name":"t__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__0__0-205"}},{"id":"t__2-207","name":"t__2","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","px":100}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"role":"ws-after","runs":[{"text":"BEFORE "},{"child":"t__1__0"},{"text":" AFTER"}]}},{"id":"t__1__0-208","name":"t__1__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__2-207"}},{"id":"t__1__0__0-209","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__1__0-208"}},{"id":"t__3-210","name":"t__3","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","px":70}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"role":"ws-after","runs":[{"text":"BEFORE "},{"child":"t__2__0"},{"text":" AFTER"}]}},{"id":"t__2__0-211","name":"t__2__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__3-210"}},{"id":"t__2__0__0-212","name":"t__2__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__2__0-211"}},{"id":"t__4-213","name":"t__4","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","px":50}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"runs":[{"text":"BEFORE "},{"child":"t__3__0"},{"text":" AFTER"}]}},{"id":"t__3__0-214","name":"t__3__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__4-213"}},{"id":"t__3__0__0-215","name":"t__3__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__3__0-214"}}]}"""
        /** css-break block-max-height-004: `column-fill: auto` and no text. */
        const val MAX_HEIGHT_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-281","name":"t__0","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":100}},{"type":"ColumnWidth","data":{"px":30}},{"type":"ColumnFill","data":"AUTO"},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}]},{"id":"t__0__0-282","name":"t__0__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"MaxHeight","data":{"type":"length","px":40}}],"slot":{"parent":"t__0-281"},"meta":{"sourceTag":"main"}},{"id":"t__0__0__0-283","name":"t__0__0__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9803921568627451,"g":0.5019607843137255,"b":0.4470588235294118},"original":"salmon"}}],"slot":{"parent":"t__0__0-282"},"meta":{"sourceTag":"img"}},{"id":"t__0__0__1-284","name":"t__0__0__1","properties":[{"type":"Display","data":"BLOCK"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}}],"slot":{"parent":"t__0__0-282"}}]}"""
        /** css-multicol baseline-000 and -005: a word and inline or empty boxes. */
        const val BASELINE_000 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-114","name":"t__0","properties":[],"text":"The word \"PASS\" should be seen below, with letters baseline aligned.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"t__1-115","name":"t__1","properties":[{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"BASELINE"}],"text":"PA","meta":{"runs":[{"text":"PA "},{"child":"t__1__0"}]}},{"id":"t__1__0-116","name":"t__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Height","data":{"type":"length","original":{"v":5,"u":"EM"}}}],"slot":{"parent":"t__1-115"},"text":"SS","meta":{"runs":[{"text":"SS "},{"child":"t__1__0__0"}]}},{"id":"t__1__0__0-117","name":"t__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"t__1__0-116"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""
        const val BASELINE_005 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-145","name":"t__0","properties":[],"text":"The word \"PASS\" should be seen below, with letters baseline aligned.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"t__1-146","name":"t__1","properties":[{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"BASELINE"}],"text":"PA","meta":{"runs":[{"text":"PA "},{"child":"t__1__0"}]}},{"id":"t__1__0-147","name":"t__1__0","properties":[{"type":"ColumnCount","data":3}],"slot":{"parent":"t__1-146"},"text":"SS","meta":{"runs":[{"text":"SS "},{"child":"t__1__0__0"},{"text":" "},{"child":"t__1__0__1"}]}},{"id":"t__1__0__0-148","name":"t__1__0__0","properties":[{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"t__1__0-147"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0__0-149","name":"t__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0__0-148"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"t__1__0__1-150","name":"t__1__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0-147"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""
    }
}
