package com.styleconverter.runtime.layout.position

// Wave 58 (L2 U10). Must fail with `shift` returning zero; the last test with
// the mount out of the renderer.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaddingBoxOriginTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun px(type: String, px: Int) = p(type, """{"px":$px}""")
    private val size = listOf(
        p("Width", """{"type":"length","px":100}"""), p("Height", """{"type":"length","px":100}"""))

    private fun shift(container: List<IRProperty>, vararg child: IRProperty): Pair<Float, Float> {
        val all = child.toList() + p("Position", "\"ABSOLUTE\"")
        return PaddingBoxOrigin.shift(container, all,
            PositionedAncestorAnchor.anchorGate(all.map { it.type to it.data }), isRtl = false)
    }

    /** wave57-final css-transforms/3d-rendering-context-and-z-ordering-001: both boxes. */
    @Test
    fun `an inset counts from the padding box`() {
        val box = listOf(p("Position", "\"RELATIVE\""), px("PaddingTop", 5))
        val (x, y) = shift(box, *size.toTypedArray(), px("Top", 0), px("Left", 0))
        assertEquals(0f, x, 0f)
        assertEquals(-5f, y, 0f)
    }

    @Test
    fun `each axis moves towards the edge its inset names`() {
        val pad = listOf(px("PaddingTop", 1), px("PaddingRight", 2), px("PaddingBottom", 3), px("PaddingLeft", 4))
        assertEquals(2f to 3f, shift(pad, *size.toTypedArray(), px("Right", 10), px("Bottom", 10)))
        assertEquals("the static axis stays", 0f to 3f, shift(pad, *size.toTypedArray(), px("Bottom", 10)))
        assertEquals("no inset at all", 0f to 0f, shift(pad, *size.toTypedArray()))
        assertEquals("over-constrained: the start wins", -4f to 0f,
            shift(pad, *size.toTypedArray(), px("Left", 0), px("Right", 0)))
        assertEquals("a stretched axis is left alone", 0f to 0f, shift(pad, px("Left", 0), px("Right", 0)))
    }

    /** Wave 59 (L1): css-anchor-position/anchor-position-multicol-002, its container and a fixed child. */
    @Test
    fun `a transform holds a fixed box too`() {
        val pad = listOf(px("PaddingTop", 5), px("PaddingRight", 6), px("PaddingBottom", 7), px("PaddingLeft", 8))
        val identity = """{"type":"functions","list":[{"fn":"matrix","a":1,"b":0,"c":0,"d":1,"e":0,"f":0}]}"""
        val fixed = size + listOf(px("Left", 144), px("Top", 5), p("Position", "\"FIXED\""))
        val config = PositionedAncestorAnchor.anchorGate(fixed.map { it.type to it.data })
        assertEquals(-8f to -5f, PaddingBoxOrigin.shift(pad + p("Transform", identity), fixed, config, isRtl = false))
        assertEquals(0f to 0f, PaddingBoxOrigin.shift(pad + p("Position", "\"RELATIVE\""), fixed, config, isRtl = false))
    }

    @Test
    fun `the renderer moves the child outside its own mount`() {
        val file = java.io.File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
        assertTrue(file.readText().contains("absposPaintOrder(child).then(toPaddingBox).then(mount)"))
    }
}
