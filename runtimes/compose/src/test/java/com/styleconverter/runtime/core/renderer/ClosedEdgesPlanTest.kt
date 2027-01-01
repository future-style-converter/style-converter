package com.styleconverter.runtime.core.renderer

// Wave 58 (L9 U6, U7) — a container that lets no margin out still has a collapse
// plan for its children: its own margin does not matter then, and an inline-block
// is such a container. Twin: swiftui ClosedEdgesPlanTests.swift. Real wire, names
// shortened, some declarations left out.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.spacing.CollapsedMargin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ClosedEdgesPlanTest {

    private fun plan(rootProps: String, children: String, wpt: Boolean = true, isItem: Boolean = false, tag: String = "div") =
        ComponentRenderer.blockCollapsePlanFor(SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[
                {"id":"r","name":"r","properties":[$rootProps],"meta":{"sourceTag":"$tag"}},$children]}"""))[0], wpt, isItem = isItem)

    private val em = """{"original":{"v":1,"u":"EM"}}"""
    private val margins = """{"type":"MarginTop","data":$em},{"type":"MarginBottom","data":$em}"""
    private fun border(edge: String) =
        """{"type":"Border${edge}Width","data":{"px":1}},{"type":"Border${edge}Style","data":"SOLID"}"""

    /** css-counter-styles/disclosure-styles: a list and a paragraph in a bordered div. */
    private val prose = """
        {"id":"u","name":"u","properties":[],"slot":{"parent":"r"},"meta":{"sourceTag":"ul"}},
        {"id":"l","name":"l","properties":[],"slot":{"parent":"u"},"text":"closed ltr","meta":{"sourceTag":"li"}},
        {"id":"p","name":"p","properties":[],"slot":{"parent":"r"},"text":"closed ltr","meta":{"sourceTag":"p"}}"""

    @Test
    fun `a bordered parent's own em margin does not cost the children theirs`() {
        val plan = requireNotNull(plan("$margins,${border("Top")},${border("Bottom")}", prose).plan)
        assertEquals(listOf(CollapsedMargin(16f, 0f), CollapsedMargin(16f, 16f)), plan.perChild)
        assertEquals(0f, plan.hoistTopPx, 0f)
        assertEquals(0f, plan.hoistBottomPx, 0f)
    }

    /** Wave 60: 1em is 16px (ComputedLengths), so the open bottom edge can be judged:
     *  the paragraph's 16px leaves through it and meets the box's own 16px. */
    @Test
    fun `with one open edge the em margin is known`() {
        val open = requireNotNull(plan("$margins,${border("Top")}", prose).plan)
        assertEquals(listOf(CollapsedMargin(16f, 0f), CollapsedMargin(16f, 0f)), open.perChild)
        assertEquals(0f, open.hoistTopPx, 0f)
        assertEquals(0f, open.hoistBottomPx, 0f)
    }

    /** css-cascade/scope-pseudo-element, the third box: a list in an inline-block. */
    @Test
    fun `an inline-block keeps its children's margins inside`() {
        val list = prose.substringBeforeLast(",\n        {\"id\":\"p\"")
        val plan = requireNotNull(plan("""{"type":"Display","data":"INLINE_BLOCK"}""", list).plan)
        assertEquals(listOf(CollapsedMargin(16f, 16f)), plan.perChild)
        assertEquals(0f, plan.hoistTopPx, 0f)
        assertEquals(0f, plan.hoistBottomPx, 0f)
    }

    /** Wave 63: a flex or grid item and a table cell are formatting contexts by where they stand (css-flexbox-1 §4, css-grid-2 §6,
     *  CSS 2.1 §9.4.1). `overflow: clip` is none, so the ground of such an item ended at the paragraph in it. */
    @Test
    fun `an item and a cell keep their children's margins inside, with overflow clip too`() {
        val clip = """{"type":"OverflowX","data":"CLIP"},{"type":"OverflowY","data":"CLIP"}"""
        fun edges(props: String, isItem: Boolean = false, tag: String = "div") = requireNotNull(plan(props, prose, isItem = isItem, tag = tag).plan)
            .let { listOf(it.hoistTopPx, it.hoistBottomPx, it.perChild.first().topPx, it.perChild.last().bottomPx) }
        val (inside, outside) = listOf(0f, 0f, 16f, 16f) to listOf(16f, 16f, 0f, 0f)
        assertEquals(outside, edges(clip))
        assertEquals(inside, edges(clip, isItem = true))
        assertEquals(inside, edges("", isItem = true))
        assertEquals(inside, edges(clip, tag = "td"))
        assertEquals(inside, edges("""{"type":"Display","data":"TABLE_CELL"}"""))
    }
}
