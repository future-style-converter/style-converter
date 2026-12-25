package com.styleconverter.runtime.layout.grid

// Wave 56 (lane L16, U1) — JVM pins for GridReportedWidth, on the numbers of
// css-writing-modes/img-intrinsic-size-contribution-001 (wave56-open): a
// 358-px grid with 1-px borders holding one 202-px auto track.

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridReportedWidthTest {

    // The corpus grid: content box 356, track 200 (image) + 2 (item borders).
    private val contentW = 356
    private val track = 202

    @Test
    fun `an auto-width grid reports its container width and keeps the track at x 0`() {
        val w = GridReportedWidth.px(definiteWidth = false, minWidth = contentW, maxWidth = contentW, footprint = track)
        // Reporting 202 here is what made Compose centre the grid by (356-202)/2.
        assertEquals(contentW, w)
        // Packed inside the reported width: LTR start is the left edge…
        assertEquals(0.0, origin(w, rtl = false), 1e-9)
        // …and RTL start is the right edge.
        assertEquals((contentW - track).toDouble(), origin(w, rtl = true), 1e-9)
    }

    @Test
    fun `a grid without a minimum still hugs, a definite one still fills`() {
        // No minimum (fit-content wrapper): the historical hug.
        assertEquals(track, GridReportedWidth.px(false, 0, contentW, track))
        // The hug never exceeds the maximum.
        assertEquals(contentW, GridReportedWidth.px(false, 0, contentW, 500))
        // Unbounded width: the footprint is all there is.
        assertEquals(track, GridReportedWidth.px(false, 0, null, track))
        assertEquals(track, GridReportedWidth.px(true, 0, null, track))
        // A definite width takes the whole box, as before.
        assertEquals(contentW, GridReportedWidth.px(true, 0, contentW, track))
    }

    @Test
    fun `GridRenderer reports and distributes inside the same width`() {
        val src = source()
        // One width feeds both the report and the distribution extent.
        assertTrue(src.contains("val gridW = GridReportedWidth.px("))
        assertTrue(src.contains("minWidth = constraints.minWidth,"))
        assertTrue(src.contains("contentExtent = gridW.toDouble()"))
        assertTrue(src.contains("layout(gridW, totalH"))
    }

    // The left edge of the single track inside a grid of width [w].
    private fun origin(w: Int, rtl: Boolean): Double = GridContentDistribution.trackOrigins(
        trackWidths = listOf(track.toDouble()), gap = 0.0, contentExtent = w.toDouble(),
        justify = GridContentDistribution.Justify.START, rtl = rtl
    ).single()

    // The runtime source, found by walking up to the repo root.
    private fun source(): String {
        val rel = "runtimes/compose/src/main/java/com/styleconverter/runtime/layout/grid/GridRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, rel).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, rel).readText()
    }
}
