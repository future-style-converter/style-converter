package com.styleconverter.runtime.lists

// Wave 56 (repair R1) — on which line an `inside` marker stands (css-lists-3
// §3.5). Twin of ListMarkerLinePlacementTests.swift, which also draws the
// pictures; this JVM suite cannot lay a composition out, so the four places
// where the renderer uses the answer are checked in its source text.
//
// Real wire: wave56-probe's IR of css-pseudo/first-letter-exclude-block-child-
// marker (its first list), names shortened and the 0px borders and paddings
// left out, nothing else changed.
//
// SEEN FAILING without the fix: with `sameLinePrefix` returning "" the prefix
// test fails; with `ownsFirstLine` returning false the first test fails; with
// the renderer's calls removed the last one fails.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListMarkerLinePlacementTest {

    /** The `<li>` boxes of the first list. */
    private fun items(json: String = MARKER): List<IRComponent> =
        SlotComposer.compose(IRDocumentDecoder.decode(json)).first().children!!

    private fun applies(item: IRComponent) =
        ListMarkerLinePlacement.ownsFirstLine(ListStylePosition.INSIDE, item)

    @Test
    fun `a block-first item gives the marker its own line`() {
        assertEquals(listOf(true, true), items().map(::applies))
        // An `outside` marker is in the margin, and an unknown position is not ours.
        assertFalse(ListMarkerLinePlacement.ownsFirstLine(ListStylePosition.OUTSIDE, items()[0]))
        assertFalse(ListMarkerLinePlacement.ownsFirstLine(null, items()[0]))
        // The item inside it holds only text: nothing to stand above.
        assertFalse(applies(items()[0].children!!.first()))
    }

    @Test
    fun `text in front of the block, an inline child or a float share the line`() {
        fun doc(from: String, to: String): Boolean {
            assertTrue(from, MARKER.contains(from))
            return applies(items(MARKER.replace(from, to))[0])
        }
        val runs = """"runs":[{"child":"m0__0__0"},"""
        assertFalse(doc(runs, """"runs":[{"text":"x"},{"child":"m0__0__0"},"""))
        // White space in front of a block makes no line.
        assertTrue(doc(runs, """"runs":[{"text":" "},{"child":"m0__0__0"},"""))
        val display = """{"type":"ListStyleType","data":"\"marker \""},{"type":"Display","data":"LIST_ITEM"}"""
        assertFalse(doc(display, """{"type":"Display","data":"INLINE_BLOCK"}"""))
        assertFalse(doc(display, """{"type":"Float","data":"LEFT"},{"type":"Display","data":"BLOCK"}"""))
    }

    @Test
    fun `a text item paints its marker on its own line of text`() {
        fun p(type: String, v: String): Pair<String, JsonElement?> = type to JsonPrimitive(v)
        val string = listOf(p("Display", "LIST_ITEM"), p("ListStylePosition", "INSIDE"),
            p("ListStyleType", "\"marker \""))
        fun prefix(l: List<Pair<String, JsonElement?>>, tag: String? = "span", text: String? = "item",
                   kids: Boolean = false) = ListMarkerLinePlacement.sameLinePrefix(tag, text, kids, l)
        // A string marker keeps its own space; a counter marker gets its suffix's back.
        assertEquals("marker\u00A0", prefix(string))
        assertEquals("1.\u00A0", prefix(string.take(2) + p("ListStyleType", "decimal")))
        // An `<li>` gets its marker from its list; without text there is no line to share.
        assertEquals("", prefix(string, tag = "li"))
        assertEquals("", prefix(string, text = null))
        assertEquals("", prefix(string, kids = true))
        // Initial position `outside`: the marker is not in the line.
        assertEquals("", prefix(listOf(string[0], string[2])))
    }

    @Test
    fun `the renderer paints each marker once, on that line`() {
        // Rule 1: the leaf text carries the marker, and the leading box is off.
        assertTrue(renderer.contains("leadingMarker = ownMarkerPrefix(component),"))
        assertTrue(renderer.contains("var displayText = leadingMarker + placeholderDisplayText("))
        assertTrue(renderer.contains("if (ownMarkerPrefix(component).isNotEmpty()) return"))
        // Rule 2: the list hands the marker to that one item and paints none itself.
        val handOver = renderer.substringAfter(".ownsFirstLine(listConfig.listStylePosition, child)")
        assertTrue(handOver.substringBefore("return").contains("HandedListMarker(child.id, marker, listConfig)"))
        assertTrue(renderer.contains("?.takeIf { it.itemId == component.id }"))
    }

    /** ComponentRenderer.kt, found by walking up from the JVM working dir. */
    private val renderer: String by lazy {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        const val MARKER = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r1-073","name":"r1","properties":[{"type":"FontSize","data":{"px":12,"original":{"type":"length","px":12}}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":90}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":12}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":12}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingLeft","data":{"px":40}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"meta":{"sourceTag":"ol","role":"ws-after"}},{"id":"m0__0-074","name":"m0__0","properties":[{"type":"ListStylePosition","data":"INSIDE"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":45}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"LIST_ITEM"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"slot":{"parent":"r1-073"},"text":"after","meta":{"sourceTag":"li","role":"ws-after","runs":[{"child":"m0__0__0"},{"text":"after"}]}},{"id":"m0__0__0-075","name":"m0__0__0","properties":[{"type":"ListStyleType","data":"\"marker \""},{"type":"Display","data":"LIST_ITEM"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":15}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"m0__0-074"},"text":"item","meta":{"sourceTag":"span"}},{"id":"m0__1-076","name":"m0__1","properties":[{"type":"ListStylePosition","data":"INSIDE"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":45}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"LIST_ITEM"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"slot":{"parent":"r1-073"},"text":"after","meta":{"sourceTag":"li","runs":[{"child":"m0__1__0"},{"text":"after"}]}},{"id":"m0__1__0-077","name":"m0__1__0","properties":[{"type":"Display","data":"LIST_ITEM"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":15}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStylePosition","data":"INSIDE"},{"type":"ListStyleType","data":"\"marker \""}],"slot":{"parent":"m0__1-076"},"text":"item","meta":{"sourceTag":"span"}}]}"""
    }
}
