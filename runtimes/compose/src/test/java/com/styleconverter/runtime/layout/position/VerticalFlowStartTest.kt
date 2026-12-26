package com.styleconverter.runtime.layout.position

// Wave 56 (lane L16, U5a) — JVM pins for VerticalFlowStart on the wires of
// css-text-decor/text-decoration-inset-012 (vertical-rl) and -013
// (sideways-lr): a relative 160 × 320 block holding one absolute heading.
// Swift twin: VerticalFlowStartTests.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.position.VerticalFlowStart.Corner
import com.styleconverter.runtime.typography.text.WritingModeValue
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalFlowStartTest {

    // Decode a declaration list exactly as the per-test IR spells it.
    private fun wire(declarations: String): List<IRProperty> =
        Json.parseToJsonElement("[$declarations]").jsonArray.map {
            IRProperty(it.jsonObject["type"]!!.jsonPrimitive.content, it.jsonObject["data"]!!)
        }

    // The two containers, verbatim apart from their colour.
    private fun container(mode: String) = wire(
        """{"type":"Position","data":"RELATIVE"},
           {"type":"Width","data":{"type":"length","original":{"v":10,"u":"EM"}}},
           {"type":"Height","data":{"type":"length","original":{"v":20,"u":"EM"}}},
           {"type":"WritingMode","data":"$mode"}""")

    // The heading's position, verbatim: absolute, no inset on any side.
    private val heading = wire("""{"type":"Position","data":"ABSOLUTE"}""")

    @Test
    fun `inset-012 starts top right, inset-013 bottom left`() {
        assertEquals(Corner(right = true, bottom = false), VerticalFlowStart.containerCorner(container("VERTICAL_RL"), 0, false))
        assertEquals(Corner(right = false, bottom = true), VerticalFlowStart.containerCorner(container("SIDEWAYS_LR"), 0, false))
        assertTrue(VerticalFlowStart.isStatic(heading))
    }

    @Test
    fun `the heading's ink lands on the reference's columns`() {
        // The heading: one 40-px line (32 px at 1.25) between 21.44-px margins,
        // measured as an 83 × 306 box; the container starts at (16, 88).
        val (w, h) = 83 to 306
        // -012: box right edge at 176, so the line spans 115…155. The
        // reference's glyphs are at x 116…148 inside it, from y 88 down.
        val x12 = 16 + VerticalFlowStart.originPx(160, w, atEnd = true)
        assertEquals(93, x12)
        assertEquals(114, x12 + 21)
        assertEquals(88, 88 + VerticalFlowStart.originPx(320, h, atEnd = false))
        // -013: the line starts 21 px in from the left (reference 43…74 inside
        // 37…77) and ends at the block's bottom edge, y 408 (reference 407).
        assertEquals(16, 16 + VerticalFlowStart.originPx(160, w, atEnd = false))
        assertEquals(408, 88 + VerticalFlowStart.originPx(320, h, atEnd = true) + h)
    }

    @Test
    fun `every mode and direction has its own corner`() {
        val c = VerticalFlowStart::corner
        assertEquals(Corner(true, false), c(WritingModeValue.VERTICAL_RL, false))
        assertEquals(Corner(true, true), c(WritingModeValue.VERTICAL_RL, true))
        assertEquals(Corner(false, false), c(WritingModeValue.VERTICAL_LR, false))
        assertEquals(Corner(false, true), c(WritingModeValue.VERTICAL_LR, true))
        assertEquals(Corner(true, false), c(WritingModeValue.SIDEWAYS_RL, false))
        // sideways-lr reads upwards, so its two directions are the other way.
        assertEquals(Corner(false, true), c(WritingModeValue.SIDEWAYS_LR, false))
        assertEquals(Corner(false, false), c(WritingModeValue.SIDEWAYS_LR, true))
        assertNull(c(WritingModeValue.HORIZONTAL_TB, false))
    }

    @Test
    fun `containers outside the rule keep their lane`() {
        val vrl = container("VERTICAL_RL")
        // An in-flow child or own text moves the static position off the corner.
        assertNull(VerticalFlowStart.containerCorner(vrl, 1, false))
        assertNull(VerticalFlowStart.containerCorner(vrl, 0, true))
        // Flex and grid place their absolute children themselves.
        assertNull(VerticalFlowStart.containerCorner(vrl + wire("""{"type":"Display","data":"FLEX"}"""), 0, false))
        assertNull(VerticalFlowStart.containerCorner(vrl + wire("""{"type":"Display","data":"GRID"}"""), 0, false))
        // No declared height: the bottom edge is not known.
        assertNull(VerticalFlowStart.containerCorner(vrl.filterNot { it.type == "Height" }, 0, false))
        // A horizontal container never enters.
        assertNull(VerticalFlowStart.containerCorner(container("HORIZONTAL_TB"), 0, false))
        // One declared inset hands the child to the inset anchoring.
        assertFalse(VerticalFlowStart.isStatic(heading + wire("""{"type":"Top","data":{"px":0}}""")))
        assertFalse(VerticalFlowStart.isStatic(wire("""{"type":"Position","data":"RELATIVE"}""")))
    }

    @Test
    fun `the positioned branch mounts it`() {
        val src = source("core/renderer/ComponentRenderer.kt")
        assertTrue(src.contains("RenderAbsoluteChild(child, verticalFlowStart,"))
        assertTrue(src.contains("VerticalFlowStart.mount(flowStart)"))
        // Physical placement: an rtl container must not mirror it again.
        assertFalse(source("layout/position/VerticalFlowStart.kt").contains("placeRelative"))
    }

    // The runtime source, found by walking up to the repo root.
    private fun source(rel: String): String {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/$rel"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }
}
