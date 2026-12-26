package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 58 (lane L1): `position` on a `display: contents` box does nothing. Twin: SwiftUI ContentsPositionTests.swift. */
class ContentsPositionTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private val oof001 = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-display__display-contents-oof-001__0-211","name":"wpt__css-display__display-contents-oof-001__0","properties":[],"text":"You should see the word PASS and no red below.","meta":{"sourceTag":"p","role":"ws-after"}},
        {"id":"wpt__css-display__display-contents-oof-001__1-212","name":"wpt__css-display__display-contents-oof-001__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"text":"PASS"}
        ]}
    """.trimIndent()

    @Test
    fun `an absolute contents box stays in the flow`() {
        val before = roots(oof001)
        // The bug: the box was lifted to the page corner.
        assertEquals(1, CanvasRootHoist.collectCanvasHoisted(before).size)
        val after = PagePlacement.rewrite(before)
        assertEquals(0, CanvasRootHoist.collectCanvasHoisted(after).size)
        assertEquals(listOf("Display", "BackgroundColor"), after[1].properties.map { it.type })
    }

    @Test
    fun `a box of any other display keeps its position`() {
        val before = roots(oof001.replace("CONTENTS", "BLOCK"))
        val after = ContentsPosition.rewrite(before)
        assertSame(before[1], after[1])
    }

    /** The composed page asks for the rewrites on the document's own roots. */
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
