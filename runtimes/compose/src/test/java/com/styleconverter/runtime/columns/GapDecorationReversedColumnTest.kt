package com.styleconverter.runtime.columns

// Wave 58 (lane L30, U4) — flex-flow: column-reverse wrap with gap rules.
// Document: css-gaps/flex/flex-gap-decorations-016 of the wave57-final run,
// verbatim. Reference: "One" stands at the bottom of the first column.
//
// MUST FAIL without the fix: with placementOrder returning the children as
// they come, every item is a line of its own; with `mirrored` returning the
// start, "One" stands at the top.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.flexbox.FlexWrapLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GapDecorationReversedColumnTest {

    private val container: IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(DOC))[1]

    /** What FlexWrapColumn places: 50-px items, 10-px gaps, columns of a 170-px box. */
    private fun rect(index: Int): GapRect {
        val top = FlexWrapLines.mirrored(170, (index % 3) * 60, 50).toFloat()
        val left = (index / 3) * 70f
        return GapRect(left, top, left + 50f, top + 50f)
    }

    @Test
    fun `the first item stands at the bottom of its column`() {
        assertTrue(FlexWrapLines.isColumnReverse(container.properties))
        assertFalse(FlexWrapLines.isColumnReverse(container.children!!.first().properties))
        assertEquals(listOf(120f, 60f, 0f), (0..2).map { rect(it).top })
    }

    @Test
    fun `the rules see two columns of three items`() {
        val order = placementOrder(container).map { child -> container.children!!.indexOf(child) }
        assertEquals(listOf(5, 4, 3, 2, 1, 0), order)
        val lines = GapDecorationLines.groupIntoLines(order.map(::rect), mainHorizontal = false)
        assertEquals(listOf(3, 3), lines.map { it.size })
        // Any other container keeps its order.
        val forwards = container.copy(properties = container.properties.filterNot { it.type == "FlexDirection" })
        assertEquals(container.children, placementOrder(forwards))
    }

    private companion object {
        /** wave57-final per-test IR, verbatim. */
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-gaps__flex__flex-gap-decorations-016__0-132","name":"wpt__css-gaps__flex__flex-gap-decorations-016__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"role":"body-root"}},{"id":"wpt__css-gaps__flex__flex-gap-decorations-016__1-133","name":"wpt__css-gaps__flex__flex-gap-decorations-016__1","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"Display","data":"FLEX"},{"type":"ColumnGap","data":{"type":"length","px":20}},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":120}},{"type":"Height","data":{"type":"length","px":170}},{"type":"FlexWrap","data":"WRAP"},{"type":"FlexDirection","data":"COLUMN_REVERSE"},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"ColumnRuleWidth","data":{"type":"length","px":20}},{"type":"RowRuleStyle","data":"SOLID"},{"type":"RowRuleColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"RowRuleWidth","data":{"type":"length","px":10}},{"type":"RuleOverlap","data":"COLUMN_OVER_ROW"}]},{"id":"flex__flex-gap-decorations-016__0__0-134","name":"flex__flex-gap-decorations-016__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-016__1-133"},"text":"One","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-016__0__1-135","name":"flex__flex-gap-decorations-016__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-016__1-133"},"text":"Two","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-016__0__2-136","name":"flex__flex-gap-decorations-016__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-016__1-133"},"text":"Three","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-016__0__3-137","name":"flex__flex-gap-decorations-016__0__3","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-016__1-133"},"text":"Four","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-016__0__4-138","name":"flex__flex-gap-decorations-016__0__4","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-016__1-133"},"text":"Five","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-016__0__5-139","name":"flex__flex-gap-decorations-016__0__5","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-016__1-133"},"text":"Six"}]}"""
    }
}
