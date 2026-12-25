package com.styleconverter.runtime.core.renderer

// Wave 57, lane L9 (U3) - the browser margins of h1 to h6 are the UA sheet's
// em factor times the heading's own font size, fractions kept. Twin: swiftui
// HeadingRowsPlanTests.swift. Real wire: css-lists/counter-reset-increment-
// overflow-underflow (wave57-open), first root, two of its three h3, ids
// shortened, nothing else changed.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import org.junit.Assert.assertEquals
import org.junit.Test

class HeadingRowsPlanTest {

    private val h3Rows = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r-175","name":"r","properties":[{"type":"CounterReset","data":[{"name":"over-counter","value":2000000000}]}],"meta":{"role":"ws-after"}},{"id":"a-176","name":"a","properties":[],"slot":{"parent":"r-175"},"pseudos":{"before":{"properties":{"counter-increment":"over-counter 50000000","content":"\"2050000000\""},"_text":"2050000000","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"h3","role":"ws-after"}},{"id":"b-177","name":"b","properties":[],"slot":{"parent":"r-175"},"pseudos":{"before":{"properties":{"counter-increment":"over-counter 50000000","content":"\"2100000000\""},"_text":"2100000000","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"h3"}}]}"""

    /** Chrome's rows are 23.4 + 18.72 = 42.12px apart; the old 16px gave 39.4. */
    @Test
    fun `h3 rows are one 18_72px margin apart`() {
        val root = SlotComposer.compose(IRDocumentDecoder.decode(h3Rows)).single()
        val plan = requireNotNull(ComponentRenderer.blockCollapsePlanFor(root, true).plan)
        // The first top margin leaves through the open edge of the wrapper.
        assertEquals(18.72f, plan.hoistTopPx, 1e-3f)
        // Between two headings the two equal margins collapse into one.
        assertEquals(18.72f, plan.perChild[1].topPx, 1e-3f)
        assertEquals(0f, plan.perChild[0].bottomPx, 0f)
        // And the last one leaves at the bottom.
        assertEquals(18.72f, plan.hoistBottomPx, 1e-3f)
    }
}
