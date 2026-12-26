package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Wave 58 L19: `max-height: fit-content` caps an inset-stretched box at its content. */
class Wave58FitContentStretchTest {
    private fun json(s: String) = Json.parseToJsonElement(s)

    @Test
    fun `an abspos box capped by max-height fit-content is not stretched`() {
        // css-position/position-absolute-fit-content
        val props = listOf("Position" to "\"ABSOLUTE\"", "Top" to """{"px":0}""", "Bottom" to """{"px":0}""",
            "Left" to """{"px":0}""", "Right" to """{"px":0}""",
            "MaxHeight" to """{"type":"fit-content","maxSize":null}""")
            .map { IRProperty(it.first, json(it.second)) }
        val out = AbsposInsetStretch.inject(props, ContainingBlock(widthPx = 100f, heightPx = 200f))
        assertFalse(out.any { it.type == "Height" })
        assertEquals(1, out.count { it.type == "Width" })
    }
}
