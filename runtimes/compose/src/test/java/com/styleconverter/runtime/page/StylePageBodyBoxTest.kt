package com.styleconverter.runtime.page

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.page.StylePageExample.box
import com.styleconverter.runtime.page.StylePageExample.number
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Wave 60: the body's padding and minimum height are spent once. Twin: SwiftUI
 * StylePageBodyBoxTests.swift, which measures the drawn page; this module cannot
 * draw on the JVM, so here the two halves are added up: what the sheet spends
 * and what is left on the body component.
 */
class StylePageBodyBoxTest {

    // ── the shared examples ──

    /** .hero starts where the sheet puts the flow only if the body component before it takes no room. */
    @Test
    fun testExampleAIsDrawnAtTheSharedNumbers() {
        val all = StylePageExample.expected("a")
        val roots = StylePageExample.roots("a")
        for (mode in listOf("capture", "page", "host")) {
            val want = all.getValue(mode).jsonObject
            val layout = StylePageExample.layout(roots, StylePageExample.geometry(mode, want))
            assertEquals(mode, 0f, heightLeftOnTheBody(layout), 0f)
            assertEquals(mode, want.box("hero")[1], layout.flowOrigin.y.value, 0f)
        }
    }

    /** `min-height: 100vh` with 20 px of padding round it makes the page 40 px higher than the screen, not one screen longer. */
    @Test
    fun testExampleBIsOneScreenHigh() {
        val all = StylePageExample.expected("b")
        val roots = StylePageExample.roots("b")
        for ((key, mode) in listOf("page" to "page", "pageRotated" to "page", "capture" to "capture")) {
            val want = all.getValue(key).jsonObject
            val layout = StylePageExample.layout(roots, StylePageExample.geometry(mode, want))
            assertEquals(key, listOf<String>(), left(layout.page).filter { it.startsWith("Padding") || it == "MinHeight" })
            assertEquals(key, want.number("pageHeight"), layout.pageHeight((40 + want.box("hero")[3]).dp).value, 0f)
        }
        // Inside a scroller of the app the minimum height alone makes the page a screen and its padding high.
        assertEquals(680f, StylePageExample.layout(roots, StylePageGeometry.host(360.dp, 640.dp)).pageHeight(360.dp).value, 0f)
        // The column spends it (a composable does not run here).
        val flow = File(StylePageExample.repoRoot,
            "runtimes/compose/src/main/java/com/styleconverter/runtime/page/StylePageFlow.kt").readText()
        assertTrue(flow.contains("Modifier.heightIn(min = flowMinHeight)"))
    }

    // ── the rule ──

    @Test
    fun testOnlyReadPaddingAndTheMinimumHeightLeaveTheBody() {
        val page = page("""{"type":"PaddingTop","data":{"px":10}},{"type":"PaddingLeft","data":{"expr":"var(--space)"}},""" +
            """{"type":"PaddingBottom","data":{"original":{"v":1,"u":"REM"}}},""" +
            """{"type":"MinHeight","data":{"type":"length","original":{"v":100,"u":"VH"}}},{"type":"Color","data":"red"}""")
        // This sheet's resolver reads rem too (16 px), so that side leaves the body as well.
        assertEquals(listOf("PaddingLeft", "Color"), left(page))
        assertEquals(26.dp, page.resolvedPadding.top)
        assertEquals(32.dp, page.resolvedPadding.bottom)
        assertEquals(16.dp, page.resolvedPadding.left)
        assertEquals(640.dp, page.bodyMinHeight(640.dp))
        assertNull("a picture's viewport is measured from the page", page.bodyMinHeight(null))
    }

    @Test
    fun testARealBoxKeepsEverything() {
        val box = """{"type":"PaddingTop","data":{"px":10}},{"type":"MinHeight","data":{"type":"length","px":300}}"""
        val height = ""","pseudos":{"before":{"properties":{"content":"\"x\""}}}"""
        for (page in listOf(
            page("""$box,{"type":"Height","data":{"type":"length","px":200}}"""),
            page(box, ""","text":"x""""),
            page(box, height),
        )) {
            assertTrue(left(page).containsAll(listOf("PaddingTop", "MinHeight")))
            assertNull(page.bodyMinHeight(640.dp))
        }
        // `*::before { box-sizing }` makes no box.
        assertEquals(listOf<String>(), left(page(box, ""","pseudos":{"before":{"properties":{"box-sizing":"border-box"}}}""")))
        // A body with nothing to take off: the very same list.
        val plain = page("""{"type":"Color","data":"red"}""")
        assertSame(plain.roots, plain.withCanvasOwnedBodyBox(plain.roots))
    }

    @Test
    fun testTheMinimumHeightCountsWithOrWithoutThePadding() {
        val box = """{"type":"PaddingTop","data":{"px":20}},{"type":"MinHeight","data":{"type":"length","px":300}}"""
        val geometry = StylePageGeometry.host(360.dp, 640.dp)
        fun height(sizing: String?, geometry: StylePageGeometry, frame: Int = 0) =
            StylePageLayout(page(box + (sizing?.let { """,{"type":"BoxSizing","data":"$it"}""" } ?: ""), frame = frame), geometry).bodyHeight(100.dp)
        // Wave 64: a page has the initial value of CSS, a test picture that of its reference sheet.
        assertEquals(320.dp, height(null, geometry))
        assertEquals(320.dp, height("CONTENT_BOX", geometry))
        assertEquals(300.dp, height("BORDER_BOX", geometry))
        assertEquals(300.dp, height(null, StylePageGeometry.capture(), frame = 16))
    }

    /** A corpus body with `padding-left: 100px`: the sheet pads the flow by it, the component keeps nothing. */
    @Test
    fun testACorpusBodyIsPaddedOnce() {
        val roots = CorpusTree.of("css-display", "display-flow-root-list-item-001")
        val page = StylePageRoots(roots.filter { it.slot?.parent == null }, 16.dp)
        assertEquals(116.dp, page.resolvedPadding.left)
        assertTrue(page.roots.first { it.role == "body-root" }.properties.any { it.type == "PaddingLeft" })
        assertEquals(listOf<String>(), left(page).filter { it.startsWith("Padding") })
    }

    // ── helpers ──

    private fun page(body: String, more: String = "", frame: Int = 16): StylePageRoots = StylePageRoots(
        SlotComposer.compose(IRDocumentDecoder.decode("""
            {"irVersion": 2, "minReaderVersion": 2, "components": [
              {"id": "b", "name": "b", "properties": [$body], "meta": {"role": "body-root"}$more},
              {"id": "r", "name": "r", "properties": []}]}
        """)), frame.dp)

    /** The body component as the page's blocks are stacked, through the canvas's own chain. */
    private fun stackedBody(page: StylePageRoots): IRComponent = page.withCanvasOwnedBodyBox(
        composedCanvasRoots(withCanvasOwnedBodyMargin(page.roots, page.resolvedMargin), null),
    ).first { it.role == "body-root" }

    private fun left(page: StylePageRoots): List<String> = stackedBody(page).properties.map { it.type }

    /** The px the empty body component would still stand above the first block with. */
    private fun heightLeftOnTheBody(layout: StylePageLayout): Float {
        val body = StylePageRoots(listOf(stackedBody(layout.page)), 0.dp)
        return (body.resolvedPadding.top + body.resolvedPadding.bottom).value
    }
}
