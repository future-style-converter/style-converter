package com.styleconverter.runtime.lists

// Wave 56 (lane L4, U4) — `<string>` list markers (ListMarkerString + the config fold,
// the marker table and the gap). TWIN of ListMarkerStringTests.swift: same cases.
//
// The payloads are the converted css-pseudo/first-letter-skip-marker and
// first-line-and-marker documents' own values.

import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListMarkerStringTest {

    /** One `list-style-type` declaration as the converter writes it. */
    private fun type(value: String): List<Pair<String, JsonElement?>> =
        listOf("ListStyleType" to JsonPrimitive(value))

    /** The marker an item paints at [index] under [tag]. */
    private fun marker(tag: String, own: List<Pair<String, JsonElement?>>, index: Int = 0,
                       parent: List<Pair<String, JsonElement?>> = emptyList()): String? =
        ListStyleExtractor.resolveMarkerConfig(tag, parent, own)
            ?.let { ListStyleApplier.getMarker(index, it) }

    @Test
    fun `a string marker paints its own text on every item`() {
        // first-letter-skip-marker: '::marker ' under both containers, any ordinal.
        assertEquals("::marker\u00A0", marker("ol", type("\"::marker \"")))
        assertEquals("::marker\u00A0", marker("ul", type("\"::marker \""), index = 1))
        // first-line-and-marker: the string names a number, not a counter.
        assertEquals("2.\u00A0", marker("ol", type("\"2. \""), index = 0))
    }

    @Test
    fun `a quoted style name is a string and the bare one is the style`() {
        assertEquals("disc", marker("ul", type("\"disc\"")))
        assertEquals("•", marker("ul", type("disc")))
        // The empty string generates no marker content, so no gap is reserved.
        assertEquals("", marker("ul", type("\"\"")))
    }

    @Test
    fun `an item keyword clears a string inherited from the container`() {
        assertEquals("X", marker("ol", emptyList(), parent = type("\"X\"")))
        assertEquals("3.", marker("ol", type("decimal"), index = 2, parent = type("\"X\"")))
        // The shorthand resets the type as well.
        assertEquals("■", marker("ol", listOf("ListStyle" to JsonPrimitive("square")), parent = type("\"X\"")))
    }

    @Test
    fun `the converter's three escapes are undone`() {
        assertEquals("a\"b", ListMarkerString.decode("\"a\\\"b\""))
        assertEquals("a\\A b", ListMarkerString.decode("\"a\\\\A b\""))
        assertEquals("a\nb", ListMarkerString.decode("\"a\\A b\""))
        // Not a string token: read as a keyword by the caller.
        for (raw in listOf(null, "", "\"", "disc", "'x'", "\"x")) assertNull(raw, ListMarkerString.decode(raw))
    }

    @Test
    fun `a string marker has no suffix gap`() {
        assertEquals(0.dp, ListMarkerSuffixGap.gapDp("2.\u00A0", isString = true))
        // The same characters as a counter keep the stand-in.
        assertEquals(4.dp, ListMarkerSuffixGap.gapDp("2."))
    }

    @Test
    fun `a self-marking item uses the string too`() {
        // first-letter-exclude-inline-child-marker: `span { display: inline list-item }`.
        val span = listOf<Pair<String, JsonElement?>>(
            "Display" to JsonPrimitive("LIST_ITEM"),
            "ListStylePosition" to JsonPrimitive("INSIDE"),
        ) + type("\"marker \"")
        assertEquals("marker\u00A0", ListItemMarkerGate.ownMarkerText(span))
    }
}
