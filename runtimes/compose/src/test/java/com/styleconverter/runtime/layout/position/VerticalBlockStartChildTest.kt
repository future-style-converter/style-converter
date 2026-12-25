package com.styleconverter.runtime.layout.position

// Wave 56 (lane L16, U3) — JVM pins for VerticalBlockStartChild on the wire of
// css-writing-modes/abs-pos-border-offset-003: a green 80 × 100 vertical-rl
// block, one child with transparent borders (10 / 15 / 20 / 25) around a
// 10 × 20 box, and an absolute 30 × 35 blue box inside the child.
// Swift twin: VerticalBlockStartChildTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.position.VerticalFlowStart.Corner
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalBlockStartChildTest {

    // Decode a declaration list exactly as the per-test IR spells it.
    private fun wire(declarations: String): List<IRProperty> =
        Json.parseToJsonElement("[$declarations]").jsonArray.map {
            IRProperty(it.jsonObject["type"]!!.jsonPrimitive.content, it.jsonObject["data"]!!)
        }

    private fun mode(keyword: String) = """{"type":"WritingMode","data":"$keyword"}"""
    private val rtl = """{"type":"Direction","data":"RTL"}"""

    // The green container; case 5 adds `direction: rtl`.
    private val green = wire(
        """${mode("VERTICAL_RL")},{"type":"Position","data":"RELATIVE"},
           {"type":"Width","data":{"type":"length","px":80}},
           {"type":"Height","data":{"type":"length","px":100}}""")

    // The absolute blue box: no inset on any side.
    private val blue = IRComponent("blue", "blue", wire("""{"type":"Position","data":"ABSOLUTE"}"""))
    private val inner = IRComponent("inner", "inner",
        wire("""{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":20}}"""))

    // The bordered child, by the mode (and direction) each case gives it.
    private fun child(declarations: String) =
        IRComponent("child", "child", wire(declarations), children = listOf(inner, blue))

    @Test
    fun `all six containers place their child at the right edge`() {
        for (own in listOf(mode("VERTICAL_LR"), mode("HORIZONTAL_TB"), "${mode("VERTICAL_LR")},$rtl")) {
            assertEquals(Corner(right = true, bottom = false),
                VerticalBlockStartChild.corner(green, listOf(child(own)), hasText = false))
        }
        // Case 5's container is rtl: its lines start at the bottom.
        assertEquals(Corner(right = true, bottom = true),
            VerticalBlockStartChild.corner(green + wire(rtl), listOf(child(mode("VERTICAL_LR"))), hasText = false))
        // Lines that run vertically fill the height, horizontal ones do not.
        assertTrue(VerticalBlockStartChild.fillsHeight(wire(mode("VERTICAL_LR"))))
        assertFalse(VerticalBlockStartChild.fillsHeight(wire(mode("HORIZONTAL_TB"))))
    }

    @Test
    fun `blue lands where Chrome paints it`() {
        // The child is 25 + 10 + 15 = 50 wide without blue in its flow, so it
        // starts at 30; before the fix it started at 0 and blue at 35 / 25.
        val childX = VerticalFlowStart.originPx(80, 25 + 10 + 15, atEnd = true)
        assertEquals(30, childX)
        // Case 0: after the 10-px block, at the top — Chrome (65, 10).
        assertEquals(65, childX + 25 + 10)
        // Cases 1-3: below the 20-px box, at the left — Chrome (55, 30).
        assertEquals(55 to 30, childX + 25 to 10 + 20)
        // Case 4: rtl lines start at the bottom of the 70-px content area —
        // Chrome's y is 45.
        assertEquals(45, 10 + VerticalFlowStart.originPx(100 - 10 - 20, 35, atEnd = true))
    }

    @Test
    fun `only the box this rule placed frees its absolute children`() {
        val box = child(mode("VERTICAL_LR"))
        assertNotNull(VerticalBlockStartChild.slotFor("child", box, blue))
        // Another owner, no owner, an in-flow child: the ordinary slot.
        assertNull(VerticalBlockStartChild.slotFor("other", box, blue))
        assertNull(VerticalBlockStartChild.slotFor(null, box, blue))
        assertNull(VerticalBlockStartChild.slotFor("child", box, inner))
    }

    @Test
    fun `shapes outside the rule keep their lane`() {
        val box = child(mode("VERTICAL_LR"))
        // Two in-flow children: the second would need the first one's extent.
        assertNull(VerticalBlockStartChild.corner(green, listOf(box, box), false))
        assertNull(VerticalBlockStartChild.corner(green, emptyList(), false))
        // Without an own mode the child is in the container's own flow.
        assertNull(VerticalBlockStartChild.corner(green, listOf(child("")), false))
        // A declared width, or text anywhere in the child.
        assertNull(VerticalBlockStartChild.corner(green, listOf(box.copy(
            properties = box.properties + wire("""{"type":"Width","data":{"type":"length","px":10}}"""))), false))
        assertNull(VerticalBlockStartChild.corner(green, listOf(box.copy(
            children = listOf(inner.copy(_text = "x")))), false))
        assertNull(VerticalBlockStartChild.corner(green, listOf(box), hasText = true))
        // A horizontal container.
        assertNull(VerticalBlockStartChild.corner(green.drop(1), listOf(box), false))
    }

    @Test
    fun `the renderer mounts both halves`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val src = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        assertTrue(src.contains(".VerticalBlockStartChild.mount(blockStartCorner,"))
        assertTrue(src.contains(".LocalOwner provides child.id"))
        assertTrue(src.contains(".LocalOwner.current, component, child)"))
    }
}
