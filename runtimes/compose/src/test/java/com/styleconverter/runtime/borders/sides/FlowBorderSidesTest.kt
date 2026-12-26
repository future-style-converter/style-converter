package com.styleconverter.runtime.borders.sides

// Wave 58 (L6) — wire: the first frame of css-writing-modes/direction-upright-002.
// Every expectation is a frame of the reference picture, clockwise from the top.
// Swift twin: FlowBorderSidesTests.swift.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowBorderSidesTest {

    private val frame = SlotComposer.compose(IRDocumentDecoder.decode(WIRE)).single().properties

    /** The frame with another mode, direction and orientation (null: not declared). */
    private fun box(mode: String?, direction: String?, orientation: String? = "UPRIGHT"): List<IRProperty> {
        val own = listOf("WritingMode" to mode, "Direction" to direction, "TextOrientation" to orientation)
        return frame.filter { p -> own.none { it.first == p.type } } +
            own.mapNotNull { (type, word) -> word?.let { IRProperty(type, JsonPrimitive(it)) } }
    }

    private fun colours(properties: List<IRProperty>) = listOf("Top", "Right", "Bottom", "Left").joinToString(" ") { side ->
        val used = FlowBorderSides.physical(properties).last { it.type == "Border${side}Color" }
        used.data!!.jsonObject.getValue("original").jsonPrimitive.content
    }

    @Test
    fun `the sides follow the writing mode`() {
        // Upright letters make the used direction ltr, in the vertical modes only.
        assertEquals("orange aqua lime yellow", colours(frame))
        assertEquals("orange yellow lime aqua", colours(box("VERTICAL_LR", "RTL")))
        assertEquals("aqua orange yellow lime", colours(box(null, "RTL")))
        assertEquals("lime aqua orange yellow", colours(box("SIDEWAYS_RL", "RTL")))
        assertEquals("orange yellow lime aqua", colours(box("SIDEWAYS_LR", "RTL")))
        assertEquals("lime aqua orange yellow", colours(box("VERTICAL_RL", "RTL", null)))
    }

    @Test
    fun `a horizontal left to right box and a box without such names stay`() {
        val plain = box(null, null)
        assertSame(plain, FlowBorderSides.physical(plain))
        val physical = frame.filter { "Inline" !in it.type && "Block" !in it.type }
        assertSame(physical, FlowBorderSides.physical(physical))
    }

    @Test
    fun `the renderer reads the physical names`() {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        assertTrue(File(requireNotNull(dir), anchor).readText().contains("borders.sides.FlowBorderSides.physical("))
    }

    private companion object {
        const val WIRE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"BorderInlineStartColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBlockStartColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"BorderInlineEndColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"BorderBlockEndColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"UPRIGHT"},{"type":"Direction","data":"RTL"}],"meta":{"role":"ws-after"}}]}"""
    }
}
