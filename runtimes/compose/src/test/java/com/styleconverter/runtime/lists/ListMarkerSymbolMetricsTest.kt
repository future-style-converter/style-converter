package com.styleconverter.runtime.lists

// Wave 56 (lane L4, U5) — symbol-marker geometry against the reference PNGs.
// TWIN of ListMarkerSymbolMetricsTests.swift: same cases, same numbers.

import org.junit.Assert.assertEquals
import org.junit.Test

class ListMarkerSymbolMetricsTest {

    @Test
    fun `16px reproduces the reference square of change-list-style-type-001`() {
        val m = ListMarkerSymbolMetrics.of(16f)
        // Ink x56-60, y41-45 in a line box that starts at y32.
        assertEquals(5, m.side)
        assertEquals(9f, m.topIn(20f), 0f)
        // The text after an inside symbol starts 22px from the marker's origin.
        assertEquals(22f, m.boxWidth(hangsOutside = false) + ListMarkerRow.gapDp.value, 0f)
        // An outside symbol's ink starts at x39 for a content edge at x56.
        assertEquals(17f, m.boxWidth(hangsOutside = true) + ListMarkerRow.gapDp.value, 0f)
    }

    @Test
    fun `12px reproduces the reference disc of first-letter-exclude-block-child-marker`() {
        val m = ListMarkerSymbolMetrics.of(12f)
        // Ink y136-139 in the 15px line box that starts at y130.
        assertEquals(4, m.side)
        assertEquals(6f, m.topIn(15f), 0f)
    }

    @Test
    fun `a line box shorter than the font box clamps at its own top`() {
        // Half-leading would put the shape above the box; the paint stays inside.
        assertEquals(0f, ListMarkerSymbolMetrics.of(16f).topIn(0f), 0f)
    }
}
