package com.styleconverter.runtime.typography

import com.styleconverter.runtime.typography.DecorationColorOps.LineKind
import com.styleconverter.runtime.typography.DecorationOps.LineStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The rows Chrome 155 paints under the bundled Inter face, read off its pictures (wave 58, lane L12). Row 0 is the first
 * row under the baseline. TWIN: DecorationLineRulesTests.swift, the same tables.
 */
class DecorationLineRulesTest {

    /** Font size → first row of underline, overline, line-through, and the number of rows each has. */
    private val solidRows = listOf(
        listOf(10, 1, -11, -4, 1), listOf(12, 1, -13, -5, 1), listOf(14, 1, -15, -5, 1), listOf(16, 1, -17, -6, 1),
        listOf(18, 1, -18, -7, 1), listOf(19, 1, -19, -7, 1), listOf(20, 1, -21, -7, 2), listOf(21, 2, -22, -8, 2),
        listOf(22, 2, -23, -8, 2), listOf(24, 2, -25, -9, 2), listOf(26, 2, -27, -10, 2), listOf(28, 2, -29, -10, 2),
        listOf(30, 2, -32, -11, 3), listOf(32, 2, -34, -12, 3), listOf(36, 2, -38, -13, 3), listOf(40, 2, -43, -15, 4),
        listOf(44, 3, -47, -17, 4), listOf(48, 3, -51, -18, 4), listOf(50, 3, -53, -18, 5), listOf(60, 3, -64, -22, 6),
        listOf(64, 4, -68, -24, 6), listOf(80, 4, -86, -30, 8), listOf(92, 5, -98, -34, 9), listOf(100, 5, -107, -37, 10),
    )

    private fun ops(size: Int, kind: LineKind, style: LineStyle, thickness: Float? = null, offset: Float? = null) =
        DecorationColorOps.ops(
            DecorationColorOps.bands(
                lineCount = 1, fontSizePx = size.toFloat(), autoThicknessPx = DecorationLineRules.autoThickness(size.toFloat()),
                explicitThicknessPx = thickness, lines = listOf(DecorationColorOps.DecorationLine(kind, null)),
                lineBaseline = { 100f }, lineLeft = { 20f }, lineRight = { 210f }, underlineOffsetPx = offset,
            ),
            style,
        ).map { it.op }

    /** (first row, rows) of every band, counted from the baseline. */
    private fun rows(ops: List<DecorationOps.Op>) =
        ops.map { it as DecorationOps.Op.Band }.map { (it.top - 100f) to it.height }

    @Test
    fun `a solid line starts and ends where Chrome's does at every size`() {
        for ((size, under, over, strike, count) in solidRows) {
            fun row(top: Int) = listOf(top.toFloat() to count.toFloat())
            assertEquals("underline at $size px", row(under), rows(ops(size, LineKind.UNDERLINE, LineStyle.SOLID)))
            assertEquals("overline at $size px", row(over), rows(ops(size, LineKind.OVERLINE, LineStyle.SOLID)))
            assertEquals("line-through at $size px", row(strike), rows(ops(size, LineKind.LINE_THROUGH, LineStyle.SOLID)))
        }
    }

    @Test
    fun `a declared thickness is rounded, an automatic one loses its fraction`() {
        assertEquals(listOf(1f to 2f), rows(ops(32, LineKind.UNDERLINE, LineStyle.SOLID, thickness = 1.5f)))
        assertEquals(listOf(2f to 3f), rows(ops(32, LineKind.UNDERLINE, LineStyle.SOLID, thickness = 2.7f)))
        assertEquals(listOf(-13f to 6f), rows(ops(32, LineKind.LINE_THROUGH, LineStyle.SOLID, thickness = 6f)))
        // css-text-decor/text-decoration-dotted-001: 5, 10, 15 px between baseline and dots.
        assertEquals(listOf(5f, 10f, 15f), listOf(10f, 20f, 30f).map(DecorationLineRules::underlineGap))
    }

    @Test
    fun `a double line is two lines, the second away from the text`() {
        fun tops(size: Int, kind: LineKind) = rows(ops(size, kind, LineStyle.DOUBLE)).map { it.first.toInt() }
        assertEquals(listOf(1, 4), tops(16, LineKind.UNDERLINE))
        assertEquals(listOf(2, 5), tops(24, LineKind.UNDERLINE))
        assertEquals(listOf(3, 9), tops(50, LineKind.UNDERLINE))
        assertEquals(listOf(-17, -20), tops(16, LineKind.OVERLINE))
        assertEquals(listOf(-53, -59), tops(50, LineKind.OVERLINE))
        assertEquals(listOf(-6, -4), tops(16, LineKind.LINE_THROUGH))
        assertEquals(listOf(-9, -5), tops(24, LineKind.LINE_THROUGH))
        assertEquals(listOf(-18, -12), tops(50, LineKind.LINE_THROUGH))
    }

    @Test
    fun `an underline offset moves double and wavy lines too`() {
        assertEquals(listOf(5f to 3f, 9f to 3f), rows(ops(32, LineKind.UNDERLINE, LineStyle.DOUBLE, offset = 5f)))
        assertEquals(listOf(9f to 3f, 13f to 3f), rows(ops(32, LineKind.UNDERLINE, LineStyle.DOUBLE, offset = 8.5f)))
        // The wave: rows 4 to 14 in Chrome, so its middle is in row 9.
        assertEquals(109.5f, (ops(32, LineKind.UNDERLINE, LineStyle.WAVY, offset = 5f).single() as DecorationOps.Op.Wave).centerY, 0f)
    }

    @Test
    fun `the wave has Blink's period and reach`() {
        fun wave(size: Int, kind: LineKind) = ops(size, kind, LineStyle.WAVY).single() as DecorationOps.Op.Wave
        // css-text-decor/text-decoration-style-multiple: a green wave through 50 px letters.
        assertEquals(DecorationOps.Op.Wave(20f, 210f, 82.5f, 23f, 16.5f, 5f), wave(50, LineKind.LINE_THROUGH))
        assertEquals(listOf(9f, 11f, 15f, 23f), listOf(16, 24, 32, 50).map { wave(it, LineKind.UNDERLINE).period })
        assertEquals(listOf(5.5f, 8.5f, 10.5f, 16.5f), listOf(16, 24, 32, 50).map { wave(it, LineKind.UNDERLINE).reach })
        assertEquals(listOf(4.5f, 5.5f, 6.5f, 9.5f), listOf(16, 24, 32, 50).map { wave(it, LineKind.UNDERLINE).centerY - 100f })
        assertEquals(listOf(-19.5f, -27.5f, -37.5f, -58.5f), listOf(16, 24, 32, 50).map { wave(it, LineKind.OVERLINE).centerY - 100f })
        assertEquals(listOf(-5.5f, -8.5f, -11.5f, -17.5f), listOf(16, 24, 32, 50).map { wave(it, LineKind.LINE_THROUGH).centerY - 100f })
    }
}
