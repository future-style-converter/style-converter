package com.styleconverter.runtime.columns

// Wave 58, lane L25, U10 (and U9): the boxes of WPT css-overflow/
// line-clamp/discard/discard-multicol-001, -002 and -004 (per-test IR). One glyph is one px.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MulticolDiscardEllipsisTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun rel(type: String, v: Int, unit: String) =
        p(type, """{"type":"length","original":{"v":$v,"u":"$unit"}}""")

    private val text = "Line 1 Line 2 Line 3 Line 4 Line 5 Line 6 Line 7"
    private val box = listOf(p("ColumnCount", "3"), rel("Width", 27, "CH"), rel("Height", 2, "LH"),
        rel("ColumnGap", 1, "CH"))
    private val discard = p("Continue", "\"DISCARD\"")
    private val ellipsis = p("BlockEllipsis", """{"type":"auto"}""")
    private fun lines(props: List<IRProperty>, s: String = text) =
        MulticolDiscardEllipsis.lines(DynamicValueResolver.resolve(props, emptyMap(), DynamicValueResolver.Context(isPage = true)).properties, s, 8.33f) { it.length.toFloat() }

    @Test
    fun `discard-multicol-002 marks line 6`() {
        assertEquals(listOf("Line 1", "Line 2", "Line 3", "Line 4", "Line 5", "Line 6…"),
            lines(box + discard + ellipsis))
    }

    @Test
    fun `no marker without discard, without block-ellipsis, or when all fits`() {
        assertNull(lines(box + ellipsis))
        assertNull(lines(box + discard)) // -001
        assertNull(lines(box + discard + p("BlockEllipsis", """{"type":"none"}""")))
        assertNull(lines(box + discard + ellipsis, "Line 1 Line 2"))
    }

    @Test
    fun `a px height counts lines by a px line height`() {
        val px = listOf(p("ColumnCount", "3"), p("Height", """{"type":"length","px":45}"""),
            p("LineHeight", """{"px":20,"original":{"type":"length","px":20}}"""), discard, ellipsis)
        assertEquals(6, MulticolDiscardEllipsis.clamp(px)?.lines)
        // Without one it is the page's: 20px for a font of 16.
        assertEquals(6, MulticolDiscardEllipsis.clamp(px.filterNot { it.type == "LineHeight" })?.lines)
    }

    @Test
    fun `discard-multicol-004 does not cap a column box at max-lines`() {
        val maxLines = p("MaxLines", """{"type":"count","value":5}""")
        assertEquals(Int.MAX_VALUE, ComponentRenderer.placeholderMaxLines(box + discard + maxLines))
        // The same declaration on a plain block still caps.
        assertEquals(5, ComponentRenderer.placeholderMaxLines(listOf(maxLines)))
        assertEquals(5, ComponentRenderer.placeholderMaxLines(listOf(maxLines, p("ColumnWidth", "\"auto\""))))
    }
}
