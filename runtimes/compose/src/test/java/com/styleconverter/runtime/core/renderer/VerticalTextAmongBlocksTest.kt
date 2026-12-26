package com.styleconverter.runtime.core.renderer

// Wave 58 (L5 U7) — text beside a block child in a vertical container, on the
// recorded document of css-text-decor/text-decoration-inset-orthogonal-block-001
// (tools/titan/runs/wave57-final). Swift twin: VerticalTextAmongBlocksTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalTextAmongBlocksTest {

    private fun host(): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$WIRE]}""")).single()

    private fun IRComponent.with(type: String, value: String) =
        copy(properties = properties.filter { it.type != type } + IRProperty(type, JsonPrimitive(value)))

    @Test
    fun `each text entry becomes a block between its siblings`() {
        val flow = VerticalTextAmongBlocks.of(host())!!
        assertEquals(listOf("vertical", "horizontal", "text"), flow.component.children!!.map { it._text })
        assertNull(flow.component._text)
        assertNull(flow.component.runs)
        // `sideways-lr`: blocks go left to right, lines start at the bottom.
        assertFalse(flow.blockRtl)
        assertTrue(flow.fromBottom)
        // `text-indent` moves the first line only.
        assertEquals(listOf(false, false, true),
            flow.component.children!!.map { c -> c.properties.any { it.type == "TextIndent" } })
        // Rewritten once: the result is no candidate again.
        assertNull(VerticalTextAmongBlocks.of(flow.component))
    }

    @Test
    fun `the writing mode gives the side and the end`() {
        val rl = VerticalTextAmongBlocks.of(host().with("WritingMode", "VERTICAL_RL"))!!
        assertTrue(rl.blockRtl)
        assertFalse(rl.fromBottom)
    }

    @Test
    fun `any other container keeps its flow`() {
        val host = host()
        assertNull(VerticalTextAmongBlocks.of(host.with("WritingMode", "HORIZONTAL_TB")))
        assertNull(VerticalTextAmongBlocks.of(host.with("Direction", "RTL")))
        assertNull(VerticalTextAmongBlocks.of(host.with("WhiteSpace", "PRE")))
        // An inline, a floated or an absolute child makes no block of its own.
        for ((type, value) in listOf("Display" to "INLINE_BLOCK", "Float" to "LEFT", "Position" to "ABSOLUTE")) {
            assertNull(VerticalTextAmongBlocks.of(host.copy(children = host.children!!.map { it.with(type, value) })))
        }
    }

    private companion object {
        const val WIRE = """
{"id":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1-166","name":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1","properties":[{"type":"WritingMode","data":"SIDEWAYS_LR"},{"type":"TextIndent","data":{"type":"length","px":40}},{"type":"FontSize","data":{"px":64,"original":{"type":"length","px":64}}}],"text":"verticaltext","meta":{"sourceTag":"u","decorations":[{"line":"underline","inset":"10px"}],"runs":[{"text":"vertical"},{"child":"text-decoration-inset-orthogonal-block-001__0__0"},{"text":"text"}]}},
{"id":"text-decoration-inset-orthogonal-block-001__0__0-167","name":"text-decoration-inset-orthogonal-block-001__0__0","properties":[{"type":"WritingMode","data":"HORIZONTAL_TB"}],"slot":{"parent":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1-166"},"text":"horizontal"}
"""
    }
}
