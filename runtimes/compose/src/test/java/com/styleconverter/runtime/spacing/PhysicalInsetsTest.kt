package com.styleconverter.runtime.spacing

// Wave 57 (lane L5, U2) — the room of a physical border or padding stays on its
// own side under `direction: rtl`. Wires of css-flexbox/abspos/
// abspos-autopos-htb-rtl (borders 5 / 10 / 15 / 20) and css-grid/abspos/
// descendant-static-position-002 (padding 2 / 4 / 6 / 1).
// `absolutePadding` and `padding` make unequal modifiers even for equal
// numbers (the rtl-awareness is part of the element), which is what these
// comparisons rest on. Swift twin: PhysicalInsetsTests.swift.

import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PhysicalInsetsTest {

    // Decode a declaration list exactly as the per-test IR spells it.
    private fun wire(declarations: String): List<IRProperty> =
        Json.parseToJsonElement("[$declarations]").jsonArray.map {
            IRProperty(it.jsonObject["type"]!!.jsonPrimitive.content, it.jsonObject["data"]!!)
        }

    private val rtl = """{"type":"Direction","data":"RTL"}"""

    // The used padding of a declaration list, sides already physical.
    private fun padding(declarations: String) =
        PaddingExtractor.extract(wire(declarations).map { it.type to it.data })

    @Test
    fun `the border band is reserved on the side the stroke is painted on`() {
        val sides = listOf("Top" to 5, "Right" to 10, "Bottom" to 15, "Left" to 20)
        val borders = wire(sides.joinToString(",") { (side, px) ->
            """{"type":"Border${side}Style","data":"SOLID"},{"type":"Border${side}Width","data":{"px":$px}}"""
        } + ",$rtl")
        val band = StyleApplier.borderContentInset(borders)
        assertEquals(Modifier.absolutePadding(left = 20.dp, top = 5.dp, right = 10.dp, bottom = 15.dp), band)
        // The old modifier: under rtl it kept 20 px free on the right.
        assertNotEquals(Modifier.padding(start = 20.dp, top = 5.dp, end = 10.dp, bottom = 15.dp), band)
    }

    @Test
    fun `padding stays on its declared side`() {
        val config = padding("""{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},
            {"type":"PaddingBottom","data":{"px":6}},{"type":"PaddingLeft","data":{"px":1}},$rtl""")
        assertEquals(Modifier.absolutePadding(left = 1.dp, top = 2.dp, right = 4.dp, bottom = 6.dp),
            PaddingApplier.apply(Modifier, config))
    }

    @Test
    fun `logical padding follows the direction`() {
        val start = """{"type":"PaddingInlineStart","data":{"px":7}}"""
        assertEquals(Modifier.absolutePadding(right = 7.dp), PaddingApplier.apply(Modifier, padding("$start,$rtl")))
        assertEquals(Modifier.absolutePadding(left = 7.dp), PaddingApplier.apply(Modifier, padding(start)))
    }
}
