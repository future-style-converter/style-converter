package com.styleconverter.runtime.page

// Wave 60, round 6: what a card holds: bars of a chart, a strip on its edge, a number in a ring, a basis that is a sum.
// Documents are rows of PageRowsSix; every test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardBoxesTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun boxes(doc: String) = all(PageExcerpts.root(doc))
    private fun word(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** `i { flex: 1; height: 55% }` in a row of 82px: the share counts from the row. */
    @Test fun barsOfAChartHaveAHeight() {
        val chart = boxes(PageRowsSix.bars).first { word(it, "Display") == "FLEX" }
        assertTrue(chart.children!!.all { FlexFlowItem.of(it, row = true, alignItems = FlexFlowItem.Align.END).crossShare })
    }

    /** `inset: auto 0 0 0; height: 4px`: `auto` is a side left out, and the strip lies on the lower edge. */
    @Test fun theStripOfACard() {
        val strip = boxes(PageRowsSix.strip).single { word(it, "Position") == "ABSOLUTE" }
        assertEquals(listOf(null, 0.0, 0.0, 0.0), listOf("Top", "Right", "Bottom", "Left").map { PageExcerpts.px(strip, it) })
        assertEquals(4.0, PageExcerpts.px(strip, "Height"))
    }

    /** `display: grid; place-items: center` on generated text: the words are an item in the middle. */
    @Test fun theNumberInARing() {
        val ring = boxes(PageRowsSix.ring).last { word(it, "Display") == "GRID" }
        assertEquals("CENTER", word(ring, "AlignItems"))
        assertNull(ring._text)
        assertEquals("72", ring.children!!.single()._text)
    }

    /** `flex: 0 0 calc(100% - 500px)` in 342px is nothing. */
    @Test fun aSumAsTheBasis() {
        val row = boxes(PageRowsSix.calcBasis).first { word(it, "Display") == "FLEX" }
        val item = FlexFlowItem.of(row.children!![0], row = true, alignItems = FlexFlowItem.Align.STRETCH)
        assertNotNull(item.basis)
        assertEquals(0f, item.basis!!.used(342f))
        assertEquals(100f, item.basis!!.used(600f))
    }
}
