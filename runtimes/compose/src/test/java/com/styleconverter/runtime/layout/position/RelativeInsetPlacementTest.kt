package com.styleconverter.runtime.layout.position

// Wave 58 (lane L44) — a relative box whose inline insets depend on the direction.
// The insets are the converter's output for a `position: relative` box in a 300px
// `direction: rtl` block; the moves are what Chrome 155 paints.
// Fails with RelativeInsetPlacement.resolve returning `properties` unchanged.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RelativeInsetPlacementTest {

    private fun box(insets: String): List<IRProperty> =
        Json.parseToJsonElement("""[{"type":"Position","data":"RELATIVE"},$insets]""").jsonArray.map {
            IRProperty(it.jsonObject.getValue("type").jsonPrimitive.content, it.jsonObject.getValue("data"))
        }

    /** How far the live applier moves the box to the right, in px. */
    private fun move(insets: String, ownRtl: Boolean, containerRtl: Boolean): Float {
        val used = RelativeInsetPlacement.resolve(box(insets), ownRtl, containerRtl)
        val config = PositionExtractor.extractPositionConfig(used.map { it.type to it.data })
        return PositionApplier.resolvedOffset(config).x.value
    }

    private val inlineStart = """{"type":"InsetInlineStart","data":{"px":40}}"""
    private val inlineEnd = """{"type":"InsetInlineEnd","data":{"px":40}}"""
    private val leftAndRight = """{"type":"Left","data":{"px":-60}},{"type":"Right","data":{"px":20}}"""

    @Test
    fun `logical insets follow the direction of the box`() {
        assertEquals(-40f, move(inlineStart, ownRtl = true, containerRtl = true), 0f)
        assertEquals(40f, move(inlineEnd, ownRtl = true, containerRtl = true), 0f)
        // `direction: rtl` on the box alone turns them, `direction: ltr` turns them back.
        assertEquals(-40f, move(inlineStart, ownRtl = true, containerRtl = false), 0f)
        assertEquals(40f, move(inlineStart, ownRtl = false, containerRtl = true), 0f)
    }

    @Test
    fun `the container's direction decides between left and right`() {
        assertEquals(-20f, move(leftAndRight, ownRtl = true, containerRtl = true), 0f)
        assertEquals(-20f, move(leftAndRight, ownRtl = false, containerRtl = true), 0f)
        assertEquals(-60f, move(leftAndRight, ownRtl = true, containerRtl = false), 0f)
    }

    @Test
    fun `two logical insets under rtl - the start one wins`() {
        val both = """{"type":"InsetInlineStart","data":{"px":40}},{"type":"InsetInlineEnd","data":{"px":10}}"""
        assertEquals(-40f, move(both, ownRtl = true, containerRtl = true), 0f)
    }

    @Test
    fun `a percentage stays one`() {
        val used = RelativeInsetPlacement.resolve(
            box("""{"type":"InsetInlineStart","data":10.0}"""), ownRtl = true, containerRtl = true)
        assertEquals(10f, PositionExtractor.extractPositionConfig(used.map { it.type to it.data }).percent?.right)
    }

    @Test
    fun `everything else keeps its list`() {
        val both = box(leftAndRight)
        assertSame(both, RelativeInsetPlacement.resolve(both, ownRtl = false, containerRtl = false))
        val left = box("""{"type":"Left","data":{"px":40}}""")
        assertSame(left, RelativeInsetPlacement.resolve(left, ownRtl = true, containerRtl = true))
        // Out-of-flow boxes have slots of their own (PositionedParentRtlOrigin).
        val absolute = listOf(IRProperty("Position", Json.parseToJsonElement("\"ABSOLUTE\""))) + both.drop(1)
        assertSame(absolute, RelativeInsetPlacement.resolve(absolute, ownRtl = true, containerRtl = true))
    }

    @Test
    fun `the renderer resolves the insets before the style chain reads them`() {
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        assertTrue(source.contains("val effectiveProperties = com.styleconverter.runtime.layout.position.RelativeInsetPlacement.resolve("))
    }
}
