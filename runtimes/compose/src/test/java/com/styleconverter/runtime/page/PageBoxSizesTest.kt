package com.styleconverter.runtime.page

// Wave 64: how wide and how high boxes of ordinary pages are. Twin: PageBoxSizesTests.swift.

import com.styleconverter.runtime.columns.MulticolLinesDown
import com.styleconverter.runtime.columns.MulticolLinesDown.Box
import com.styleconverter.runtime.columns.MulticolLinesDown.Measured
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.LineWidth
import com.styleconverter.runtime.core.variables.ContainingBlock
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PageBoxSizesTest {

    private fun p(type: String, data: String) = IRProperty(type, Json.parseToJsonElement(data))

    /** CSS 2.1 §8.4: `padding: 5%` is 5 % of the container's WIDTH on every side; a width in per cent stays one. */
    @Test fun `margins and paddings in per cent are px of the line`() {
        val own = listOf(p("PaddingLeft", "5"), p("PaddingTop", "5"), p("MarginLeft", "10"), p("Width", "80"), p("PaddingRight", """{"px":7}"""))
        val got = LineWidth.sidesInPx(own, ContainingBlock(widthPx = 400f))
        fun px(type: String) = ValueExtractors.extractDp(got.single { it.type == type }.data)?.value
        assertEquals(listOf(20f, 20f, 40f, 7f), listOf("PaddingLeft", "PaddingTop", "MarginLeft", "PaddingRight").map(::px))
        assertEquals(own[3], got[3])
        val plain = listOf(own[4])
        assertSame(plain, LineWidth.sidesInPx(plain, ContainingBlock(widthPx = 400f)))
    }

    /** Six cards of 90px with 10px under each, in three columns: 600 / 3, the last margin counted too (css-multicol-1 §7.1). */
    @Test fun `columns are no lower than an equal share`() {
        val cards = MulticolLinesDown.plan(List(6) { Box(marginBottom = 10f, whole = true) }, List(6) { Measured(100, null, null) }, 3)
        assertEquals(200, cards.height)
        assertEquals(listOf(0 until 190, 200 until 390, 400 until 590), cards.columns)
    }
}
