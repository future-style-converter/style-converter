package com.styleconverter.runtime.spacing

// Wave 57, lane L9 - the collapse plan's view of a box's ancestors
// (UaBlockEdgeContext). Every document is wave57-open per-test IR, verbatim.
// Twin: swiftui UABlockEdgeContextTests.swift, same inputs, same numbers.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    // ── U5: nested lists, and lines made of a marker or generated text ──

    /** The plan of the only page root, as the renderer and the root band ask for it. */
    private fun rootPlan(json: String) = ComponentRenderer.blockCollapsePlanFor(roots(json).single(), true)

    /** access-from-shadow-dom: `div > ol > li x 3`, items with a marker only. */
    private val markersOnly = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-counter-styles__counter-style-at-rule__access-from-shadow-dom__0-520","name":"wpt__css-counter-styles__counter-style-at-rule__access-from-shadow-dom__0","properties":[]},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0-521","name":"counter-style-at-rule__access-from-shadow-dom__0__0","properties":[{"type":"ListStyleType","data":"foo"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"wpt__css-counter-styles__counter-style-at-rule__access-from-shadow-dom__0-520"},"meta":{"sourceTag":"ol"}},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0__0-522","name":"counter-style-at-rule__access-from-shadow-dom__0__0__0","properties":[],"slot":{"parent":"counter-style-at-rule__access-from-shadow-dom__0__0-521"},"meta":{"sourceTag":"li","role":"ws-after","markerText":"A."}},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0__1-523","name":"counter-style-at-rule__access-from-shadow-dom__0__0__1","properties":[],"slot":{"parent":"counter-style-at-rule__access-from-shadow-dom__0__0-521"},"meta":{"sourceTag":"li","role":"ws-after","markerText":"B."}},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0__2-524","name":"counter-style-at-rule__access-from-shadow-dom__0__0__2","properties":[],"slot":{"parent":"counter-style-at-rule__access-from-shadow-dom__0__0-521"},"meta":{"sourceTag":"li","markerText":"C."}}]}"""

    /** css-lists/counter-list-item-slot-order: `div > ol > [li, li, ol > li]`. */
    private val listInList = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-list-item-slot-order__0-118","name":"wpt__css-lists__counter-list-item-slot-order__0","properties":[]},{"id":"counter-list-item-slot-order__0__0-119","name":"counter-list-item-slot-order__0__0","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-slot-order__0-118"},"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-slot-order__0__0__0-120","name":"counter-list-item-slot-order__0__0__0","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0-119"},"text":"One","pseudos":{"before":{"properties":{"content":"\"1\" \" \""},"_text":"1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-slot-order__0__0__1-121","name":"counter-list-item-slot-order__0__0__1","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0-119"},"text":"Two","pseudos":{"before":{"properties":{"content":"\"2\" \" \""},"_text":"2 ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-slot-order__0__0__2-122","name":"counter-list-item-slot-order__0__0__2","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0-119"},"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-slot-order__0__0__2__0-123","name":"counter-list-item-slot-order__0__0__2__0","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0__2-122"},"text":"Two Point One","pseudos":{"before":{"properties":{"content":"\"2.1\" \" \""},"_text":"2.1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}}]}"""

    /** css-lists/counter-list-item-3: `ol > [li, li, div > ol > li, li]`. */
    private val listInDivInList = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-list-item-3__0-111","name":"wpt__css-lists__counter-list-item-3__0","properties":[],"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-3__0__0-112","name":"counter-list-item-3__0__0","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"pseudos":{"before":{"properties":{"content":"\"1\""},"_text":"1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-3__0__1-113","name":"counter-list-item-3__0__1","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"pseudos":{"before":{"properties":{"content":"\"2\""},"_text":"2","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-3__0__2-114","name":"counter-list-item-3__0__2","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"meta":{"role":"ws-after"}},{"id":"counter-list-item-3__0__2__0-115","name":"counter-list-item-3__0__2__0","properties":[],"slot":{"parent":"counter-list-item-3__0__2-114"},"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-3__0__2__0__0-116","name":"counter-list-item-3__0__2__0__0","properties":[],"slot":{"parent":"counter-list-item-3__0__2__0-115"},"pseudos":{"before":{"properties":{"content":"\"2.1\""},"_text":"2.1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}},{"id":"counter-list-item-3__0__3-117","name":"counter-list-item-3__0__3","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"pseudos":{"before":{"properties":{"content":"\"3\""},"_text":"3","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}}]}"""

    @Test
    fun `a list whose items hold only their marker keeps its margins`() {
        // Before: "nested-hoist chain", no plan, the list 16px too high.
        val plan = requireNotNull(rootPlan(markersOnly).plan)
        assertEquals(16f, plan.hoistTopPx, 0f)
        assertEquals(16f, plan.hoistBottomPx, 0f)
    }

    @Test
    fun `a list inside a list has no browser margins`() {
        // The outer list lets its 16px out; the inner one adds nothing to it.
        val plan = requireNotNull(rootPlan(listInList).plan)
        assertEquals(16f, plan.hoistTopPx, 0f)
        assertEquals(16f, plan.hoistBottomPx, 0f)
        // ... at any depth: here the div between the lists asks for a plan.
        val outer = roots(listInDivInList).single()
        val div = requireNotNull(outer.children).first { it._tag != "li" }
        val inside = UaBlockEdgeContext().inside(outer)
        assertNull(ComponentRenderer.blockCollapsePlanFor(div, true, inside).plan)
        // The same div on a page of its own does get the list's 16px.
        assertEquals(16f, requireNotNull(ComponentRenderer.blockCollapsePlanFor(div, true).plan).hoistTopPx, 0f)
    }

    @Test
    fun `an empty list and a list without markers still collapse through`() {
        // No marker, no generated text: nothing separates the list's margins,
        // which the pairwise fold cannot express. Since wave 60 both leave the container,
        // one at each edge: 32px as before, where the browser has 16.
        val none = markersOnly.replace(Regex(""","markerText":"[A-C]\.""""), "")
            .replace("\"foo\"", "\"NONE\"")
        val plan = requireNotNull(rootPlan(none).plan)
        assertEquals(listOf(CollapsedMargin(0f, 0f)), plan.perChild)
        assertEquals(listOf(16f, 16f), listOf(plan.hoistTopPx, plan.hoistBottomPx))
    }

    /** css-lists/counter-reset-reversed-siblings-003: `div > [div > div, div]`, all text in ::before. */
    private val generatedOnly = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-reset-reversed-siblings-003__0-264","name":"wpt__css-lists__counter-reset-reversed-siblings-003__0","properties":[{"type":"CounterReset","data":[{"name":"foo","value":10}]}]},{"id":"counter-reset-reversed-siblings-003__0__0-265","name":"counter-reset-reversed-siblings-003__0__0","properties":[{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-siblings-003__0-264"},"meta":{"role":"ws-after"}},{"id":"counter-reset-reversed-siblings-003__0__0__0-266","name":"counter-reset-reversed-siblings-003__0__0__0","properties":[{"type":"CounterIncrement","data":[{"name":"foo","value":-1}]}],"slot":{"parent":"counter-reset-reversed-siblings-003__0__0-265"},"pseudos":{"before":{"properties":{"content":"\"4\""},"_text":"4","_lossy":true,"_lossyReasons":["generated-content-baked"]}}},{"id":"counter-reset-reversed-siblings-003__0__1-267","name":"counter-reset-reversed-siblings-003__0__1","properties":[{"type":"CounterIncrement","data":[{"name":"foo","value":-2}]}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-siblings-003__0-264"},"pseudos":{"before":{"properties":{"content":"\"2\""},"_text":"2","_lossy":true,"_lossyReasons":["generated-content-baked"]}}}]}"""

    @Test
    fun `text of a before or an after is a line`() {
        // Not a list, so no marker: the generated text alone fills the first box.
        // Nothing can escape from it, so there is no margin to be afraid of.
        assertNull(rootPlan(generatedOnly).fallbackReason)
        // The same page with a `<p>` below it: its margins are kept.
        val id = """"id":"counter-reset-reversed-siblings-003__0__1-267","""
        val p = generatedOnly.replace(id, id + """"meta":{"sourceTag":"p"},""")
        for (json in listOf(p, p.replace(""""before":""", """"after":"""))) {
            val plan = requireNotNull(rootPlan(json).plan)
            assertEquals(listOf(CollapsedMargin(0f, 0f), CollapsedMargin(16f, 0f)), plan.perChild)
            assertEquals(16f, plan.hoistBottomPx, 0f)
        }
        // A generated box out of the flow is no line: the first box may be empty.
        for (css in listOf(""""position":"absolute"""", """"float":"left"""", """"display":"none"""")) {
            val out = p.replace(""""content":"\"4\""""", """"content":"\"4\"",$css""")
            // Wave 60: not proved empty, so the paragraph's margin stays below it.
            val made = requireNotNull(rootPlan(out).plan)
            assertEquals(css, listOf(CollapsedMargin(0f, 0f), CollapsedMargin(16f, 0f)), made.perChild)
            assertEquals(css, 0f, made.hoistTopPx, 0f)
        }
    }

    @Test
    fun `the composition's list depth leaves the element itself out`() {
        val outer = roots(listInDivInList).single()
        // The outer list is at depth 1 (itself); a list below it at depth 2.
        assertFalse(UaBlockEdgeContext.above(outer, depth = 1).insideList)
        assertTrue(UaBlockEdgeContext.above(outer, depth = 2).insideList)
        // A plain box under one list.
        assertTrue(UaBlockEdgeContext.above(requireNotNull(outer.children)[2], depth = 1).insideList)
    }
}
