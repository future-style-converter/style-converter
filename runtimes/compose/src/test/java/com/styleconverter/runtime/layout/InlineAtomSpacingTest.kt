package com.styleconverter.runtime.layout

// Wave 57 L15 U4 — a space stands between two boxes of a line only when the
// source has one (CSS 2.1 §9.2.2.1). Twin: InlineAtomSpacingTests.swift, same rows.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.position.RtlOverflowStart
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InlineAtomSpacingTest {

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(id: String, role: String? = null, vararg props: IRProperty) =
        IRComponent(id = id, name = id, properties = props.toList(), role = role)
    private val abs = prop("Position", "\"ABSOLUTE\"")

    /** The three children of anchor-position-005's 200px box, roles off the wire. */
    private val row005 = listOf(box("0"), box("1", "ws-after"), box("2", null, abs))

    private fun pack(widths: List<Double>, height: Double, spaces: List<Boolean>, width: Double) =
        InlineBlockAtom.rootRowPlan(widths, widths.map { height }, width, UAWidgetIntrinsics.ATOM_GAP_PX,
            spaceAfter = spaces)

    @Test
    fun `anchor-position-005 - two touching 100px boxes fill a 200px line`() {
        val spaces = InlineAtomSpacing.after(row005)
        assertEquals(listOf(false, true, false), spaces)
        val plan = pack(listOf(100.0, 100.0), 50.0, spaces.take(2), 200.0)
        // One row, the second box flush against the first.
        assertEquals(listOf(0.0, 100.0), plan.xPx)
        assertEquals(plan.yPx[0], plan.yPx[1], 0.0)
        assertEquals(54.0, plan.heightPx, 0.0)
        // The old answer (a space after every box) broke the line.
        assertEquals(108.0, pack(listOf(100.0, 100.0), 50.0, emptyList(), 200.0).heightPx, 0.0)
    }

    @Test
    fun `a written space still counts, per pair`() {
        val spaces = InlineAtomSpacing.after(listOf(box("a", "ws-after"), box("b"), box("c")))
        assertEquals(listOf(0.0, 14.5, 24.5), pack(listOf(10.0, 10.0, 10.0), 10.0, spaces, 200.0).xPx)
    }

    @Test
    fun `an out-of-flow box between two atoms does not hide the space behind it`() {
        val spaced = listOf(box("a"), box("x", "ws-after", abs), box("b"))
        assertEquals(true, InlineAtomSpacing.after(spaced)[0])
        // In-flow siblings are not looked through.
        assertEquals(false, InlineAtomSpacing.after(listOf(box("a"), box("b", "ws-after")))[0])
    }

    @Test
    fun `anchor-position-005 - the rtl box keeps its left edge in an ltr container`() {
        val wire = listOf(prop("Width", """{"type":"length","px":200}"""), prop("Direction", "\"RTL\""),
            prop("Position", "\"STATIC\""), prop("MarginLeft", """{"px":0}"""))
        assertEquals(200f, RtlOverflowStart.widthPx(wire, containerRtl = false)!!, 0f)
        // 200 in 100: the width modifier took 100 off the left.
        assertEquals(100, RtlOverflowStart.shiftPx(200, 100))
        assertEquals(0, RtlOverflowStart.shiftPx(90, 100))
        // An rtl container, an ltr box, an absolute box and a margin keep the old placement.
        assertNull(RtlOverflowStart.widthPx(wire, containerRtl = true))
        assertNull(RtlOverflowStart.widthPx(wire.filter { it.type != "Direction" }, false))
        assertNull(RtlOverflowStart.widthPx(wire + abs, false))
        assertNull(RtlOverflowStart.widthPx(wire + prop("MarginLeft", """{"px":5}"""), false))
    }
}
