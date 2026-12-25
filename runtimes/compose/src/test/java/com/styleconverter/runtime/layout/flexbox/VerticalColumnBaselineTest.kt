package com.styleconverter.runtime.layout.flexbox

// Wave 57 L15 U9 — the ordinary 100 × 50 item of
// css-flexbox/alignment/flex-align-baseline-column-vert-{lr,rl}-rtl-wrap-reverse
// stands at the bottom of its 100 px box. Swift twin, same rows.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VerticalColumnBaselineTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun px(type: String, v: Int) = p(type, """{"type":"length","px":$v}""")

    /** The box as the converter writes it, [change] on top. */
    private fun box(vararg change: IRProperty) = listOf(
        p("Display", "\"FLEX\""), px("Width", 100), px("Height", 100), p("AlignItems", "\"BASELINE\""),
        p("FlexDirection", "\"COLUMN\""), p("WritingMode", "\"VERTICAL_LR\""), p("Direction", "\"RTL\""),
        p("FlexWrap", "\"WRAP_REVERSE\""), p("Position", "\"RELATIVE\"")).filter { d -> change.none { it.type == d.type } } + change

    private fun item(vararg extra: IRProperty) =
        IRComponent(id = "i", name = "i", properties = listOf(px("Width", 100), px("Height", 50)) + extra)

    @Test
    fun `the item drops to the bottom in both vertical modes`() {
        assertEquals(50.0, VerticalColumnBaseline.dropPx(box(), listOf(item()), hasText = false))
        assertEquals(50.0, VerticalColumnBaseline.dropPx(
            box(p("WritingMode", "\"VERTICAL_RL\"")), listOf(item()), hasText = false))
    }

    @Test
    fun `every other box keeps its place`() {
        fun none(c: List<IRProperty>, vararg i: IRComponent) =
            assertNull(VerticalColumnBaseline.dropPx(c, i.toList(), hasText = false))
        // flex-align-baseline-column-rtl-direction: horizontal writing.
        none(box(p("WritingMode", "\"HORIZONTAL_TB\"")), item())
        none(box(p("Direction", "\"LTR\"")), item())
        // wrap-reverse would send a stretched item to the other edge.
        none(box(p("AlignItems", "\"STRETCH\"")), item())
        // flex-gap-decorations-006 is a row, with six items.
        none(box(p("FlexDirection", "\"ROW\"")), item())
        none(box(), item(), item())
        none(box(), item(p("AlignSelf", "\"FLEX_END\"")))
        none(box(p("Height", "\"auto\"")), item())
        assertNull(VerticalColumnBaseline.dropPx(box(), listOf(item()), hasText = true))
    }
}
