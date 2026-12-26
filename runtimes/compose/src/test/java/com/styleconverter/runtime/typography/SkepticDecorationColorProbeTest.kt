package com.styleconverter.runtime.typography

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SKEPTIC PROBE (wave 22, lane DECOR review) — edge cases the lane's own
 * suites do not cover. (EC1 and EC2 compared with two older emitters that
 * wave 58 removed; DecorationLineRulesTest has their rows.)
 */
class SkepticDecorationColorProbeTest {

    /** EC3 — an EMPTY INTERIOR visual line is skipped. */
    @Test
    fun emptyInteriorVisualLineIsSkipped() {
        val left = { i: Int -> 0f }
        val right = { i: Int -> if (i == 1) 0f else 74f }   // line 1 empty
        val base = { i: Int -> 236f + i * 20f }
        val got = DecorationColorOps.bands(
            lineCount = 3, fontSizePx = 16f,
            autoThicknessPx = DecorationLineRules.autoThickness(16f),
            explicitThicknessPx = null,
            lines = DecorationColorOps.resolve(null, true, true, true),
            lineBaseline = base, lineLeft = left, lineRight = right
        )
        assertEquals(6, got.size)   // 2 painted lines x 3 kinds
        // The third line's three rows are the first line's, two line boxes down.
        assertEquals(got.take(3).map { it.top + 40f }, got.drop(3).map { it.top })
    }

    /** EC4 — an EMPTY (non-null) wire is AUTHORITATIVE and paints nothing.
     *
     *  This probe used to document the contract HOLE (the old
     *  "authoritative when present" gate was keyed on NON-EMPTY, so a wire
     *  whose every entry failed to map — all `blink` — silently re-enabled
     *  the legacy flag path and painted lines from the merged flat bag).
     *  Wave-22 lane DECOR closed it: presence alone is authoritative, and
     *  the two painters additionally suppress the platform built-ins on
     *  `wire != null` rather than on "resolved list non-empty" (Compose
     *  `paintedTextStyle`, iOS `overlayOwns`). */
    @Test
    fun emptyNonNullWireIsAuthoritativeAndPaintsNothing() {
        val got = DecorationColorOps.resolve(emptyList(), true, false, false)
        assertEquals(0, got.size)
    }

    /** EC5 — ops() on a ZERO-WIDTH band (reachable only through a direct
     *  call; `bands` filters these) must not emit a negative-extent op. */
    @Test
    fun zeroWidthBandEmitsNoNegativeExtentOps() {
        for (style in DecorationOps.LineStyle.values()) {
            val ops = DecorationColorOps.ops(
                listOf(DecorationColorOps.ColoredBand(10f, 20f, 0f, 2f, null)), style
            )
            ops.forEach { c ->
                when (val o = c.op) {
                    is DecorationOps.Op.Band ->
                        assertTrue("$style band width ${o.width}", o.width >= 0f)
                    is DecorationOps.Op.Dot ->
                        assertTrue("$style dot radius ${o.radius}", o.radius >= 0f)
                    is DecorationOps.Op.Wave ->
                        assertTrue("$style wave ${o.left}..${o.right}", o.right >= o.left)
                }
            }
        }
    }

    /** EC6 — colour tagging survives the DOTTED expander per band: two bands
     *  in different colours must not bleed into one another. */
    @Test
    fun dottedExpansionKeepsEachBandsOwnColour() {
        val blue = DecorationColorOps.Rgba(0f, 0f, 1f)
        val gray = DecorationColorOps.Rgba(0.5f, 0.5f, 0.5f)
        val ops = DecorationColorOps.ops(
            listOf(
                DecorationColorOps.ColoredBand(0f, 0f, 20f, 2f, blue),
                DecorationColorOps.ColoredBand(0f, 10f, 20f, 2f, gray)
            ),
            DecorationOps.LineStyle.DOTTED
        )
        val half = ops.size / 2
        assertTrue(ops.isNotEmpty() && ops.size % 2 == 0)
        assertTrue(ops.take(half).all { it.color == blue })
        assertTrue(ops.drop(half).all { it.color == gray })
    }
}
