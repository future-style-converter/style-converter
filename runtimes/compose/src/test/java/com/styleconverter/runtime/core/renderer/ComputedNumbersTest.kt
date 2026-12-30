package com.styleconverter.runtime.core.renderer

// Wave 61: a number, an angle or a time in calc(), min(), max() … gets the wire of the plain value.
// The left shapes are the converter's output. Twin: ComputedNumbersTests.swift, the same table.

import com.styleconverter.runtime.core.expressions.TypedCalc
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComputedNumbersTest {

    /** A whole number and its decimal form are the same number. */
    private fun plain(e: JsonElement?): Any? = when (e) {
        is JsonPrimitive -> if (e.isString) e.content else e.doubleOrNull ?: e.content
        is JsonArray -> e.map(::plain)
        is JsonObject -> e.mapValues { plain(it.value) }
        null -> null
    }

    private fun resolved(type: String, json: String): IRProperty {
        val own = listOf(IRProperty("FontSize", Json.parseToJsonElement("""{"px":20}""")), IRProperty(type, Json.parseToJsonElement(json)))
        val box = IRComponent(id = "a", name = "a", properties = own, variables = mapOf("--n" to "2"))
        return ComputedLengths.resolved(box).properties.last()
    }

    /** Property and wire as they come, property and wire of the plain value. */
    @Test
    fun `a calculation is the number it comes to`() {
        val cases = listOf(
            listOf("Opacity", """{"original":{"type":"expression","expr":"calc(0.25 + 0.25)"}}""", "Opacity", """{"alpha":0.5,"original":{"type":"number","value":0.5}}"""),
            listOf("Opacity", """{"original":{"type":"expression","expr":"calc(25% + 25%)"}}""", "Opacity", """{"alpha":0.5,"original":{"type":"number","value":0.5}}"""),
            listOf("Opacity", """{"original":{"type":"expression","expr":"calc(var(--n) * 1)"}}""", "Opacity", """{"alpha":1,"original":{"type":"number","value":2}}"""),
            listOf("FlexGrow", """{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"calc(1 + 1)"}""", "FlexGrow", """{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":2},"normalizedValue":2}"""),
            listOf("FlexGrow", """{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"calc(1 - 3)"}""", "FlexGrow", """{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":0},"normalizedValue":0}"""),
            listOf("FlexShrink", """{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Expression","expr":"max(1, 3)"}""", "FlexShrink", """{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":3},"normalizedValue":3}"""),
            listOf("Generic", """{"propertyName":"order","rawValue":"calc(5 / 2)","_unmapped":true}""", "Order", """3"""),
            listOf("Generic", """{"propertyName":"order","rawValue":"var(--n)","_unmapped":true}""", "Order", """2"""),
            listOf("ZIndex", """{"original":{"type":"expression","expr":"min(-1, 4)"}}""", "ZIndex", """{"value":-1,"original":{"type":"integer","value":-1}}"""),
            listOf("Generic", """{"propertyName":"font-weight","rawValue":"calc(400 + 300)","_unmapped":true}""", "FontWeight", """700"""),
            listOf("Generic", """{"propertyName":"column-count","rawValue":"calc(1 + 1)","_unmapped":true}""", "ColumnCount", """2"""),
            listOf("Generic", """{"propertyName":"tab-size","rawValue":"calc(2 * 2)","_unmapped":true}""", "TabSize", """{"type":"number","value":4}"""),
            listOf("Generic", """{"propertyName":"-webkit-line-clamp","rawValue":"calc(1 + 1)","_unmapped":true}""", "LineClamp", """{"type":"lines","count":2}"""),
            listOf("AspectRatio", """{"expr":"calc(1 + 2) / 2"}""", "AspectRatio", """{"ratio":{"w":3,"h":2},"normalizedRatio":1.5}"""),
            listOf("AspectRatio", """{"expr":"calc(1 + 1)"}""", "AspectRatio", """{"ratio":{"value":2},"normalizedRatio":2}"""),
            listOf("Generic", """{"propertyName":"rotate","rawValue":"calc(0.05turn + 2deg)","_unmapped":true}""", "Rotate", """{"type":"angle","deg":20}"""),
            listOf("Generic", """{"propertyName":"rotate","rawValue":"1 1 0 calc(15deg * 2)","_unmapped":true}""", "Rotate", """{"type":"axis-angle","x":1,"y":1,"z":0,"angle":{"deg":30}}"""),
            listOf("Generic", """{"propertyName":"rotate","rawValue":"x max(-20deg, 5deg)","_unmapped":true}""", "Rotate", """{"type":"axis-angle","x":1,"y":0,"z":0,"angle":{"deg":5}}"""),
            listOf("Scale", """{"type":"raw","value":"calc(1 + 0.5)"}""", "Scale", """{"type":"uniform","value":1.5}"""),
            listOf("Scale", """{"type":"raw","value":"calc(100% + 50%) 2"}""", "Scale", """{"type":"2d","x":1.5,"y":2}"""),
            listOf("Transform", """{"type":"expression","expr":"rotate(calc(10deg + 20deg)) scale(calc(1 + 0.5), 2)"}""", "Transform", """{"type":"functions","list":[{"fn":"rotate","a":{"deg":30}},{"fn":"scale","x":1.5,"y":2}]}"""),
            listOf("Transform", """{"type":"expression","expr":"translate(calc(1em + 2px), 3px) skewX(calc(5deg * 2))"}""", "Transform", """{"type":"functions","list":[{"fn":"translate","x":{"px":22},"y":{"px":3}},{"fn":"skewX","x":{"deg":10}}]}"""),
            listOf("Filter", """{"raw":"brightness(calc(1 + 0.5))"}""", "Filter", """[{"fn":"brightness","v":150}]"""),
            listOf("LineHeight", """{"original":{"type":"expression","expr":"calc(1 + 0.5)"}}""", "LineHeight", """{"multiplier":1.5,"original":{"type":"number","value":1.5}}"""),
            listOf("LineHeight", """{"original":{"type":"expression","expr":"calc(1 - 2)"}}""", "LineHeight", """{"multiplier":0,"original":{"type":"number","value":0}}"""),
            listOf("AnimationDuration", """{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Expression","expr":"calc(1s + 500ms), 1s"}""", "AnimationDuration", """{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations","durations":[{"ms":1500},{"ms":1000}]}"""),
            listOf("Generic", """{"propertyName":"animation-delay","rawValue":"calc(1s * -2)","_unmapped":true}""", "AnimationDelay", """[{"ms":-2000}]"""),
            listOf("Generic", """{"propertyName":"transition-duration","rawValue":"1s, calc(100ms * 3)","_unmapped":true}""", "TransitionDuration", """[{"ms":1000},{"ms":300}]"""),
            listOf("Generic", """{"propertyName":"animation-iteration-count","rawValue":"calc(1 + 1), infinite","_unmapped":true}""", "AnimationIterationCount", """[2,"infinite"]"""),
            listOf("Generic", """{"propertyName":"order","rawValue":"calc(1px)","_unmapped":true}""", "Generic", """{"propertyName":"order","rawValue":"1px","_unmapped":true}"""),
            listOf("Generic", """{"propertyName":"rotate","rawValue":"calc(1 + 1)","_unmapped":true}""", "Generic", """{"propertyName":"rotate","rawValue":"2","_unmapped":true}"""),
            listOf("FlexGrow", """{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"calc(1s)"}""", "FlexGrow", """{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"1000ms"}"""),
            listOf("Order", """2""", "Order", """2"""))
        for ((type, wire, newType, expected) in cases) {
            val out = resolved(type, wire)
            assertEquals(wire, newType, out.type)
            assertEquals("$type $wire", plain(Json.parseToJsonElement(expected)), plain(out.data))
        }
    }

    @Test
    fun `types do not mix`() {
        for (bad in listOf("calc(1 + 1deg)", "calc(1s + 1deg)", "calc(1deg * 1deg)", "calc(1 / 1deg)", "min(1, 1deg)", "sign(50%)", "calc(50% + 1px)"))
            assertNull(bad, TypedCalc.result(bad))
        assertEquals(1.0, TypedCalc.result("sign(3deg)")!!.v, 0.0)
        assertNull(TypedCalc.px("calc(2deg)", TypedCalc.Bases()))
        assertEquals("30deg", LengthText.plain("calc(10deg + 20deg)"))
        assertNull(LengthText.plain("calc(50% * 2)"))
    }
}
