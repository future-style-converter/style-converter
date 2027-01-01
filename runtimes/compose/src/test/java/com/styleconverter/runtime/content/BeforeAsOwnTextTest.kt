package com.styleconverter.runtime.content

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 63: a counter in front of the text of a box (CSS 2.1 §12.1): inside of its margin, border and padding. */
class BeforeAsOwnTextTest {
    private fun bucket(name: String, text: String, more: String = "") =
        """"$name":{"properties":{"content":"\"$text\""$more},"_text":"$text"}"""
    private fun pseudos(vararg buckets: String): JsonObject = Json.parseToJsonElement(buckets.joinToString(",", "{", "}")).jsonObject
    private val counter = pseudos(bucket("before", "1. "))
    private val border = IRProperty("BorderLeftWidth", JsonObject(mapOf("px" to JsonPrimitive(6))))
    private fun box(p: JsonObject, text: String? = "Pack", vararg style: IRProperty, inside: List<IRComponent>? = null) =
        IRComponent(id = "i", name = "i", properties = style.toList(), pseudos = p, _text = text, children = inside)

    @Test
    fun `the number is the first of the text in the box`() {
        val out = BeforeAsOwnText.resolve(box(counter, "Pack", border), counter)
        assertEquals("1. Pack", out._text); assertNull(out.pseudos!!["before"])
        assertEquals("a quotation has both", "1. Pack.", pseudos(bucket("before", "1. "), bucket("after", ".")).let { PseudoTextFold.resolve(box(it, "Pack", border)).component._text })
    }

    @Test
    fun `what has a look or a place of its own stays outside`() {
        val plain = box(counter); assertSame("nothing to stand outside of", plain, BeforeAsOwnText.resolve(plain, counter))
        val red = pseudos(bucket("before", "1. ", ""","color":"red"""")); val styled = box(red, "Pack", border)
        assertSame(styled, BeforeAsOwnText.resolve(styled, red))
        val holds = box(counter, "Pack", border, inside = listOf(IRComponent(id = "b", name = "b")))
        assertSame(holds, BeforeAsOwnText.resolve(holds, counter))
    }
}
