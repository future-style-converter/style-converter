package com.styleconverter.runtime.layout.position

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 58 (lane L1): the composed page asks for [PagePlacement]'s rewrites. Twin: SwiftUI PagePlacementTests.swift. */
class PagePlacementTest {

    @Test
    fun `the capture canvas calls the rewrites`() {
        val path = "apps/android-harness/app/src/main/java/com/styleconverter/test/screenshot/ScreenshotCaptureScreen.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val screen = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        val call = screen.substringAfter("        ComposedCaptureCanvas(\n").substringBefore("rootImagePlan")
        assertTrue(call, call.contains("position.PagePlacement.rewrite(roots)"))
    }
}
