package com.styleconverter.runtime.core.renderer

// Wave 57 (lane L5, U3) — the first line of a `vertical-rl` run stands at the
// right edge of its box. Wire: the six 70 px items of css-gaps/flex/
// flex-gap-decorations-031. Swift twin: VerticalRunEdgeTests.swift, which also
// draws one.

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.text.WritingModeValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalRunEdgeTest {

    // Decode a declaration list exactly as the per-test IR spells it.
    private fun wire(declarations: String): List<IRProperty> =
        Json.parseToJsonElement("[$declarations]").jsonArray.map {
            IRProperty(it.jsonObject["type"]!!.jsonPrimitive.content, it.jsonObject["data"]!!)
        }

    private val item = wire("""{"type":"Width","data":{"type":"length","px":70}},
        {"type":"Height","data":{"type":"length","px":50}},{"type":"WritingMode","data":"VERTICAL_RL"}""")

    @Test
    fun `a run in a declared width stands at the right`() {
        assertEquals(Modifier.fillMaxWidth().wrapContentWidth(AbsoluteAlignment.Right),
            VerticalRunEdge.modifier(WritingModeValue.VERTICAL_RL, item, wptCapture = true))
        // The dark stage keeps its committed picture.
        assertEquals(Modifier, VerticalRunEdge.modifier(WritingModeValue.VERTICAL_RL, item, wptCapture = false))
    }

    @Test
    fun `lr modes and boxes without a declared width stay`() {
        assertTrue(VerticalRunEdge.standsAtRight(WritingModeValue.SIDEWAYS_RL, item))
        assertFalse(VerticalRunEdge.standsAtRight(WritingModeValue.VERTICAL_LR, item))
        assertFalse(VerticalRunEdge.standsAtRight(WritingModeValue.SIDEWAYS_LR, item))
        // `width: auto` in a horizontal parent is as wide as the lines.
        assertFalse(VerticalRunEdge.standsAtRight(WritingModeValue.VERTICAL_RL, item.drop(1)))
        // `block-size` is the width of a vertical box.
        val logical = wire("""{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"BlockSize","data":{"type":"length","px":70}}""")
        assertTrue(VerticalRunEdge.standsAtRight(WritingModeValue.VERTICAL_RL, logical))
    }
}
