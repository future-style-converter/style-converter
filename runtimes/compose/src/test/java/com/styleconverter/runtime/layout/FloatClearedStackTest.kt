package com.styleconverter.runtime.layout

// Wave 58 (L33 U2) — floats that also clear, then an auto-width formatting
// context (CSS 2.1 §9.5, §9.5.2). The literal is the wave57-final document of
// CSS2/floats-clear/floats-bfc-003 verbatim, ids shortened to c0…c7 as in
// FloatClearanceWireTest. Twin: FloatClearedStackTests.swift.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FloatClearedStackTest {

    private fun plan(doc: String) =
        FloatClearance.resolve(SlotComposer.compose(IRDocumentDecoder.decode(doc))[1])

    private fun swapped(from: String, to: String): String {
        assert(from in DOC) { "the literal no longer holds $from" }
        return DOC.replace(from, to)
    }

    @Test
    fun `floats-bfc-003 - the context is as narrow as the widest float beside it`() {
        // 300px box: float 100x25, float 200x25 (clear: left, so below it), then
        // the context with two 100x50 floats. Beside the first float alone it
        // would be 200 wide and 50 tall and would meet the second one; so 100
        // wide, its own floats wrap, 100 tall, at x 200.
        val p = plan(DOC)
        assertEquals(setOf("c2"), p?.stacks?.keys)
        val shape = p!!.stacks.getValue("c2")
        assertEquals(FloatStackSolution(listOf(0.0, 0.0, 200.0), listOf(0.0, 25.0, 0.0), 100.0), shape.solved)
        assertEquals("c5", p.wrapRow)
        // The margins around the container are not this plan's.
        assertEquals(emptySet<String>(), p.scopeIds)
        // Laid out in device px, the container as tall as the context.
        val placed = FloatAvoidPlan.place(shape, listOf(200.0, 400.0), listOf(50.0, 50.0), 600.0, 200.0, 2.0)
        assertEquals(listOf(0.0, 0.0, 400.0), placed.x)
        assertEquals(listOf(0.0, 50.0, 0.0), placed.y)
        assertEquals(200.0, placed.height, 0.0)
    }

    @Test
    fun `a context too wide for the gap goes below the float`() {
        // The second float is 250 wide: 50px are left and a 100px float inside
        // the context does not fit there. Below both floats it has all 300.
        val p = plan(swapped(""""id":"c4","name":"c4","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"length","px":200}}""",
            """"id":"c4","name":"c4","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"length","px":250}}"""))
        assertEquals(FloatStackSolution(listOf(0.0, 0.0, 0.0), listOf(0.0, 25.0, 50.0), 300.0), p?.stacks?.get("c2")?.solved)
    }

    @Test
    fun `shapes the px arithmetic cannot prove refuse`() {
        // A positioned container paints away from its slot (§9.4.3).
        assertNull(plan(swapped(""""id":"c2","name":"c2","properties":[""", """"id":"c2","name":"c2","properties":[{"type":"Position","data":"RELATIVE"},""")))
        // The context has a width of its own, or a padding band.
        assertNull(plan(swapped(""""id":"c5","name":"c5","properties":[""", """"id":"c5","name":"c5","properties":[{"type":"Width","data":{"type":"length","px":100}},""")))
        assertNull(plan(swapped(""""id":"c5","name":"c5","properties":[""", """"id":"c5","name":"c5","properties":[{"type":"PaddingLeft","data":{"px":5}},""")))
        // A percentage float.
        assertNull(plan(swapped(""""id":"c3","name":"c3","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}}""",
            """"id":"c3","name":"c3","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"percentage","value":50}}""")))
    }

    private companion object {
        private const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"c0","name":"c0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c1","name":"c1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}]},{"id":"c2","name":"c2","properties":[{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginLeft","data":{"px":-200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"c1"}},{"id":"c3","name":"c3","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":25}}],"slot":{"parent":"c2"},"meta":{"role":"ws-after"}},{"id":"c4","name":"c4","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":25}}],"slot":{"parent":"c2"},"meta":{"role":"ws-after"}},{"id":"c5","name":"c5","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c2"}},{"id":"c6","name":"c6","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"c5"},"meta":{"role":"ws-after"}},{"id":"c7","name":"c7","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"c5"}}]}"""
    }
}
