package app.parsing.css.properties.longhands.lists

// Wave 56 (lane L4, U4) — `list-style-type: <string>` keeps its text (css-lists-3
// §3.3). Before this the value was lower-cased and its quotes dropped, so WPT
// css-pseudo/first-letter-skip-marker reached the wire as the bare word `::marker `,
// which no reader could tell from an unknown counter-style name.

import app.irmodels.properties.lists.ListStyleTypeProperty
import app.irmodels.properties.lists.ListStyleTypeProperty.ListStyleType
import app.irmodels.properties.lists.ListStyleTypeSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListStyleTypeStringTest {

    /** The parsed type of [css], or null when the declaration is dropped. */
    private fun type(css: String): ListStyleType? =
        (ListStyleTypePropertyParser.parse(css) as ListStyleTypeProperty?)?.type

    /** The string the wire carries for [css]. */
    private fun wire(css: String): String =
        Json.encodeToJsonElement(ListStyleTypeSerializer, type(css)!!).jsonPrimitive.content

    @Test
    fun `the corpus strings keep quotes, case and spaces`() {
        assertEquals("\"::marker \"", wire("'::marker '"))
        assertEquals("\"2. \"", wire("\"2. \""))
        assertEquals("\"Item A \"", wire(" 'Item A ' "))
        // A string is not the keyword it spells.
        assertEquals("\"disc\"", wire("'disc'"))
        assertEquals("disc", wire("DISC"))
    }

    @Test
    fun `escapes decode once and only the three needed ones are written`() {
        assertEquals("\"•\"", wire("\"\\2022\""))
        assertEquals("\"a\\\"b\\\\c\"", wire("'a\"b\\\\c'"))
        assertEquals("\"a\\A b\"", wire("'a\\A b'"))
    }

    @Test
    fun `the wire form reads back to the same value`() {
        for (css in listOf("'::marker '", "'a\"b\\\\A c'", "'a\\A b'", "''")) {
            val value = type(css)!!
            val json = Json.encodeToJsonElement(ListStyleTypeSerializer, value)
            assertEquals(value, Json.decodeFromJsonElement(ListStyleTypeSerializer, json), css)
        }
    }

    @Test
    fun `a bad string or trailing tokens drop the declaration`() {
        assertNull(type("'a' b"))
        assertNull(type("'a\nb'"))
    }
}
