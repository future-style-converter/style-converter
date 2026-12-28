package app.parsing.css.properties.shorthands

// Wave 60, round 9: the `text-box` shorthand (css-inline-3 §6.3) was dropped without a word.

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextBoxExpanderTest {

    private fun of(value: String) = ShorthandRegistry.expand("text-box", value)

    @Test
    fun `trim and edge land on their longhands in any order`() {
        val both = mapOf("text-box-trim" to "trim-both", "text-box-edge" to "cap alphabetic")
        assertEquals(both, of("trim-both cap alphabetic"))
        assertEquals(both, of("cap alphabetic trim-both"))
        assertEquals(mapOf("text-box-trim" to "trim-start"), of("trim-start"))
    }

    @Test
    fun `normal trims nothing and an edge alone trims both sides`() {
        assertEquals(mapOf("text-box-trim" to "none"), of("normal"))
        assertEquals(mapOf("text-box-trim" to "trim-both", "text-box-edge" to "text"), of("text"))
        assertEquals(mapOf("text-box-trim" to "trim-both"), of("trim-both auto"))
    }

    @Test
    fun `a word it does not know makes it invalid`() {
        assertTrue(of("trim-both 3px").isEmpty())
        assertTrue(of("trim-start trim-end").isEmpty())
    }
}
