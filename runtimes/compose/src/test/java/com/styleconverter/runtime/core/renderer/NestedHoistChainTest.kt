package com.styleconverter.runtime.core.renderer

// Wave 56, lane L12 (U2) — a nested block container refuses the parent's
// collapse plan only when it has a margin to let out (NestedHoistChain).
// Twin: swiftui NestedHoistChainTests.swift. Real wire: the opening run's IR of
// css-cascade/scope-implicit-005-print, names shortened, nothing else changed.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.spacing.CollapsedMargin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NestedHoistChainTest {

    /** The composed roots of one IR document. */
    private fun roots(json: String): List<IRComponent> =
        SlotComposer.compose(IRDocumentDecoder.decode(json))

    private val scopeImplicit = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-101","name":"r0","properties":[]},{"id":"c0__0-102","name":"c0__0","properties":[],"slot":{"parent":"r0-101"},"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c0__1-103","name":"c0__1","properties":[],"slot":{"parent":"r0-101"}},{"id":"c0__1__0-104","name":"c0__1__0","properties":[],"slot":{"parent":"c0__1-103"},"meta":{"sourceTag":"template"}},{"id":"c0__1__0__0-105","name":"c0__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c0__1__0-104"}}]}"""

    /** One nested child in the place of the corpus document's second one. */
    private fun withNested(child: String): IRComponent = roots(
        """{"irVersion":2,"minReaderVersion":2,"components":[""" +
            """{"id":"r","name":"r","properties":[]},""" +
            """{"id":"p","name":"p","properties":[],"text":"t","slot":{"parent":"r"},"meta":{"sourceTag":"p"}},""" +
            """{"id":"n","name":"n","properties":[],"slot":{"parent":"r"}},$child]}"""
    ).single()

    /** The `<p>` keeps its 16px on both sides; the margin-free chain adds 0. */
    @Test
    fun `scope-implicit-005 keeps the paragraph margins`() {
        val r = ComponentRenderer.blockCollapsePlanFor(roots(scopeImplicit).single(), true)
        assertNull(r.fallbackReason)
        val plan = requireNotNull(r.plan)
        // The p's top margin leaves through the open root edge.
        assertEquals(16f, plan.hoistTopPx, 0f)
        assertEquals(0f, plan.hoistBottomPx, 0f)
        // The gap between the paragraph and the square is one 16px margin.
        assertEquals(CollapsedMargin(0f, 0f), plan.perChild[0])
        assertEquals(CollapsedMargin(16f, 0f), plan.perChild[1])
    }

    /** Outside WPT capture the bail is untouched (the dark stage is pinned). */
    @Test
    fun `without the capture flag the old bail stands`() {
        val dark = ComponentRenderer.blockCollapsePlanFor(
            withNested("""{"id":"x","name":"x","properties":[{"type":"Height","data":{"type":"length","px":9}},{"type":"MarginTop","data":{"px":0}}],"slot":{"parent":"n"}}"""),
            false,
        )
        assertNull(dark.plan)
    }

    /** A nested paragraph DOES have a margin to let out: since wave 60 it is one set with the
     *  paragraph above, and the nested box does not paint it a second time (BlockMarginRun). */
    @Test
    fun `a nested margin joins its neighbour`() {
        val r = ComponentRenderer.blockCollapsePlanFor(
            withNested("""{"id":"x","name":"x","properties":[],"text":"t","slot":{"parent":"n"},"meta":{"sourceTag":"p"}}"""), true)
        val plan = requireNotNull(r.plan)
        assertEquals(listOf(CollapsedMargin(0f, 0f), CollapsedMargin(16f, 0f, ownsBands = true)), plan.perChild)
        assertEquals(16f, plan.hoistTopPx, 0f)
        assertEquals(16f, plan.hoistBottomPx, 0f)
    }

    /**
     * Nothing solid inside: the paragraph's bottom margin collapses through the
     * empty chain and leaves at the open bottom edge (CSS 2.1 §8.3.1; wave 58, L14).
     */
    @Test
    fun `an empty nested chain lets the paragraph margin out at the bottom`() {
        val r = ComponentRenderer.blockCollapsePlanFor(
            withNested("""{"id":"x","name":"x","properties":[],"slot":{"parent":"n"}}"""), true)
        val plan = requireNotNull(r.plan)
        assertEquals(16f, plan.hoistTopPx, 0f)
        assertEquals(16f, plan.hoistBottomPx, 0f)
        assertEquals(CollapsedMargin(0f, 0f), plan.perChild[1])
    }

    /** A solid first box shields the margin behind it on that edge only. */
    @Test
    fun `a margin behind a solid box does not reach the edge`() {
        val r = ComponentRenderer.blockCollapsePlanFor(
            withNested(
                """{"id":"x","name":"x","properties":[{"type":"Height","data":{"type":"length","px":9}}],"slot":{"parent":"n"}},""" +
                    """{"id":"y","name":"y","properties":[{"type":"Height","data":{"type":"length","px":9}},{"type":"MarginTop","data":{"px":5}}],"slot":{"parent":"n"}}"""
            ), true)
        assertNotNull(r.plan)
    }
}
