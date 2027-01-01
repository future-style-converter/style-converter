package com.styleconverter.runtime.page

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.position.PagePlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Wave 60: which `fixed` boxes stay on screen, and each reason why one does
 * not. Twin: SwiftUI StylePagePinnedTests.swift.
 */
class StylePagePinnedTest {

    private fun p(type: String, data: String) = """{"type":"$type","data":$data}"""
    private val fixed = p("Position", "\"FIXED\"")
    private val top = p("Top", """{"type":"length","px":0}""")
    private fun z(n: Int) = p("ZIndex", """{"value":$n,"original":{"type":"integer","value":$n}}""")

    private fun box(id: String, vararg properties: String, parent: String? = null) =
        """{"id":"$id","name":"$id","properties":[${properties.joinToString()}]${parent?.let { ""","slot":{"parent":"$it"}""" }.orEmpty()}}"""

    private fun roots(vararg boxes: String) = PagePlacement.rewrite(SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[${boxes.joinToString()}]}""")))

    private fun loose(vararg boxes: String, pagePins: Boolean = true) =
        StylePagePins.notPinned(roots(*boxes), pagePins).map { it.id }

    @Test
    fun testABoxWithAnInsetStaysOnScreen() {
        assertEquals(listOf<String>(), loose(box("bar", fixed, top)))
        assertEquals(listOf<String>(), loose(box("bar", fixed, top, z(3))))
        // Also from inside a positioned box: only a transform holds a fixed box.
        assertEquals(listOf<String>(),
            loose(box("card", p("Position", "\"RELATIVE\"")), box("bar", fixed, top, parent = "card")))
    }

    @Test
    fun testEachReasonNotTo() {
        assertEquals("no inset", listOf("bar"), loose(box("bar", fixed)))
        assertEquals("behind the page", listOf("bar"), loose(box("bar", fixed, top, z(-1))))
        assertEquals("a clip round it", listOf("bar"), loose(
            box("card", clip), box("bar", fixed, top, parent = "card")))
        assertEquals("the app scrolls", listOf("bar"), loose(box("bar", fixed, top), pagePins = false))
        assertFalse("a clip on the root", StylePagePins.canPin(roots(box("root", clip).replace("\"name\"", "\"meta\":{\"role\":\"body-root\"},\"name\""), box("bar", fixed, top))))
    }

    private val clip = p("ClipPath", """{"type":"circle","r":{"px":50}}""")

    /** An absolute box scrolls away, whatever it is lifted for. */
    @Test
    fun testAnAbsoluteBoxIsNotPinned() {
        val tag = roots(box("tag", p("Position", "\"ABSOLUTE\""), top)).single()
        assertFalse(StylePagePins.isPinned(tag))
        assertTrue(StylePagePins.isPinned(roots(box("bar", fixed, top)).single()))
    }

    /** One picks a box for the sheet, the other for the layer: never both, never none; and the flow leaves it out either way. */
    @Test
    fun testABoxIsDrawnOnce() {
        val code = { path: String -> File(StylePageExample.repoRoot,
            "runtimes/compose/src/main/java/com/styleconverter/runtime/$path").readText() }
        val canvas = code("page/StylePageCanvas.kt")
        assertTrue(canvas.contains("shows = if (pins) { box -> !StylePagePins.isPinned(box) } else null"))
        assertTrue(canvas.contains("if (pins) Box("))
        assertTrue(canvas.contains("geometry.frame, StylePagePins::isPinned)"))
        val host = code("layout/position/CanvasRootHoist.kt").substringAfter("fun Host(")
        // Without a box left for the sheet the flow must still leave the pinned ones out.
        assertTrue(host.substringAfter("if (hoisted.isEmpty())").trimStart().startsWith("{\n            CompositionLocalProvider(LocalActive provides true)"))
    }

    @Test
    fun testOnlyAPageThatScrollsItselfPins() {
        assertTrue(StylePageGeometry.page(360.dp, 640.dp).pinsFixed)
        assertFalse(StylePageGeometry.host(360.dp, 640.dp).pinsFixed)
        assertFalse(StylePageGeometry.capture().pinsFixed)
    }

    // ── the log lines ──

    private fun refused(vararg boxes: String, pagePins: Boolean = true): List<String> {
        val document = StylePageDocument.parse("""{"irVersion":2,"minReaderVersion":2,"components":[${boxes.joinToString()}]}""")
        val drawn = roots(*boxes)
        val geometry = if (pagePins) StylePageGeometry.page(360.dp, 640.dp) else StylePageGeometry.host(360.dp, 640.dp)
        return StylePageRefusal.of(drawn, pagePins, stickyPlan(document, drawn, geometry, dark = false)).keys.map { it.key }
    }

    @Test
    fun testTheRefusalsAndTheirKeys() {
        assertEquals(listOf<String>(), refused(box("bar", fixed, top)))
        assertEquals(listOf("page.fixed-not-pinned"), refused(box("bar", fixed, top), pagePins = false))
        // Wave 63: it sticks where the page scrolls itself; the app's scroller tells nobody where it is.
        assertEquals(listOf<String>(), refused(box("head", p("Position", "\"STICKY\""), top)))
        assertEquals(listOf("page.sticky"), refused(box("head", p("Position", "\"STICKY\""), top), pagePins = false))
        assertEquals("a hidden box is none", listOf<String>(),
            refused(box("head", p("Position", "\"STICKY\""), p("Display", "\"NONE\""))))
        assertEquals(listOf("page.backdrop-filter"), refused(box("glass", p("BackdropFilter", """[{"fn":"blur","r":{"px":4}}]"""))))
        val body = { width: String -> box("body", p("MaxWidth", width)).replace("\"name\"", "\"meta\":{\"role\":\"body-root\"},\"name\"") }
        assertEquals(listOf("page.body-max-width"), refused(body("""{"type":"length","px":700}""")))
        assertEquals(listOf<String>(), refused(body("\"none\"")))
        assertEquals(setOf("page.fixed-not-pinned", "page.sticky", "page.sticky-order", "page.backdrop-filter", "page.body-max-width",
            "page.assets-replaced", "page.no-size"), StylePageRefusal.values().map { it.key }.toSet())
    }

    @Test
    fun testALineIsWrittenOncePerDocument() {
        val json = """{"irVersion":2,"minReaderVersion":2,"components":[${box("a")}]}"""
        val first = StylePageDocument.parse(json)
        assertTrue(first.logOnce(StylePageRefusal.STICKY, "x"))
        assertFalse(first.logOnce(StylePageRefusal.STICKY, "x"))
        assertTrue(StylePageDocument.parse(json).logOnce(StylePageRefusal.STICKY, "x"))
    }

    @Test
    fun testAPageWithoutASizeIsNotDrawn() {
        assertTrue(isPageSize(360.dp, 640.dp))
        assertTrue("a page inside a scroller may have no height yet", isPageSize(360.dp, 0.dp))
        for ((w, h) in listOf(0f to 640f, -1f to 640f, Float.POSITIVE_INFINITY to 640f, Float.NaN to 640f, 360f to Float.POSITIVE_INFINITY, 360f to -1f))
            assertFalse("$w x $h", isPageSize(w.dp, h.dp))
    }
}
