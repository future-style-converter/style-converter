package com.styleconverter.runtime.core.renderer

// Wave 57 (L6 U2) — wires: css-writing-modes/forms/checkbox-appearance-native-
// vertical-rl-baseline.optional and radio-…-vertical-lr-…, both vertical boxes.
// The expected pixels are the red label bars of Chrome's pictures; the boxes
// start at y = 88 there. Swift twin: VerticalInlineLineTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.UprightLineMetrics
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalInlineLineTest {

    private fun box(wire: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$wire]}""")).single()

    /** The label's painted top left and the line's size; [length] its height. */
    private fun label(wire: String, length: Double): List<Int> {
        val line = VerticalInlineLine.of(box(wire))!!
        val at = VerticalInlineLine.place(line, listOf(13.0, 20.0), listOf(13.0, length - 30))
        // `margin-top: -30px`: the label reports 30 px less and is drawn 30 px
        // above its place (NegativeBlockMargin).
        return listOf(at.x[1], at.y[1] - 30, at.width, at.height)
    }

    @Test
    fun `control and label share one line downwards`() {
        // Chrome: bar at x 17, y 82 (88 - 6), next paragraph 73.5 px below.
        assertEquals(listOf(1, -6, 21, 74), label(CHECKBOX, 80.0))
        // Chrome: bar at x 18, y 79; a radio button has no bottom margin.
        assertEquals(listOf(2, -9, 22, 71), label(RADIO, 80.0))
    }

    @Test
    fun `sideways text aligns on its alphabetic baseline`() {
        // Chrome: bars at x 16 and 17.
        assertEquals(0, label(CHECKBOX_SIDEWAYS, 64.0)[0])
        assertEquals(1, label(RADIO_SIDEWAYS, 64.0)[0])
    }

    @Test
    fun `any other child keeps the old flow`() {
        val line = box(CHECKBOX)
        val (control, label) = line.children!!
        // No control, a boxed child, own text, a horizontal line.
        assertNull(VerticalInlineLine.of(line.copy(children = listOf(label))))
        assertNull(VerticalInlineLine.of(line.copy(children = listOf(control, line))))
        assertNull(VerticalInlineLine.of(line.copy(_text = "x")))
        assertNull(VerticalInlineLine.of(line.copy(properties = emptyList())))
    }

    @Test
    fun `glyphs upright by nature advance by one em`() {
        val line = box(CHECKBOX)
        val config = TextExtractor.extractWritingModeConfig(line.properties.map { it.type to it.data })
        // Five kana, 80 px in Chrome; the glyphs' own boxes made it 101-120.
        assertEquals(UprightLineMetrics(advancePx = 16, lineBoxPx = 20),
            UprightLineMetrics.ofMixed(config, line.children!![1]._text!!, emPx = 16f, lineHeightPx = 20f))
        // css-writing-modes/available-size-011: its spaces are set sideways.
        assertNull(UprightLineMetrics.ofMixed(config, "Ｓ Ｓ Ａ Ｐ", 16f, 16f))
    }

    @Test
    fun `the renderer tries the line before the vertical block flow`() {
        // A composable cannot run here, so the call site is pinned as text.
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir), anchor).readText()
        val line = source.indexOf("VerticalInlineLineLayout(controlLine, modifier)")
        assertTrue(line > 0 && line < source.indexOf("val anyBakedChild = seamInFlowChildren.any"))
        // The 1em advance is for WPT capture only, as on SwiftUI.
        assertTrue(Regex("""val uprightMetrics = \(if \(!LocalWptCaptureMode\.current\) null\s+else [\w.]+UprightLineMetrics\.ofMixed\(""")
            .containsMatchIn(source))
    }

    private companion object {
        const val CHECKBOX = """{"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"meta":{"role":"ws-after"}},
{"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"checkbox","checked":true}}},
{"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"こんにちわ","meta":{"sourceTag":"label"}}"""
        const val CHECKBOX_SIDEWAYS = """{"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"SIDEWAYS"}]},
{"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"checkbox","checked":true}}},
{"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"Baseline","meta":{"sourceTag":"label"}}"""
        const val RADIO = """{"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_LR"}],"meta":{"role":"ws-after"}},
{"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"radio","checked":true}}},
{"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"こんにちわ","meta":{"sourceTag":"label"}}"""
        const val RADIO_SIDEWAYS = """{"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"TextOrientation","data":"SIDEWAYS"}]},
{"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"radio","checked":true}}},
{"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"Baseline","meta":{"sourceTag":"label"}}"""
    }
}
