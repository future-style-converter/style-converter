package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * wave-56 lane L13 (U4) — `display: flow-root` is a margin barrier (css-display-3
 * §2.5; CSS 2.1 §8.3.1: a box that establishes a new BFC does not collapse
 * margins with its children). Swift twin: FlowRootTests.swift.
 *
 * Payload: css-display/display-flow-root-001 root 1, verbatim wave56-open — a
 * bordered div holding a flow-root (margin 20px 0) holding "x" (margin 20px 0).
 * Chrome's box is 98 px tall (1 + 20 + 20 + 16 + 20 + 20 + 1); the open gate
 * folded the inner pair away.
 *
 * SEEN RED: with `!flowRoot` dropped from BlockMarginCollapse.hoistGates both
 * barrier pins fail (the child's applied margins read 0/0).
 */
class FlowRootTest {

    /** display-flow-root-001's first bordered box with its subtree, verbatim; [display] swaps the keyword. */
    private fun flowRootBox(display: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        BOX1.replace("\"FLOW_ROOT\"", "\"$display\""))).single().children!!.single()

    @Test
    fun `a flow-root keeps its child's margins inside`() {
        for (display in listOf("FLOW_ROOT", "FLOW_ROOT_LIST_ITEM")) {
            val plan = ComponentRenderer.blockCollapsePlanFor(flowRootBox(display)).plan!!
            assertEquals(display, 0f, plan.hoistTopPx)                     // nothing escapes through the top edge
            assertEquals(display, 0f, plan.hoistBottomPx)                  // …nor the bottom edge
            assertEquals(display, 20f, plan.perChild.single().topPx)       // the child's own 20 stays, inside
            assertEquals(display, 20f, plan.perChild.single().bottomPx)
        }
    }

    @Test
    fun `a plain block still lets them through`() {
        // The control: the same tree with display: block collapses max(20, 20) = the block's own 20.
        val plan = ComponentRenderer.blockCollapsePlanFor(flowRootBox("BLOCK")).plan!!
        assertEquals(0f, plan.perChild.single().topPx)
        assertEquals(0f, plan.perChild.single().bottomPx)
    }

    @Test
    fun `only the two flow-root keywords are flow-roots`() {
        fun declared(k: String) = FlowRoot.isDeclared(flowRootBox(k).properties.map { it.type to it.data })
        assertEquals(listOf(true, true, false, false),
            listOf("FLOW_ROOT", "FLOW_ROOT_LIST_ITEM", "LIST_ITEM", "BLOCK").map(::declared))
        assertEquals(false, FlowRoot.isDeclared(emptyList()))
    }

    private companion object {
        /** css-display/display-flow-root-001 — root 1 and its subtree. */
        const val BOX1 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-flow-root-001__1-278","name":"wpt__css-display__display-flow-root-001__1","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"meta":{"role":"ws-after"}},{"id":"display-flow-root-001__0__0-279","name":"display-flow-root-001__0__0","properties":[{"type":"Display","data":"FLOW_ROOT"},{"type":"MarginTop","data":{"px":20}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":20}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-display__display-flow-root-001__1-278"},"meta":{"sourceTag":"span"}},{"id":"display-flow-root-001__0__0__0-280","name":"display-flow-root-001__0__0__0","properties":[{"type":"MarginTop","data":{"px":20}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":20}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"display-flow-root-001__0__0-279"},"text":"x"}]}"""
    }
}
