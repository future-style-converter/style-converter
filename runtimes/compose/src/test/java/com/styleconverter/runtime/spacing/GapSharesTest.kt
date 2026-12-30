package com.styleconverter.runtime.spacing

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The percentage of a gap counts from the container's own content box (css-align-3 section 8). */
class GapSharesTest {

    private fun gap(type: String, wire: String, width: Float?): Float? {
        val own = listOf(IRProperty(type, Json.parseToJsonElement(wire)))
        return ValueExtractors.extractDp(GapShares.settled(own, width, 60f).single().data)?.value
    }

    @Test fun `math and plain percentages`() {
        assertEquals(10.5f, gap("ColumnGap", """{"type":"raw","value":"calc(9px + 1%)"}""", 150f)!!, 0.001f)
        assertEquals(9f, gap("ColumnGap", """{"type":"raw","value":"calc(9px + 1%)"}""", null)!!, 0.001f)
        assertEquals(15f, gap("ColumnGap", """{"type":"percentage","value":10.0}""", 150f)!!, 0.001f)
        assertEquals(6f, gap("RowGap", """{"type":"raw","value":"max(4px, 10%)"}""", 150f)!!, 0.001f)
    }

    /** css-text-3 section 8.1: of the content box, too; the containing block's width where that is not known. */
    @Test fun `an indent`() {
        fun indent(wire: String, width: Float?): Float? {
            val own = listOf(IRProperty("TextIndent", Json.parseToJsonElement(wire)))
            assertTrue(GapShares.waits(own))
            return ValueExtractors.extractDp(GapShares.settled(own, width, null, line = 200f).single().data)?.value
        }
        assertEquals(15f, indent("""{"type":"percentage","percentage":10.0}""", 150f)!!, 0.001f)
        assertEquals(20f, indent("""{"type":"percentage","percentage":10.0}""", null)!!, 0.001f)
        assertEquals(-5f, indent("""{"type":"length","expr":"calc(10% - 20px)"}""", 150f)!!, 0.001f)
    }

    @Test fun `pixels and words stay`() {
        val own = listOf(IRProperty("ColumnGap", Json.parseToJsonElement("""{"type":"length","px":7.0}""")), IRProperty("RowGap", Json.parseToJsonElement(""""normal"""")))
        assertFalse(GapShares.waits(own)); assertEquals(own, GapShares.settled(own, 150f, 60f))
        assertTrue(GapShares.waits(listOf(IRProperty("Gap", Json.parseToJsonElement("""{"type":"raw","value":"min(1em, 5%)"}""".replace("1em", "16px"))))))
    }
}
