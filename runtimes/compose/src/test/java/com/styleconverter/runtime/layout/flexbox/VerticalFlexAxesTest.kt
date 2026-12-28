package com.styleconverter.runtime.layout.flexbox

// Wave 57 (L6 U3) — wires: css-gaps/flex/flex-gap-decorations-006 and
// css-flexbox/alignment/flex-align-baseline-column-vert-{lr,rl}-rtl-wrap-
// reverse, their flex containers. Swift twin: VerticalFlexAxesTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalFlexAxesTest {

    private fun box(wire: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$wire]}""")).single()

    private fun turned(c: IRComponent) = VerticalFlexAxes.turned(c, c.properties)
    private fun List<IRProperty>.data(type: String): String? = lastOrNull { it.type == type }?.data?.toString()

    @Test
    fun `a wrapped vertical row becomes a wrapped column with its gaps renamed`() {
        val c = box(GAPS)
        val out = turned(c)
        // The item row runs down; its two lines stand beside each other.
        assertEquals("\"COLUMN\"", out.data("FlexDirection"))
        assertEquals("\"WRAP\"", out.data("FlexWrap"))
        assertEquals("\"CENTER\"", out.data("AlignContent"))
        // 10 px between items, 30 px between lines, rules with them.
        assertEquals(c.properties.data("ColumnGap"), out.data("RowGap"))
        assertEquals(c.properties.data("RowGap"), out.data("ColumnGap"))
        assertEquals(c.properties.data("ColumnRuleColor"), out.data("RowRuleColor"))
        assertEquals(c.properties.data("RowRuleWidth"), out.data("ColumnRuleWidth"))
        // Blue (the line gap) stays on top of red, now under the other name.
        assertEquals("\"COLUMN_OVER_ROW\"", out.data("RuleOverlap"))
        // The list describes a horizontal container now.
        assertNull(out.data("WritingMode"))
        // Everything the turn does not touch stays.
        assertEquals(c.properties.data("BorderTopColor"), out.data("BorderTopColor"))
    }

    @Test
    fun `the lone rtl column item stands at the bottom`() {
        // Its positioned sibling left out: with it the container is refused.
        fun lone(wire: String) = box(wire).let { it.copy(children = it.children!!.drop(1)) }
        for (wire in listOf(BASELINE, BASELINE_RL)) {
            assertEquals(box(wire).properties, turned(box(wire)))
            val out = turned(lone(wire))
            assertEquals("\"NOWRAP\"", out.data("FlexWrap"))
            // rtl text starts at the bottom, so does the baseline fallback; the
            // top half of the square is the other, positioned box.
            assertEquals("\"FLEX_END\"", out.data("AlignItems"))
        }
        // The block axis runs from the left or from the right; under rtl a
        // horizontal `row` starts right.
        assertEquals("\"ROW_REVERSE\"", turned(lone(BASELINE)).data("FlexDirection"))
        assertEquals("\"ROW\"", turned(lone(BASELINE_RL)).data("FlexDirection"))
    }

    @Test
    fun `other containers keep their list`() {
        val c = box(GAPS)
        val horizontal = c.properties.filter { it.type != "WritingMode" }
        assertSame(horizontal, VerticalFlexAxes.turned(c, horizontal))
        assertSame(c.properties, VerticalFlexAxes.turned(c.copy(children = emptyList()), c.properties))
        // No rule for a shared baseline across rotated lines: refused, recorded.
        val baseline = c.properties + IRProperty("AlignItems", JsonPrimitive("BASELINE"))
        assertSame(baseline, VerticalFlexAxes.turned(c, baseline))
    }

    @Test
    fun `the renderer lays out and paints from the turned list`() {
        // A composable cannot run here, so the three readers are pinned as text.
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir), anchor).readText()
        assertTrue(source.contains(".extractLayoutConfig(flowProperties.map { it.type to it.data })"))
        assertTrue(source.contains("extractDisplayConfig(flowProperties, onThePage)"))
        assertTrue(source.contains("val mergedComponent = component.copy(properties = flowProperties)"))
    }

    private companion object {
        const val GAPS = """{"id":"a","name":"a","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"Display","data":"FLEX"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleWidth","data":{"type":"length","px":10}},{"type":"ColumnRuleColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"RowGap","data":{"type":"length","px":30}},{"type":"RowRuleStyle","data":"SOLID"},{"type":"RowRuleWidth","data":{"type":"length","px":30}},{"type":"RowRuleColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Height","data":{"type":"length","px":300}},{"type":"Width","data":{"type":"length","px":300}},{"type":"FlexWrap","data":"WRAP"},{"type":"AlignContent","data":"CENTER"},{"type":"WritingMode","data":"VERTICAL_LR"}]},
{"id":"b","name":"b","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"One","meta":{"role":"ws-after"}},
{"id":"c","name":"c","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Two","meta":{"role":"ws-after"}},
{"id":"d","name":"d","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Three","meta":{"role":"ws-after"}},
{"id":"e","name":"e","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Four","meta":{"role":"ws-after"}},
{"id":"f","name":"f","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Five","meta":{"role":"ws-after"}},
{"id":"g","name":"g","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Six"}"""
        const val BASELINE = """{"id":"a","name":"a","properties":[{"type":"Display","data":"FLEX"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AlignItems","data":"BASELINE"},{"type":"FlexDirection","data":"COLUMN"},{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Direction","data":"RTL"},{"type":"FlexWrap","data":"WRAP_REVERSE"},{"type":"Position","data":"RELATIVE"}]},
{"id":"b","name":"b","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Bottom","data":{"px":50}}],"slot":{"parent":"a"},"meta":{"role":"ws-after"}},
{"id":"c","name":"c","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"a"}}"""
        const val BASELINE_RL = """{"id":"a","name":"a","properties":[{"type":"Display","data":"FLEX"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AlignItems","data":"BASELINE"},{"type":"FlexDirection","data":"COLUMN"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Direction","data":"RTL"},{"type":"FlexWrap","data":"WRAP_REVERSE"},{"type":"Position","data":"RELATIVE"}]},
{"id":"b","name":"b","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Bottom","data":{"px":50}}],"slot":{"parent":"a"},"meta":{"role":"ws-after"}},
{"id":"c","name":"c","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"a"}}"""
    }
}
