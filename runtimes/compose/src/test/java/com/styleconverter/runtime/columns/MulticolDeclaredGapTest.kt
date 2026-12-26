package com.styleconverter.runtime.columns

// Wave 58, lane L25, U7: the gap of WPT css-overflow/line-clamp/discard/
// discard-multicol-001 (per-test IR), `column-gap: 1ch`.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MulticolDeclaredGapTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun rel(type: String, v: Int, unit: String) =
        p(type, """{"type":"length","original":{"v":$v,"u":"$unit"}}""")

    private val box = listOf(p("ColumnCount", "3"), rel("Width", 27, "CH"), rel("Height", 2, "LH"),
        rel("ColumnGap", 1, "CH"))

    @Test
    fun `discard-multicol-001 keeps its 1ch gap`() {
        // The platform measures "0" on a device; the JVM takes the 0.5em fallback of
        // css-values-4 §6.1.1. Either way it is not the 16 px of a normal gap.
        val gap = MulticolCaptureContent.declaredGap(box)
        assertNotNull(gap)
        assertTrue("gap was $gap", gap!!.value in 6f..12f)
        assertEquals(24f, MulticolCaptureContent.declaredGap(
            listOf(rel("ColumnGap", 1, "EM"), p("FontSize", """{"px":24}""")))!!.value, 0.01f)
        assertNull(MulticolCaptureContent.declaredGap(box.filterNot { it.type == "ColumnGap" }))
        assertNull(MulticolCaptureContent.declaredGap(listOf(p("ColumnGap", "\"normal\""))))
    }
}
