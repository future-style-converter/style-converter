package com.styleconverter.runtime.page

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.sides.BorderPixelSnap
import com.styleconverter.runtime.page.StylePageExample.number
import com.styleconverter.runtime.typography.SystemUiLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 60: an app's page is measured for its own screen, the pictures as before. Twin: SwiftUI StylePageMetricsTests.swift. */
class StylePageMetricsTest {

    private fun width(css: Float, density: Float, device: Boolean): Float = try {
        BorderPixelSnap.bind(density, wptCaptureMode = true, device = device)
        BorderPixelSnap.snap(css)
    } finally {
        BorderPixelSnap.bind(1f, wptCaptureMode = true)
    }

    /** Whole device pixels, rounded down, at least one (css-values-4 §6.1.1); the numbers of the design. */
    @Test
    fun testBordersAreWholePixelsOfTheScreen() {
        assertEquals(1.333f, width(1.5f, 3f, device = true), 0.001f)
        assertEquals(0.333f, width(0.4f, 3f, device = true), 0.001f)
        assertEquals(0.762f, width(1f, 2.625f, device = true), 0.001f)
        for (css in listOf(1.5f, 0.4f)) assertEquals(1f, width(css, 3f, device = false), 0f)
    }

    /** Roboto's line is a pixel higher than SF's at 16px. */
    @Test
    fun testTheSystemFontsLineIsTheOneOfTheFontDrawn() {
        assertEquals(18.0, SystemUiLine.linePx(16.0), 0.0)
        assertEquals(19.0, SystemUiLine.linePx(16.0, SystemUiLine.Font(0.927734, 0.244141)), 0.0)
    }

    @Test
    fun testOnlyAnAppsPageIsMeasuredForTheDevice() {
        assertEquals(StylePageMetrics.REFERENCE, StylePageGeometry.capture().metrics)
        assertEquals(StylePageMetrics.DEVICE, StylePageGeometry.page(360.dp, 640.dp).metrics)
        assertEquals(StylePageMetrics.DEVICE, StylePageGeometry.host(360.dp, 640.dp).metrics)
        val runtime = File(StylePageExample.repoRoot, "runtimes/compose/src/main/java/com/styleconverter/runtime")
        assertTrue(File(runtime, "page/StylePageMetrics.kt").readText()
            .contains("val LocalStylePageMetrics = compositionLocalOf { StylePageMetrics.REFERENCE }"))
        assertTrue(File(runtime, "page/StylePageCanvas.kt").readText().contains("LocalStylePageMetrics provides geometry.metrics"))
    }
}
