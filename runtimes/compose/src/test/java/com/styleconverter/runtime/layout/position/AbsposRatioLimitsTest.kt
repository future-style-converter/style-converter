package com.styleconverter.runtime.layout.position

// Wave 57 L15 U3 — a min/max size is carried through the aspect-ratio to a
// stretched axis (css-sizing-4 §4.4). Twin: AbsposRatioLimitsTests.swift, same rows.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class AbsposRatioLimitsTest {

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun last(p: List<IRProperty>, type: String) = p.last { it.type == type }.data.toString()

    @Test
    fun `abspos-021 - max-height limits the stretched width too`() {
        // The child's wire verbatim; its parent is 200 px wide and 0 px high.
        val wire = listOf(
            prop("Position", "\"ABSOLUTE\""),
            prop("Top", """{"px":0}"""), prop("Right", """{"px":0}"""),
            prop("Bottom", """{"px":0}"""), prop("Left", """{"px":0}"""),
            prop("MaxHeight", """{"type":"length","px":100}"""),
            prop("AspectRatio", """{"ratio":{"w":1,"h":1},"normalizedRatio":1}"""),
        )
        val out = AbsposInsetStretch.inject(wire, ContainingBlock(200f, 0f))
        // Without the limit both read 200 and the sizing step cut only the height.
        assertEquals("""{"type":"length","px":100.0}""", last(out, "Width"))
        assertEquals("""{"type":"length","px":100.0}""", last(out, "Height"))
        // A percentage limit is not honest px here: the old answer stays.
        val percent = wire.map { if (it.type == "MaxHeight") prop("MaxHeight", """{"type":"percentage","value":50}""") else it }
        assertEquals("""{"type":"length","px":200.0}""", last(AbsposInsetStretch.inject(percent, ContainingBlock(200f, 0f)), "Width"))
    }

    /** All four insets 0 (or no left/right pair) in a cb, ratio 2. */
    private fun resolve(cbW: Double, cbH: Double, pairW: Boolean, limits: AbsposRatioLimits, ratio: Double? = 2.0) =
        AbsposInsetStretch.resolve(cbW, cbH, 0.0, if (pairW) 0.0 else null, 0.0, 0.0,
            null, null, false, false, ratio, false, limits)

    @Test
    fun `each limit on a stretched width`() {
        fun w(l: AbsposRatioLimits) = resolve(200.0, 500.0, true, l)
        assertEquals(AbsposInsetStretch.Resolved(200.0, 100.0), w(AbsposRatioLimits.NONE))
        assertEquals(AbsposInsetStretch.Resolved(160.0, 80.0), w(AbsposRatioLimits(maxH = 80.0)))
        assertEquals(AbsposInsetStretch.Resolved(240.0, 120.0), w(AbsposRatioLimits(minH = 120.0)))
        assertEquals(AbsposInsetStretch.Resolved(150.0, 75.0), w(AbsposRatioLimits(maxW = 150.0)))
        // The axis's own minimum beats a maximum carried over from the other axis.
        assertEquals(AbsposInsetStretch.Resolved(180.0, 90.0), w(AbsposRatioLimits(minW = 180.0, maxH = 80.0)))
    }

    @Test
    fun `each limit on a stretched height`() {
        // No left/right pair: the height stretches and the width derives.
        fun h(l: AbsposRatioLimits) = resolve(500.0, 100.0, false, l)
        assertEquals(AbsposInsetStretch.Resolved(200.0, 100.0), h(AbsposRatioLimits.NONE))
        assertEquals(AbsposInsetStretch.Resolved(120.0, 60.0), h(AbsposRatioLimits(maxW = 120.0)))
        assertEquals(AbsposInsetStretch.Resolved(300.0, 150.0), h(AbsposRatioLimits(minW = 300.0)))
        assertEquals(AbsposInsetStretch.Resolved(80.0, 40.0), h(AbsposRatioLimits(maxH = 40.0)))
    }

    @Test
    fun `no ratio or an author size - nothing is carried`() {
        // Without a ratio each axis is cut by the sizing step alone.
        assertEquals(AbsposInsetStretch.Resolved(200.0, 500.0),
            resolve(200.0, 500.0, true, AbsposRatioLimits(maxH = 80.0), ratio = null))
        // An author width is not automatic: `width: 100px; max-height: 20px`
        // keeps 100 wide, and the height derives from it as before.
        val authored = AbsposInsetStretch.resolve(300.0, 300.0, null, null, 0.0, 0.0,
            100.0, null, true, false, 2.0, false, AbsposRatioLimits(maxH = 20.0))
        assertEquals(AbsposInsetStretch.Resolved(null, 50.0), authored)
    }
}
