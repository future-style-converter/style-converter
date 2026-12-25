package com.styleconverter.runtime.layout.position

// Wave 57 (lane L5, U5) — css-writing-modes/abs-pos-border-offset-001 (36
// boxes) and -002 (its first 24): a bordered relative box, inside it one sized
// orange box with its own writing mode, inside that one absolute pink box
// without insets. The table holds where Chrome paints orange and pink,
// measured in the two reference pictures from the border box's corner.
// Swift twin: VerticalStartCornerTableTests.swift draws the same table.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalStartCornerTableTest {

    // "<container><child> <orange x,y> <pink x,y>"; `-` marks direction: rtl.
    private val chrome = """
        htb+htb+ 4,1 4,1; htb+htb- 4,1 19,1; htb+vlr+ 4,1 4,1; htb+vlr- 4,1 4,16
        htb+vrl+ 4,1 19,1; htb+vrl- 4,1 19,16; htb-htb+ 14,1 14,1; htb-htb- 14,1 29,1
        htb-vlr+ 19,1 19,1; htb-vlr- 19,1 19,16; htb-vrl+ 19,1 34,1; htb-vrl- 19,1 34,16
        vlr+htb+ 4,1 4,1; vlr+htb- 4,1 19,1; vlr+vlr+ 4,1 4,1; vlr+vlr- 4,1 4,16
        vlr+vrl+ 4,1 19,1; vlr+vrl- 4,1 19,16; vlr-htb+ 4,16 4,16; vlr-htb- 4,16 19,16
        vlr-vlr+ 4,11 4,11; vlr-vlr- 4,11 4,26; vlr-vrl+ 4,11 19,11; vlr-vrl- 4,11 19,26
        vrl+htb+ 9,1 9,1; vrl+htb- 9,1 24,1; vrl+vlr+ 14,1 14,1; vrl+vlr- 14,1 14,16
        vrl+vrl+ 14,1 29,1; vrl+vrl- 14,1 29,16; vrl-htb+ 9,16 9,16; vrl-htb- 9,16 24,16
        vrl-vlr+ 14,11 14,11; vrl-vlr- 14,11 14,26; vrl-vrl+ 14,11 29,11; vrl-vrl- 14,11 29,26
        htb+slr+ 4,1 4,16; htb+slr- 4,1 4,1; htb+srl+ 4,1 19,1; htb+srl- 4,1 19,16
        htb-slr+ 19,1 19,16; htb-slr- 19,1 19,1; htb-srl+ 19,1 34,1; htb-srl- 19,1 34,16
        vlr+slr+ 4,1 4,16; vlr+slr- 4,1 4,1; vlr+srl+ 4,1 19,1; vlr+srl- 4,1 19,16
        vlr-slr+ 4,11 4,26; vlr-slr- 4,11 4,11; vlr-srl+ 4,11 19,11; vlr-srl- 4,11 19,26
        vrl+slr+ 14,1 14,16; vrl+slr- 14,1 14,1; vrl+srl+ 14,1 29,1; vrl+srl- 14,1 29,16
        vrl-slr+ 14,11 14,26; vrl-slr- 14,11 14,11; vrl-srl+ 14,11 29,11; vrl-srl- 14,11 29,26
    """

    private val modes = mapOf(
        "htb" to "HORIZONTAL_TB", "vlr" to "VERTICAL_LR", "vrl" to "VERTICAL_RL",
        "slr" to "SIDEWAYS_LR", "srl" to "SIDEWAYS_RL")

    // Decode a declaration list exactly as the per-test IR spells it.
    private fun wire(declarations: String): List<IRProperty> =
        Json.parseToJsonElement("[$declarations]").jsonArray.map {
            IRProperty(it.jsonObject["type"]!!.jsonPrimitive.content, it.jsonObject["data"]!!)
        }

    // One box of the test: its flow-relative size, then its mode and direction.
    private fun flow(key: String) =
        """{"type":"WritingMode","data":"${modes.getValue(key.take(3))}"},
           {"type":"Direction","data":"${if (key.endsWith("-")) "RTL" else "LTR"}"}"""
    private fun size(inline: Int, block: Int) =
        """{"type":"InlineSize","data":{"px":$inline}},{"type":"BlockSize","data":{"px":$block}},"""

    private val pink = IRComponent("p", "p", wire(size(20, 15) + """{"type":"Position","data":"ABSOLUTE"}"""))
    private fun orange(key: String) = IRComponent("o", "o", wire(size(35, 30) + flow(key)), children = listOf(pink))
    private fun host(key: String) = wire(size(45, 40) + """{"type":"Position","data":"RELATIVE"},""" + flow(key))

    @Test
    fun `every box stands where Chrome paints it`() {
        val rows = chrome.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        assertEquals(60, rows.size)
        for (row in rows) {
            val (keys, wantOrange, wantPink) = row.split(' ')
            val (hostKey, childKey) = keys.take(4) to keys.drop(4)
            val hostVertical = !hostKey.startsWith("htb")
            val childVertical = !childKey.startsWith("htb")
            val child = orange(childKey)
            // The orange box: this rule's corner, or — in a horizontal host —
            // the Column, which starts at the right under rtl.
            val corner = VerticalBlockStartChild.corner(host(hostKey), listOf(child), hasText = false)
            assertEquals(row, hostVertical, corner != null)
            val at = corner ?: VerticalFlowStart.Corner(right = hostKey.endsWith("-"), bottom = false)
            val (hw, hh) = if (hostVertical) 40 to 45 else 45 to 40
            val (cw, ch) = if (childVertical) 30 to 35 else 35 to 30
            // 4 and 1: the left and top border, physical under rtl (U2).
            val ox = 4 + VerticalFlowStart.originPx(hw, cw, at.right)
            val oy = 1 + VerticalFlowStart.originPx(hh, ch, at.bottom)
            assertEquals(row, wantOrange, "$ox,$oy")
            // The sized child is never stretched to the host's height.
            assertEquals(row, false, VerticalBlockStartChild.fillsHeight(child.properties))
            // The pink box: the empty sized vertical box gives its own corner.
            val own = VerticalFlowStart.staticCorner(child.properties, 0, false)
            assertEquals(row, childVertical, own != null)
            val from = own ?: VerticalFlowStart.Corner(right = childKey.endsWith("-"), bottom = false)
            val (pw, ph) = if (childVertical) 15 to 20 else 20 to 15
            assertEquals(row, wantPink, "${ox + VerticalFlowStart.originPx(cw, pw, from.right)}," +
                "${oy + VerticalFlowStart.originPx(ch, ph, from.bottom)}")
        }
    }

    @Test
    fun `an empty sized box gives its corner to everybody, a filled one only to its owner`() {
        val box = orange("vrl+")
        assertNotNull(VerticalBlockStartChild.slotFor(null, box, pink))
        // In-flow content or text moves the static position off the corner.
        val inner = IRComponent("i", "i", wire(size(10, 10).trimEnd(',')))
        assertNull(VerticalBlockStartChild.slotFor(null, box.copy(children = listOf(inner, pink)), pink))
        assertNull(VerticalBlockStartChild.slotFor(null, box.copy(_text = "x"), pink))
        // A second absolute box is not content.
        assertNotNull(VerticalBlockStartChild.slotFor(null, box.copy(children = listOf(pink, pink)), pink))
        // An inset hands the box to the inset anchoring.
        val inset = pink.copy(properties = pink.properties + wire("""{"type":"Left","data":{"px":0}}"""))
        assertNull(VerticalBlockStartChild.slotFor(null, box, inset))
        // One axis open, a positioned container, a flex container: other lanes.
        assertNull(VerticalFlowStart.staticCorner(box.properties.filterNot { it.type == "BlockSize" }, 0, false))
        for (other in listOf("""{"type":"Position","data":"ABSOLUTE"}""", """{"type":"Display","data":"FLEX"}""")) {
            assertNull(VerticalFlowStart.staticCorner(box.properties + wire(other), 0, false))
        }
    }

    @Test
    fun `a sized child with content and an absolute box keeps its lane`() {
        val inner = IRComponent("i", "i", wire(size(10, 10).trimEnd(',')))
        val box = orange("vlr+")
        assertNull(VerticalBlockStartChild.corner(host("vrl+"), listOf(box.copy(children = listOf(inner, pink))), false))
        // Without the absolute box nothing has to stand behind the content.
        assertNotNull(VerticalBlockStartChild.corner(host("vrl+"), listOf(box.copy(children = listOf(inner))), false))
        // A width alone leaves the other axis unknown.
        assertNull(VerticalBlockStartChild.corner(host("vrl+"),
            listOf(box.copy(properties = box.properties.filterNot { it.type == "InlineSize" })), false))
    }

    @Test
    fun `an ltr container inside an rtl one is laid out from the left`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val src = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        assertTrue(src.contains("if (direction == TextStyleApplier.DirectionMode.RTL || turnsBackToLtr) {"))
    }
}
