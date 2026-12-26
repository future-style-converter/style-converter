package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 58 (lane L1): a scroller does not cut a fixed box that stands at its corner. Twin: SwiftUI FixedFirstInScrollerTests.swift. */
class FixedFirstInScrollerTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private val nested = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__position-fixed-scroll-nested-fixed__0-185","name":"wpt__css-position__position-fixed-scroll-nested-fixed__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"role":"ws-after"}},
        {"id":"position-fixed-scroll-nested-fixed__0__0-186","name":"position-fixed-scroll-nested-fixed__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-position__position-fixed-scroll-nested-fixed__0-185"},"meta":{"role":"ws-after"}},
        {"id":"position-fixed-scroll-nested-fixed__0__1-187","name":"position-fixed-scroll-nested-fixed__0__1","properties":[{"type":"Height","data":{"type":"length","px":500}}],"slot":{"parent":"wpt__css-position__position-fixed-scroll-nested-fixed__0-185"}},
        {"id":"wpt__css-position__position-fixed-scroll-nested-fixed__1-188","name":"wpt__css-position__position-fixed-scroll-nested-fixed__1","properties":[{"type":"Height","data":{"type":"length","px":5000}}]}
        ]}
    """.trimIndent()

    @Test
    fun `the fixed box becomes the root after the scroller`() {
        val before = roots(nested)
        val after = PagePlacement.rewrite(before)
        assertEquals(listOf(before[0].id, before[0].children!![0].id, before[1].id), after.map { it.id })
        // The scroller keeps its other child, and the box is still at its static position.
        assertEquals(listOf(before[0].children!![1]), after[0].children)
        assertEquals(false, CanvasRootHoist.hasAnyInset(after[1].properties))
    }

    @Test
    fun `a transformed scroller contains the box and cuts it`() {
        val doc = nested.replaceFirst("""{"type":"Position","data":"FIXED"}""",
            """{"type":"Position","data":"FIXED"},{"type":"Transform","data":{"type":"functions","list":[]}}""")
        assertEquals(roots(doc), FixedFirstInScroller.rewrite(roots(doc)))
    }
}
