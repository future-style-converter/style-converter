package com.styleconverter.runtime.lists

// Wave 59 (lane L6) — the triangle of a `<summary>`. The item is the wire of
// css-display/display-contents-details-001. Twin: SummaryTriangleTests.swift.
//
// SEEN FAILING without the fix: without the disclosure table in ListMarkerString
// the item has no marker of its own kind ("1.").

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class SummaryTriangleTest {

    private fun item(type: String = "disclosure-closed", vararg extra: Pair<String, String>):
        List<Pair<String, JsonElement?>> =
        (listOf("Display" to "LIST_ITEM", "ListStyleType" to type, "ListStylePosition" to "INSIDE") + extra)
            .map { it.first to JsonPrimitive(it.second) }

    private fun prefix(properties: List<Pair<String, JsonElement?>>) =
        ListMarkerLinePlacement.sameLinePrefix("summary", "Details", false, properties)

    @Test
    fun `the summary keeps room for the shape`() {
        assertEquals(DisclosureTriangle.ROOM, prefix(item()))
        assertEquals(DisclosureTriangle.ROOM, prefix(item("disclosure-open")))
        assertEquals(DisclosureTriangle.CLOSED, ListItemMarkerGate.ownMarkerText(item()))
        assertEquals(DisclosureTriangle.OPEN, ListItemMarkerGate.ownMarkerText(item("disclosure-open")))
    }

    @Test
    fun `a turned line keeps the glyph`() {
        assertEquals(DisclosureTriangle.CLOSED, prefix(item("disclosure-closed", "Direction" to "RTL")))
        assertEquals(DisclosureTriangle.CLOSED, prefix(item("disclosure-closed", "WritingMode" to "VERTICAL_RL")))
        // Another marker is not a shape, and neither is the same glyph as an author's string.
        assertEquals(DisclosureTriangle.CLOSED, prefix(item("\"\u25B8 \"")))
        assertEquals("1.\u00A0", prefix(item("decimal")))
    }
}
