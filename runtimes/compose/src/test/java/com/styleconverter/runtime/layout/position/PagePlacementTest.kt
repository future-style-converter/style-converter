package com.styleconverter.runtime.layout.position

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 58 (lane L1): the composed page asks for [PagePlacement]'s rewrites. Twin: SwiftUI PagePlacementTests.swift. */
class PagePlacementTest {

    @Test
    fun `the page canvas calls the rewrites`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/page/StylePageCanvas.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val screen = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        val call = screen.substringAfter("fun StylePageCanvas(\n").substringBefore("rootImagePlan")
        // Wave 62 put one more rewrite in between; the order is part of the rule, so all three are named.
        // Wave 63: and the document says whether the last one, for sticky boxes, has anything to look for.
        assertTrue(call, call.replace(Regex("\\s+"), "").contains(
            "PagePlacement.rewrite(com.styleconverter.runtime.layout.position.PlacedInForce.page(" +
                "com.styleconverter.runtime.core.renderer.LateLengths.page(document.roots),surface,dark),document.mayStick)"))
    }
}
