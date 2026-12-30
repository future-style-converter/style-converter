package com.styleconverter.runtime.core.renderer

// Wave 61: a custom property in the place of a length draws what the length itself draws.
// Twin: LengthVariablesTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.junit.Assert.assertEquals
import org.junit.Test

class LengthVariablesTest {

    /** A whole number and its decimal form are the same number. */
    private fun plain(e: JsonElement?): Any? = when (e) {
        is JsonPrimitive -> if (e.isString) e.content else e.doubleOrNull ?: e.content
        is JsonArray -> e.map(::plain)
        is JsonObject -> e.mapValues { plain(it.value) }
        null -> null
    }
    private fun plain(json: String) = plain(Json.parseToJsonElement(json))

    private fun resolved(type: String, json: String, value: String?): IRProperty {
        val own = listOf(IRProperty("FontSize", Json.parseToJsonElement("""{"px":20}""")), IRProperty(type, Json.parseToJsonElement(json)))
        val top = IRComponent(id = "a", name = "a", children = listOf(IRComponent(id = "b", name = "b", properties = own)), variables = value?.let { mapOf("--g" to it) })
        return ComputedLengths.resolved(top).children!!.first().properties.last()
    }

    private fun generic(name: String) = """{"propertyName":"$name","rawValue":"var(--g)","_unmapped":true}"""

    /** Property, the converter's wire of `var(--g)`, value of --g, the property and the wire of the length itself. */
    @Test
    fun `a variable is the length it names`() {
        val cases = listOf(
            listOf("RowGap", """{"type":"raw","value":"var(--g)"}""", "10px", "RowGap", """{"type":"length","px":10}"""),
            listOf("ColumnGap", """{"type":"raw","value":"var(--g)"}""", "2em", "ColumnGap", """{"type":"length","px":40}"""),
            listOf("InlineSize", """{"expr":"var(--g)"}""", "calc(2em + 4px)", "InlineSize", """{"px":44}"""),
            listOf("BorderTopWidth", """{"px":3,"original":"var(--g)"}""", "0.1em", "BorderTopWidth", """{"px":2}"""),
            listOf("GridTemplateColumns", """{"expr":"var(--g) 1fr"}""", "3em", "GridTemplateColumns", """[{"px":60},{"fr":1.0}]"""),
            listOf("Generic", generic("max-width"), "2em", "MaxWidth", """{"type":"length","px":40}"""),
            listOf("Generic", generic("border-top-left-radius"), "1em", "BorderTopLeftRadius", """{"px":20}"""),
            listOf("Generic", generic("letter-spacing"), "0.1em", "LetterSpacing", """{"px":2,"original":{"type":"length","px":2}}"""),
            listOf("Generic", generic("background-size"), "2em auto", "BackgroundSize", """[{"w":{"px":40}}]"""),
            listOf("Generic", generic("translate"), "10px 20%", "Translate", """{"type":"2d","x":{"type":"length","px":10},"y":{"type":"percentage","percentage":20.0}}"""),
            listOf("Generic", generic("border-spacing"), "1em 2px", "BorderSpacing", """{"type":"two-values","horizontal":{"px":20},"vertical":{"px":2}}"""),
            listOf("Generic", generic("tab-size"), "2em", "TabSize", """{"type":"length","px":40}"""),
            listOf("Generic", generic("text-indent"), "2em", "TextIndent", """{"type":"length","px":40}"""))
        for ((type, wire, value, newType, expected) in cases) {
            val out = resolved(type, wire, value)
            assertEquals(wire, newType, out.type)
            assertEquals("$newType: $value", plain(expected), plain(out.data))
        }
    }

    @Test
    fun `what is no length stays as it is`() {
        for (value in listOf(null, "none", "red", "1e400")) assertEquals(plain(generic("max-width")), plain(resolved("Generic", generic("max-width"), value).data))
        val color = """{"original":"var(--g)"}"""
        assertEquals(plain(color), plain(resolved("BackgroundColor", color, "red").data))
        assertEquals(plain("""{"type":"length","px":20}"""), plain(resolved("RowGap", """{"type":"raw","value":"var(--none, 1em)"}""", null).data))
    }
}
