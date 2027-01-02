package com.styleconverter.runtime.sizing

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.variables.ContainingBlock
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 64: `height: 50%` of a block that does not stand first counts from its parent, not from the room that is left. */
class StackedPercentHeightTest {
    private fun share(percent: Int, type: String = "Height") = """{"type":"$type","data":{"type":"percentage","value":$percent}}"""
    private fun px(value: Int) = """{"type":"Height","data":{"type":"length","px":$value}}"""
    private fun word(type: String, word: String) = """{"type":"$type","data":"$word"}"""

    private fun parent(own: String, vararg children: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"p","name":"p","properties":[$own]}${
            children.mapIndexed { i, c -> """,{"id":"c$i","name":"c$i","properties":[$c],"slot":{"parent":"p"}}""" }.joinToString("")}]}""")).first()

    private fun of(own: String, vararg children: String, around: Float? = 600f) =
        parent(own, *children).let { StackedPercentHeight.of(it, it.properties, ContainingBlock(heightPx = around), wptCaptureMode = true) }

    @Test
    fun `the second half is half of the parent`() {
        assertEquals(StackedPercentHeight(setOf("c1"), false), of(px(400), share(50), share(50)))
        // A share of a parent that is itself a share.
        assertEquals(StackedPercentHeight(setOf("c1"), false), of(share(100), share(50), share(50)))
    }

    @Test
    fun `more than the whole flows over`() {
        assertEquals(StackedPercentHeight(setOf("c0", "c1", "c2"), true), of(px(400), share(50), share(50), share(50)))
        assertEquals("a clip lays out by its own rules", StackedPercentHeight(setOf("c1", "c2"), false),
            of(px(400) + "," + word("OverflowX", "HIDDEN") + "," + word("OverflowY", "HIDDEN"), share(50), share(50), share(50)))
    }

    @Test
    fun `nothing to do`() {
        val none = StackedPercentHeight.NONE
        assertEquals("one block", none, of(px(400), share(50)))
        assertEquals("no shares", none, of(px(400), px(50), px(50)))
        assertEquals("an unknown height", none, of("", share(50), share(50)))
        assertEquals("a parent of unknown height", none, of(share(100), share(50), share(50), around = null))
        assertEquals("a row", none, of(px(400) + "," + word("Display", "FLEX"), share(50), share(50)))
        assertEquals("floats", none, of(px(400), share(50) + "," + word("Float", "LEFT"), share(50)))
        assertEquals("an absolute box is no second block", none, of(px(400), share(50), share(50) + "," + word("Position", "ABSOLUTE")))
    }

    @Test
    fun `a share as px`() {
        val child = parent(px(400), share(25) + "," + share(50, "MinHeight") + "," + share(50, "Width")).children!!.single()
        val got = StackedPercentHeight.inPx(child.properties, 400f).associate { it.type to it.data.toString() }
        assertEquals("""{"type":"length","px":100.0}""", got["Height"])
        assertEquals("""{"type":"length","px":200.0}""", got["MinHeight"])
        assertEquals("""{"type":"percentage","value":50}""", got["Width"])
    }
}
