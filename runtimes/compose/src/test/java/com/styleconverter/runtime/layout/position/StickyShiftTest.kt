package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.page.StylePageExample
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Wave 63: every row of the table both phones share. Twin: SwiftUI StickyShiftTests.swift. */
class StickyShiftTest {

    private val rows: List<JsonObject> = Json.parseToJsonElement(
        File(StylePageExample.repoRoot, "tools/titan/fixtures/sticky-shift/table.json").readText()).jsonArray.map { it.jsonObject }

    private fun JsonObject.number(key: String): Float? = getValue(key).jsonPrimitive.floatOrNull

    @Test
    fun `every row of the shared table`() {
        assertEquals(33, rows.size)
        val wrong = rows.mapNotNull { row ->
            fun n(key: String) = row.number(key)!!
            val got = StickyShift.of(n("box"), n("size"), n("marginMin"), n("marginMax"), n("blockMin"), n("blockMax"),
                n("viewMin"), n("viewMax"), row.number("insetMin"), row.number("insetMax"), row.getValue("maxWins").jsonPrimitive.boolean)
            val want = n("want")
            if (kotlin.math.abs(got - want) <= 0.01f) null else "${row.getValue("case")}: $got, not $want"
        }
        assertEquals("", wrong.joinToString("\n"))
    }
}
