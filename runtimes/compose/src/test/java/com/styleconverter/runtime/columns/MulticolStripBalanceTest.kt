package com.styleconverter.runtime.columns

// Wave 57 lane L7 (U2-strip-per-column) — the B rows of the column strip,
// the same as in MulticolRunStripTests.swift. Numbers: the references of
// css-break block-max-height-001 (heights auto, 100, 70 and 50).

import com.styleconverter.runtime.columns.MulticolStripBalance.Item
import com.styleconverter.runtime.columns.MulticolStripBalance.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MulticolStripBalanceTest {

    private val line = Item(24.0, 24.0, isLine = true)
    private fun block(flow: Double, ink: Double) = Item(flow, ink, isLine = false)
    /** A 160px box whose content paints 206px down, between two lines. */
    private val items = listOf(line, block(160.0, 206.0), line)
    private fun plan(count: Int, height: Double?, of: List<Item> = items) =
        MulticolStripBalance.plan(of, count, height)

    @Test
    fun `B1 the overflow counts and the columns are a fraction`() {
        // 24 + 206 = 230; 230 / 3 = 76.67, each edge rounded on its own.
        assertEquals(Plan(listOf(0, 24, 184), listOf(0, 77, 153), 77), plan(3, null))
    }

    @Test
    fun `B2 a height above the balance changes nothing`() = assertEquals(plan(3, null), plan(3, 100.0))

    @Test
    fun `B3 a height below the balance makes overflow columns`() =
        assertEquals(Plan(listOf(0, 24, 184), listOf(0, 70, 140, 210), 70), plan(3, 70.0))

    @Test
    fun `B4 a line is never cut`() =
        // AFTER would sit at 184 to 208, across the edge at 200.
        assertEquals(Plan(listOf(0, 24, 200), listOf(0, 50, 100, 150, 200), 50), plan(3, 50.0))

    @Test
    fun `B5 shapes without a plan`() {
        assertNull("one column has no edge", plan(1, null))
        assertNull("no height, no columns", plan(3, 0.0))
        assertNull("a 24px line fits no 20px column", plan(3, 20.0))
        assertNull("too many columns", plan(3, 1.0))
        assertNull("the balanced edge at 32 cuts the line at 20 to 44",
            plan(2, null, listOf(block(20.0, 20.0), line, block(20.0, 20.0))))
    }
}
