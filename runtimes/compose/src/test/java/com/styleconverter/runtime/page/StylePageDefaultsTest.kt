package com.styleconverter.runtime.page

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Wave 60: a page brings the browser rules with it; outside a page nothing
 * changes. Twin: SwiftUI StylePageDefaultsTests.swift. This module cannot run a
 * composable on the JVM, so the wiring is read from the source.
 */
class StylePageDefaultsTest {

    /** Code lines of one file, `//` lines dropped so prose cannot satisfy a pin. */
    private fun code(path: String): String = File(StylePageExample.repoRoot, path).readLines()
        .filterNot { it.trimStart().startsWith("//") }.joinToString("\n")

    private val runtime = "runtimes/compose/src/main/java/com/styleconverter/runtime"

    @Test
    fun testTheBrowserRulesAreOffOutsideAPage() {
        val flags = code("$runtime/core/renderer/WptCaptureMode.kt")
        assertTrue(flags.contains("val LocalWptCaptureMode = compositionLocalOf { false }"))
        assertTrue(flags.contains("val LocalWptComposedMode = compositionLocalOf { false }"))
        assertTrue(code("$runtime/core/renderer/WptComposedGeometry.kt")
            .contains("val LocalComposedViewport = compositionLocalOf<ComposedViewport?> { null }"))
    }

    /** The flags stand round everything the page composes. */
    @Test
    fun testAPageSwitchesTheBrowserRulesOnByItself() {
        val canvas = code("$runtime/page/StylePageCanvas.kt").substringAfter("fun StylePageCanvas(")
        val outside = canvas.substringBefore("StylePageSheet(")
        assertTrue(outside.contains("LocalWptCaptureMode provides true"))
        assertTrue(outside.contains("LocalWptComposedMode provides true"))
    }

    /** Pictures prove something about an app only while both use one canvas. */
    @Test
    fun testTheTestAppDrawsWithTheRuntimesCanvas() {
        val app = code("apps/android-harness/app/src/main/java/com/styleconverter/test/screenshot/ScreenshotCaptureScreen.kt")
        val canvas = app.substringAfter("private fun ComposedCaptureCanvas(").substringBefore("private fun CompleteView(")
        assertTrue(canvas.contains("StylePageCanvas("))
        assertTrue(canvas.contains("geometry = StylePageGeometry.capture(canvasWidth)"))
        assertFalse("the test app stacks roots itself again", app.contains("CanvasRootHoist"))
    }
}
