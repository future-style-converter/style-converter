package com.styleconverter.runtime.typography

// Wave 56 (lane L18, U2) — `text-underline-offset` places the underline row
// (css-text-decor-4 §2.5). Pinned on the VERBATIM wire of css-text-decor/
// text-decoration-inset-007's heading; its reference has the baseline on row
// 160 and the underline on rows 170-172. Twin of InstalledNamedFontsTests.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.DecorationColorOps.DecorationLine
import com.styleconverter.runtime.typography.DecorationColorOps.LineKind
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnderlineOffsetBandTest {

    /** text-decoration-inset-007__1__0's own declarations, unedited. */
    private val inset007 = """[{"type": "Position", "data": "ABSOLUTE"}, {"type": "TextDecorationSkipInk", "data": "NONE"}, {"type": "TextDecorationColor", "data": {"srgb": {"r": 0, "g": 0, "b": 0}, "original": "black"}}, {"type": "TextUnderlineOffset", "data": {"type": "length", "px": 10}}, {"type": "FontSize", "data": {"px": 32, "original": {"type": "length", "px": 32}}}, {"type": "FontWeight", "data": {"weight": 700, "original": "bold"}}, {"type": "MarginTop", "data": {"px": 21.44}}, {"type": "MarginBottom", "data": {"px": 21.44}}]"""

    /** The offset as the renderer reads it. */
    private val properties = Json.parseToJsonElement(inset007).jsonArray.map { it.jsonObject }
        .map { IRProperty(it["type"]!!.jsonPrimitive.content, it["data"]!!) }
    private val offsetPx = UnderlineOffset.declaredPx(properties)!!

    private fun tops(lines: List<DecorationLine>, offset: Float?, thickness: Float? = null) =
        DecorationColorOps.bands(
            lineCount = 1, fontSizePx = 32f, autoThicknessPx = 3f, explicitThicknessPx = thickness,
            lines = lines, lineBaseline = { 160f }, lineLeft = { 16f }, lineRight = { 268f },
            underlineOffsetPx = offset
        ).map { it.top }

    @Test
    fun theLengthReplacesTheThicknessGap() {
        val underline = listOf(DecorationLine(LineKind.UNDERLINE, null))
        // The reference's row; with and without a declared thickness.
        assertEquals(listOf(170f), tops(underline, offsetPx))
        assertEquals(listOf(170f), tops(underline, offsetPx, thickness = 10f))
        // `auto` keeps the thickness-derived gap: half of it, rounded up.
        assertEquals(listOf(162f), tops(underline, null))
        // Overline and line-through do not know the property.
        val others = listOf(DecorationLine(LineKind.OVERLINE, null), DecorationLine(LineKind.LINE_THROUGH, null))
        assertEquals(tops(others, null), tops(others, offsetPx))
    }

    @Test
    fun anOffsetWithoutAnOwnerStandsDown() {
        // text-decoration-inset-009: two underlines, one offset on the wire.
        val two = List(2) { DecorationLine(LineKind.UNDERLINE, null) }
        assertNull(DecorationColorOps.ownedUnderlineOffset(offsetPx, two))
        // The label's own call: attributed for one underline, dropped for two.
        assertEquals(offsetPx, UnderlineOffset.forLabel(properties, two.take(1))!!, 0f)
        assertNull(UnderlineOffset.forLabel(properties, two))
        assertNull(UnderlineOffset.forLabel(emptyList(), two))
        assertEquals(tops(two, null), tops(two, offsetPx))
        // The ranged painter, taken for a lowered word: the same rule, until a
        // box has a range (and then an offset) of its own.
        assertNull(UnderlineOffset.forRanges(properties, two))
        val ranged = two.take(1) + two[1].copy(extent = DecorationExtent(start = 0, end = 1))
        assertEquals(offsetPx, UnderlineOffset.forRanges(properties, ranged)!!, 0f)
    }

    /** text-decoration-inset-012: 32 px letters in vertical text. Chrome's line starts 5 px under their baseline, at any
     *  thickness; at 16, 22, 50 and 64 px 3, 4, 8 and 9 px. */
    @Test
    fun verticalTextIsUnderlinedUnderTheEmBox() {
        val gaps = listOf(16f, 22f, 32f, 50f, 64f).map(DecorationLineRules::verticalUnderlineGap)
        assertEquals(listOf(3f, 4f, 5f, 8f, 9f), gaps)
        fun top(thickness: Float?, offset: Float?) = DecorationColorOps.bands(
            lineCount = 1, fontSizePx = 32f, autoThicknessPx = 3.2f, explicitThicknessPx = thickness,
            lines = listOf(DecorationLine(LineKind.UNDERLINE, null)), lineBaseline = { 160f }, lineLeft = { 16f },
            lineRight = { 268f }, underlineOffsetPx = offset, underEmBox = true).single().top
        assertEquals(listOf(165f, 165f, 170f), listOf(top(null, null), top(10f, null), top(null, 10f)))
        fun flow(vararg p: Pair<String, String>) =
            UnderlineOffset.isUnderEmBox(p.map { IRProperty(it.first, Json.parseToJsonElement("\"${it.second}\"")) })
        assertTrue(flow("WritingMode" to "VERTICAL_RL"))
        assertEquals(false, flow("WritingMode" to "SIDEWAYS_RL"))
        assertEquals(false, flow("WritingMode" to "VERTICAL_LR", "TextOrientation" to "SIDEWAYS"))
        assertEquals(false, flow())
    }

    /** The label hands the property to the band painter (source-level pin: a
     *  composable cannot run in this JVM suite). */
    @Test
    fun theRendererPassesTheOffset() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir), path).readText()
        assertTrue(source.contains("underlineOffsetPx = underlineOffsetPx"))
        assertTrue(source.contains(".forLabel(properties, decorationRequests)"))
    }
}
