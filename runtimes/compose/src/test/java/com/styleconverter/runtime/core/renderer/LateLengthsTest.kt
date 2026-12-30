package com.styleconverter.runtime.core.renderer

// Wave 58 (L5 U4) — `ch` insets and paddings, on the declarations of
// css-writing-modes/available-size-001 (tools/titan/runs/wave57-final).
// Swift twin: RelativeInsetWireTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LateLengthsTest {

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
        // And so does a size.
        assertEquals(80.0, px(resolve(box + prop("MaxHeight", """{"type":"length","original":{"v":8,"u":"CH"}}""")).last())!!, 0.01)
    }

    @Test
    fun `the slot of an absolute child reads its ch inset in the inherited font`() {
        val red = IRComponent(id = "r", name = "r", properties = listOf(
            prop("Position", "\"ABSOLUTE\""), prop("Left", """{"px":0}"""),
            prop("Top", """{"original":{"v":1,"u":"CH"}}""")))
        val seen = LateLengths.withReadableInsets(red, box.take(2), isPage = true)
        assertEquals(10.0, px(seen.properties.last())!!, 0.01)
        // Every other child is handed on as it is.
        val plain = red.copy(properties = red.properties.dropLast(1))
        assertSame(plain, LateLengths.withReadableInsets(plain, box.take(2), isPage = true))
    }

    /** A flex row reads the basis of its items before they are drawn: a unit of the document's own font has its pixels by
     *  then, once the page's files are registered. */
    @Test
    fun `a page knows the units of its font files`() {
        fun row(basis: String) = IRComponent(id = "r", name = "r", properties = listOf(prop("FontFamily", """["Mine"]"""), box[1]),
            children = listOf(IRComponent(id = "k", name = "k", properties = listOf(prop("FlexBasis", basis)))))
        val decoded = ComputedLengths.resolved(row("""{"expr":"max(8ch, 30%)"}"""), FontUnits.Host(isPage = true, fontFiles = setOf("mine")))
        assertEquals(prop("FlexBasis", """{"expr":"max(8ch, 30%)"}"""), decoded.children!![0].properties[0])
        val drawn = LateLengths.page(listOf(decoded)).single().children!![0].properties[0]
        assertEquals(prop("FlexBasis", """{"expr":"max(80px, 30%)"}"""), drawn)
        val plain = listOf(row("""{"value":{"px":3},"normalizedPixels":3}"""))
        assertSame(plain, LateLengths.page(plain))
    }

    /** A box of digits is held up to the device's half pixel, so that the last one fits; a line is as high as written. */
    @Test
    fun `a line height in ch is not held up`() {
        val before = com.styleconverter.runtime.spacing.ChUnitMetrics.devicePixelsPerPx
        com.styleconverter.runtime.spacing.ChUnitMetrics.devicePixelsPerPx = { 1f }
        try {
            val out = resolve(listOf(prop("FontFamily", """["monospace"]"""), prop("FontSize", """{"px":13.3}"""),
                prop("Width", """{"type":"length","original":{"v":1,"u":"CH"}}"""),
                prop("LineHeight", """{"original":{"type":"length","original":{"v":1,"u":"CH"}}}""")))
            assertEquals(7.0, px(out[2])!!, 0.0001)
            assertEquals(6.65, px(IRProperty("x", ((out[3].data as JsonObject)["original"])!!))!!, 0.0001)
        } finally {
            com.styleconverter.runtime.spacing.ChUnitMetrics.devicePixelsPerPx = before
        }
    }

    /** The size of the page is known when the box is drawn, in math as beside it. */
    @Test
    fun `page units stand in math`() {
        val list = listOf(prop("Width", """{"type":"expression","expr":"calc(50vw - 1em)"}"""), prop("BorderTopLeftRadius", """{"original":{"v":2,"u":"VW"}}"""),
            prop("ClipPath", """{"type":"inset","t":{"expr":"max(1dvh, 2px)"},"r":{"px":0},"b":{"px":0},"l":{"px":0}}"""),
            prop("RowGap", """{"type":"raw","value":"calc(1vmin + 1%)"}"""))
        val out = DynamicValueResolver.resolve(list, emptyMap(), DynamicValueResolver.Context(viewportWidthPx = 400f, viewportHeightPx = 800f)).properties
        assertEquals(184.0, px(out[0])!!, 0.0)
        assertEquals(8.0, px(out[1])!!, 0.0)
        assertEquals(8.0, ((out[2].data as JsonObject)["t"] as JsonObject).let { (it["px"] as JsonPrimitive).double }, 0.0)
        assertEquals("calc(4px + 1%)", ((out[3].data as JsonObject)["value"] as JsonPrimitive).content)
    }

    /** `border-radius: calc(50% - 1em)`: the share is the box's, not the containing block's (css-backgrounds-3 §4.1). */
    @Test
    fun `the share of a radius waits for its box`() {
        val out = DynamicValueResolver.resolve(listOf(prop("BorderTopLeftRadius", """{"expr":"calc(50% - 1em)"}""")), emptyMap(),
            DynamicValueResolver.Context(containingBlockWidthPx = 300f)).properties
        assertEquals(prop("BorderTopLeftRadius", """{"expr":"calc(50% - 16px)"}"""), out.single())
    }
}
