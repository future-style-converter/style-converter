package com.styleconverter.runtime.layout.position

// Wave 57 L15 U2 — a `ch`-sized box publishes its size to its absolutely
// positioned children. The wire is css-values/ch-unit-001's, verbatim. On the
// JVM no font can be measured, so `ch` is the spec's fallback of half the font
// size (css-values-4 §6.1.1): 10ch at 16 px reads 80 here, 101 on a device.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AbsposChContainingBlockTest {

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** The red container (first block of the test). */
    private val container = listOf(
        prop("Position", "\"RELATIVE\""),
        prop("Height", """{"type":"length","original":{"v":10,"u":"CH"}}"""),
        prop("Width", """{"type":"length","original":{"v":5,"u":"CH"}}"""),
        prop("Float", "\"LEFT\""),
    )

    /** What the renderer publishes for the children of [properties]. */
    private fun published(properties: List<IRProperty>) = AbsposChContainingBlock.filling(
        DynamicValueResolver.childContainingBlock(properties, ContainingBlock(358f, null), wptCaptureMode = true), properties)

    @Test
    fun `ch-unit-001 - the span is stretched to the container's 10ch`() {
        val block = published(container)
        assertEquals(80f, block.absHeightPx!!, 0.01f)
        assertEquals(40f, block.absWidthPx!!, 0.01f)
        // The abspos-only channels: an in-flow percentage still sees "unknown".
        assertNull(block.heightPx)
        assertNull(block.widthPx)
        // The child's side, as the out-of-flow branch of the renderer does it.
        val span = listOf(prop("Position", "\"ABSOLUTE\""), prop("Top", """{"px":0}"""), prop("Bottom", """{"px":0}"""))
        val sized = AbsposInsetStretch.inject(span, block.copy(heightPx = block.absHeightPx))
        assertEquals("""{"type":"length","px":80.0}""", sized.single { it.type == "Height" }.data.toString())
    }

    @Test
    fun `ch follows the box's own font size`() {
        val big = published(container + prop("FontSize", """{"px":32}"""))
        assertEquals(160f, big.absHeightPx!!, 0.01f)
    }

    @Test
    fun `other sizes and border-box boxes are left alone`() {
        val px = listOf(prop("Height", """{"type":"length","px":50}"""), prop("Width", "\"auto\""))
        val block = ContainingBlock(null, 50f)
        assertSame(block, AbsposChContainingBlock.filling(block, px))
        // A border-box size still contains its bands: unknown, not wrong.
        assertNull(published(container + prop("BoxSizing", "\"BORDER_BOX\"")).absHeightPx)
    }
}
