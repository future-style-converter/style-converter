package com.styleconverter.runtime.spacing

// Wave 57, lane L9 - the collapse plan's view of a box's ancestors
// (UaBlockEdgeContext). Every document is wave57-open per-test IR, verbatim.
// Twin: swiftui UABlockEdgeContextTests.swift, same inputs, same numbers.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

class UaBlockEdgeContextTest {

    /** The document's page roots, composed as the capture host does. */
    private fun roots(json: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(json))

    // ── U2: the em of a UA margin is the element's own font size ────────

    /** css2/cascade/inherit-computed-002: `<p>` of 2em text in a bordered div. */
    private val computed002 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__cascade__inherit-computed-002__0-114","name":"wpt__CSS2__cascade__inherit-computed-002__0","properties":[{"type":"BorderTopWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderRightWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderBottomWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderLeftWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"original":{"v":0.5,"u":"EM"}}},{"type":"PaddingRight","data":{"original":{"v":0.5,"u":"EM"}}},{"type":"PaddingBottom","data":{"original":{"v":0.5,"u":"EM"}}},{"type":"PaddingLeft","data":{"original":{"v":0.5,"u":"EM"}}}]},{"id":"cascade__inherit-computed-002__0__0-115","name":"cascade__inherit-computed-002__0__0","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderRightWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderBottomWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderLeftWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"wpt__css2__cascade__inherit-computed-002__0-114"},"text":"All borders are the same thickness.","meta":{"sourceTag":"p"}}]}"""

    @Test
    fun `a 2em paragraph has 32px browser margins`() {
        val plan = requireNotNull(ComponentRenderer.blockCollapsePlanFor(roots(computed002).single(), true).plan)
        // Border and padding close both edges, so both margins stay inside.
        assertEquals(CollapsedMargin(32f, 32f), plan.perChild.single())
        assertEquals(0f, plan.hoistTopPx, 0f)
    }

    @Test
    fun `the size a paragraph inherits counts as well`() {
        // The same element under an ancestor of 20px text: 2em is then 40px.
        val plan = requireNotNull(ComponentRenderer.blockCollapsePlanFor(
            roots(computed002).single(), true, UaBlockEdgeContext(fontSizePx = 20f)).plan)
        assertEquals(CollapsedMargin(40f, 40f), plan.perChild.single())
    }
}
