// Wave 59 (lane L3) — which font sizes keep their value under `<code>`
// (FontSizeOrigin, PhraseMember.sizeFactor). The FontSize values are converter
// output; every expected size was read from Chrome 155 with getComputedStyle.
// Twin: FontSizeOriginTests.swift.
package com.styleconverter.runtime.typography

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.typography.inline.PhraseMember
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FontSizeOriginTest {

    private fun size(json: String) = IRProperty("FontSize", Json.parseToJsonElement(json))

    private val em = size("""{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}""")
    private val rem = size("""{"original":{"type":"length","original":{"v":1.5,"u":"REM"}}}""")
    private val percent = size("""{"original":{"type":"percentage","value":150}}""")
    private val px24 = size("""{"px":24,"original":{"type":"length","px":24}}""")
    private val px16 = size("""{"px":16,"original":{"type":"length","px":16}}""")
    private val code = IRProperty("FontFamily", Json.parseToJsonElement("""["monospace"]"""))

    /** The list a child of [parent] works with, as the renderer resolves it. */
    private fun resolved(own: IRProperty, parent: IRProperty? = null): List<IRProperty> {
        val ctx = DynamicValueResolver.Context(
            parentFontSizePx = DynamicValueResolver.fontSizePxOf(listOfNotNull(parent)) ?: 16f,
            parentFontSize = parent?.data)
        return DynamicValueResolver.resolve(listOf(own), emptyMap(), ctx).properties
    }

    /** Size of a `<code>` in a paragraph with [host]. */
    private fun codePx(host: List<IRProperty>): Float =
        PhraseMember.sizeFactor(code, host) * DynamicValueResolver.fontSizePxOf(host)!!

    @Test
    fun `an em or a percentage of the default size takes the monospaced step`() {
        assertEquals(19.5f, codePx(resolved(em)))
        assertEquals(19.5f, codePx(resolved(percent)))
    }

    @Test
    fun `an absolute size does not`() {
        assertEquals(24f, codePx(resolved(px24)))
        assertEquals(24f, codePx(resolved(rem)))
    }

    @Test
    fun `rlh is relative to a font, rem is not`() {
        assertFalse(FontSizeOrigin.isAbsolute(size("""{"original":{"type":"length","original":{"v":1.5,"u":"RLH"}}}""").data))
        assertTrue(FontSizeOrigin.isAbsolute(rem.data))
    }

    @Test
    fun `an em of an absolute size does not either`() {
        assertEquals(24f, codePx(resolved(em, px16)))
        assertEquals(24f, codePx(resolved(percent, px16)))
        // The bit goes on to the next level; an em of an em has none.
        assertEquals(36f, codePx(resolved(em, resolved(em, px16).single())))
        assertEquals(29.25f, codePx(resolved(em, resolved(em).single())))
    }

    @Test
    fun `a heading's own size is an em`() {
        fun h2(vararg inherited: IRProperty) = UAElementFontRule.apply("h2", emptyList(), inherited.toList())
        assertEquals(19.5f, codePx(h2()))
        assertEquals(24f, codePx(h2(px16)))
    }

    @Test
    fun `an em in a member of an absolute line keeps the bit`() {
        assertEquals(1f, PhraseMember.sizeFactor(code, listOf(em, px16)))
        assertEquals(13f / 16f, PhraseMember.sizeFactor(code, listOf(em)))
    }

    @Test
    fun `the resolved value still says what was written`() {
        // Only an absolute parent changes the text of the declaration.
        assertEquals("EM", Regex("\"u\":\"(\\w+)\"").find(resolved(em).single().data.toString())!!.groupValues[1])
        assertTrue(FontSizeOrigin.isAbsolute(resolved(em, px16).single().data))
        assertFalse(FontSizeOrigin.isAbsolute(size("""{"px":18,"original":{"type":"absolute","keyword":"large"}}""").data))
        assertFalse(FontSizeOrigin.isAbsolute(null))
    }
}
