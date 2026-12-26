package com.styleconverter.runtime.typography

// Wave 58 (item 58.37). Twin: UAPhraseFaceTests.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class UAPhraseFaceTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    // The floated `<i>Text</i>` of css-transforms/backface-visibility-hidden-animated-001, from its document.
    private val text = listOf(p("Position", "\"ABSOLUTE\""), p("Width", """{"type":"length","px":32.3281}"""))

    @Test
    fun `an i that is a box of its own is slanted`() {
        val out = UAElementFontRule.apply("i", text, text)
        assertEquals(text + IRProperty("FontStyle", JsonPrimitive("italic")), out)
    }

    @Test
    fun `strong is one step bolder than what it inherits`() {
        val heading = listOf(p("FontWeight", """{"weight":700,"original":"bold"}"""))
        assertEquals(p("FontWeight", """{"weight":700}"""), UAElementFontRule.apply("strong", emptyList(), emptyList()).single())
        assertEquals(p("FontWeight", """{"weight":900}"""), UAElementFontRule.apply("b", emptyList(), heading).single())
    }

    @Test
    fun `the author's own declaration wins and other tags are untouched`() {
        val own = listOf(p("FontStyle", "\"normal\""))
        assertSame(own, UAElementFontRule.apply("em", own, own))
        assertSame(text, UAElementFontRule.apply("span", text, text))
    }
}
