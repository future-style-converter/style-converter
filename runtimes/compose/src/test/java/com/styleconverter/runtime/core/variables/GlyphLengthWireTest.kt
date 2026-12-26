package com.styleconverter.runtime.core.variables

// Wave 58 (L5 U4) — `ch` insets and paddings, on the declarations of
// css-writing-modes/available-size-001 (tools/titan/runs/wave57-final).
// Swift twin: RelativeInsetWireTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GlyphLengthWireTest {

    private fun prop(type: String, data: String) = IRProperty(type, Json.parseToJsonElement(data))

    private fun px(p: IRProperty): Double? = ((p.data as? JsonObject)?.get("px") as? JsonPrimitive)?.double

    /** The box: 20 px monospace, one `ch` of padding above and below. */
    private val box = listOf(
        prop("FontFamily", """["monospace"]"""),
        prop("FontSize", """{"px":20,"original":{"type":"length","px":20}}"""),
        prop("PaddingTop", """{"original":{"v":1,"u":"CH"}}"""),
        prop("PaddingRight", """{"px":0}"""),
        prop("MarginLeft", """{"original":{"v":-2,"u":"EX"}}"""),
    )

    private fun resolve(list: List<IRProperty>) =
        DynamicValueResolver.resolve(list, emptyMap(), DynamicValueResolver.Context()).properties

    @Test
    fun `a ch or ex padding, margin and inset gets the pixels of the own font`() {
        // The JVM has no font metrics: one `ch` is half an em (css-values-4 §6.1.1).
        val out = resolve(box + prop("Top", """{"original":{"v":1,"u":"CH"}}"""))
        assertEquals(10.0, px(out.single { it.type == "PaddingTop" })!!, 0.01)
        assertEquals(10.0, px(out.single { it.type == "Top" })!!, 0.01)
        assertEquals(-20.0, px(out.single { it.type == "MarginLeft" })!!, 0.01)
        // A size keeps its unit: the sizing path measures it itself.
        val size = prop("MaxHeight", """{"type":"length","original":{"v":8,"u":"CH"}}""")
        assertEquals(size, resolve(box + size).last())
    }

    @Test
    fun `the slot of an absolute child reads its ch inset in the inherited font`() {
        val red = IRComponent(id = "r", name = "r", properties = listOf(
            prop("Position", "\"ABSOLUTE\""), prop("Left", """{"px":0}"""),
            prop("Top", """{"original":{"v":1,"u":"CH"}}""")))
        val seen = GlyphLengthWire.withReadableInsets(red, box.take(2))
        assertEquals(10.0, px(seen.properties.last())!!, 0.01)
        // Every other child is handed on as it is.
        val plain = red.copy(properties = red.properties.dropLast(1))
        assertSame(plain, GlyphLengthWire.withReadableInsets(plain, box.take(2)))
    }
}
