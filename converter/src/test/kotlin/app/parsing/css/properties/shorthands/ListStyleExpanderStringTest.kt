package app.parsing.css.properties.shorthands

// Wave 57 (L14 U7): a quoted marker is one token (css-lists-3 §3.3 `<string>`). It was split at
// its spaces, so `"* " inside` became the type `"*`, a broken string, and the marker was lost.

import kotlin.test.Test
import kotlin.test.assertEquals

class ListStyleExpanderStringTest {

    @Test
    fun `a string marker keeps its spaces, on either side of the position`() {
        val expected = mapOf("list-style-type" to "\"* \"", "list-style-position" to "inside")
        assertEquals(expected, ListStyleExpander.expand("\"* \" inside"))
        assertEquals(expected, ListStyleExpander.expand("inside \"* \""))
    }

    @Test
    fun `a quote inside the string does not end it`() {
        assertEquals("'it\\'s a ('", ListStyleExpander.expand("'it\\'s a (' outside")["list-style-type"])
        assertEquals("\"a 'b' \"", ListStyleExpander.expand("\"a 'b' \" outside")["list-style-type"])
    }

    @Test
    fun `values without a string expand as before`() {
        assertEquals(
            mapOf("list-style-type" to "square", "list-style-position" to "inside", "list-style-image" to "url(a b.png)"),
            ListStyleExpander.expand("square url(a b.png) inside"))
    }
}
