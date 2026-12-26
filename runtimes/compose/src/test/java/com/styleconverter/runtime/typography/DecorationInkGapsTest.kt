package com.styleconverter.runtime.typography

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.geometry.Size
import com.styleconverter.runtime.typography.DecorationColorOps.LineKind
import com.styleconverter.runtime.typography.DecorationOps.LineStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The arithmetic of the gaps around descenders; the outlines are Inter's at 32 px. TWIN: DecorationInkGapsTests.swift. */
class DecorationInkGapsTest {

    /** ",": four straight pieces. */
    private val comma = floatArrayOf(2f, 5.61f, 3.38f, -3.25f, 3.38f, -3.25f, 6.59f, -3.25f, 6.59f, -3.25f, 4.16f, 5.61f, 4.16f, 5.61f, 2f, 5.61f)
    /** The stem of "p", down to 6.53. */
    private val stem = floatArrayOf(2.47f, 6.53f, 2.47f, -17.47f, 5.28f, -5f, 5.28f, 6.53f, 5.28f, 6.53f, 2.47f, 6.53f)

    /** What the label asks for an automatic underline: half a pixel inside its rows. */
    private fun gap(outline: FloatArray, x: Float): Pair<Float, Float>? {
        val (top, bottom) = DecorationInkGaps.rows(2f, 3.2f, LineStyle.SOLID, LineKind.UNDERLINE)
        return DecorationInkGaps.inkBetween(outline, top + 0.5f, bottom - 0.5f)?.let { DecorationInkGaps.gap(x, it, 3.2f) }
    }

    @Test
    fun `the gap is the ink between the rows and one thickness on both sides`() {
        // Chrome 155 at 32 px, letters starting at 100: "p" is free from 99 to 108, "," from 99 to 108 too.
        assertEquals(99f to 108f, gap(stem, 100f))
        assertEquals(99f to 108f, gap(comma, 100f))
        // Never more than 13 px of clearance.
        assertEquals(87f to 118f, DecorationInkGaps.gap(100f, 0f to 5f, 40f))
    }

    @Test
    fun `ink beside the rows leaves no gap`() {
        assertNull(DecorationInkGaps.inkBetween(comma, 5.7f, 9f))
        assertNull(DecorationInkGaps.inkBetween(FloatArray(0), 0f, 9f))
        // A letter whose foot is a level piece on the first row does.
        assertEquals(2f to 4.16f, DecorationInkGaps.inkBetween(comma, 5.61f, 9f))
    }

    @Test
    fun `the rows are those the style paints`() {
        assertEquals(3f to 14f, DecorationInkGaps.rows(3f, 5f, LineStyle.DOUBLE, LineKind.UNDERLINE))
        val (top, bottom) = DecorationInkGaps.rows(3f, 5f, LineStyle.WAVY, LineKind.UNDERLINE)
        // Chrome paints the 50 px wave from row 2 to row 16.
        assertEquals(2.2f, top, 0.1f)
        assertEquals(16.8f, bottom, 0.1f)
    }

    @Test
    fun `only letters that keep their shape are asked`() {
        for (c in "gyjpqQ,;(ç") assertTrue("$c", DecorationInkGaps.mayLeaveGap(c.code))
        // Hebrew and the Latin letters beside it too: this layout knows where they stand (SwiftUI's does not, and its
        // twin test pins that a mixed line has no gap there).
        for (c in "קןHagaאyb") assertTrue("$c", DecorationInkGaps.mayLeaveGap(c.code))
        // Arabic joins its letters, Devanagari stacks them, Chinese is never skipped; a space has no ink.
        for (c in "عद国、 ") assertFalse("$c", DecorationInkGaps.mayLeaveGap(c.code))
    }

    /** A line of 20,000 descenders: with one clip inside the other the stack ended before the line did. */
    @Test
    fun `all gaps of a line are cut out in one step`() {
        val calls = HashMap<String, Int>()
        val canvas = java.lang.reflect.Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Canvas::class.java)) { _, method, _ ->
            calls.merge(method.name.substringBefore('-'), 1, Int::plus); null
        } as Canvas
        val band = DecorationColorOps.ColoredBand(0f, 10f, 200_000f, 1f, null)
        var drawn = 0
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(200_000f, 20f)) {
            with(DecorationInkGaps) { cutOut(List(20_000) { it * 10f to it * 10f + 3 }, band) { drawn++ } }
        }
        assertEquals(1, drawn)
        assertEquals(20_000, calls["clipRect"])
        // One is CanvasDrawScope.draw's own.
        assertEquals(2, calls["save"])
    }

    @Test
    fun `the gaps of a layout are found once`() {
        val cache = DecorationInkGaps.Cache()
        val band = DecorationColorOps.ColoredBand(0f, 10f, 50f, 1f, null)
        var found = 0
        val find = { found++; listOf(1f to 2f) }
        val (one, other) = Any() to Any()
        repeat(3) { assertEquals(listOf(1f to 2f), cache.gaps(one, band, LineStyle.SOLID, find)) }
        assertEquals(1, found)
        // Another line, another style and another layout have gaps of their own.
        cache.gaps(one, band.copy(line = 1), LineStyle.SOLID, find)
        cache.gaps(one, band, LineStyle.DOUBLE, find)
        cache.gaps(other, band, LineStyle.SOLID, find)
        assertEquals(4, found)
    }
}
