package com.styleconverter.test.screenshot

// Wave 60: the page that is shown before the real one, with the same ids (StylePageChange).
// The first list item of the ordinary page r5p-help, and its list, as the converter writes them.

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StylePageChangeTest {

    private val page = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"list","name":"list","properties":[{"type":"PaddingLeft","data":{"px":20}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":1},"original":"#00f"}}],"text":"Two steps","meta":{"sourceTag":"div","runs":[{"text":"Two steps "},{"child":"one"},{"child":"two"}]}},
{"id":"one","name":"one","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"list"},"text":"Follow the link in the mail.","meta":{"sourceTag":"li"}},
{"id":"two","name":"two","properties":[],"slot":{"parent":"list"},"text":"Type a new password twice.","meta":{"sourceTag":"li"}}]}"""

    @Test
    fun `the option names what changes`() {
        assertNull(StylePageChange.of(null))
        assertNull(StylePageChange.of("nothing"))
        assertEquals(StylePageChange(document = true, scheme = true), StylePageChange.of("document, scheme"))
    }

    @Test
    fun `other words, widths, colours and one child less under the same ids`() {
        val before = Json.parseToJsonElement(StylePageChange.other(page)).jsonObject.getValue("components").jsonArray.map { it.jsonObject }
        assertEquals(listOf("list", "one"), before.map { it.getValue("id").jsonPrimitive.content })
        assertEquals("mail. the in link the Follow another", before[1].getValue("text").jsonPrimitive.content)
        val runs = before[0].getValue("meta").jsonObject.getValue("runs").jsonArray
        assertEquals(2, runs.size)
        assertNotEquals("Two steps ", runs[0].jsonObject.getValue("text").jsonPrimitive.content)
        assertTrue("70" in before[1].getValue("properties").toString())
        assertTrue("#c00" in before[0].getValue("properties").toString())
    }
}
