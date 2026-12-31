package com.styleconverter.runtime.content

import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 62 — `border-color` and `border-style` with a value for each side (css-backgrounds-3 §3.1, §3.2). */
class PseudoFourSidesTest {

    private fun one(name: String, css: String) = PseudoDeclarations.one(name, css, JsonObject(emptyMap()))
    private fun inks(css: String) = one("border-color", css)?.associate { it.type to (it.data as JsonObject)["original"].toString().trim('"') }

    @Test fun `two colours are top and bottom, right and left`() =
        assertEquals(mapOf("BorderTopColor" to "#447", "BorderRightColor" to "#fff", "BorderBottomColor" to "#447", "BorderLeftColor" to "#fff"), inks("#447 #fff"))

    @Test fun `three, four and one`() {
        assertEquals(listOf("red", "transparent", "#000", "transparent"), inks("red transparent #000")!!.values.toList())
        assertEquals(listOf("red", "rgba(0, 0, 0, .2)", "blue", "lime"), inks("red rgba(0, 0, 0, .2) blue lime")!!.values.toList())
        assertEquals(listOf("red", "red", "red", "red"), inks("red")!!.values.toList())
        assertNull(inks("red nonsense"))
    }

    @Test fun `the styles fill in the same way`() =
        assertEquals(listOf("SOLID", "NONE", "SOLID", "NONE"), one("border-style", "solid none")!!.map { it.data.toString().trim('"') })
}
