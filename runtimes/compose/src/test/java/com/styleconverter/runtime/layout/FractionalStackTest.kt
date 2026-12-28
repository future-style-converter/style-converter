package com.styleconverter.runtime.layout

// Wave 58 L2 U4 — fractional heights below each other fill whole-pixel edges.
// The property lists are the px heights and bands of the two corpus pages named.
//
// SEEN FAILING with `slots` empty: all but the last test; with the line in the
// renderer reading another id: the last one. (The fieldset frame test is newer
// than that run.)

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FractionalStackTest {

    private fun page(json: String) = SlotComposer.compose(IRDocumentDecoder.decode(json))
    private fun slots(json: String) = FractionalStack.slots(page(json), 1f)

    @Test
    fun `fieldsets of half pixels end where the browser ends them`() {
        val roots = page(FIELDSETS)
        val slots = FractionalStack.slots(roots, 1f)
        // Two of 19.5, whole ones of 31 and 28, then 15.5 and 16.5: each second
        // one gives back the half pixel the first one took.
        val fractional = roots.mapNotNull { slots[it.id]?.height }
        assertEquals(listOf(20, 19, 16, 16, 16, 15, 16), fractional)
        // Rounded one by one they are 20, 20, 16, 17, 16, 16, 16: 3 px more.
        assertEquals(3, listOf(20, 20, 16, 17, 16, 16, 16).sum() - fractional.sum())
    }

    @Test
    fun `the frame of a fieldset snaps its own edges`() {
        // Must fail with the frames left out of the plan: the inner frame's lines were 1 px low.
        val slots = slots(FIELDSETS)
        // From 2 to 17.5, its line 5.75 below the top, its content 12.5.
        assertEquals(16, slots["lg__0__0-044"]?.height)
        assertEquals(FractionalStack.Slot(16, borderTop = 6, legendTop = 0, contentTop = 13), slots["lg__0__0-044#frame"])
        // The same box from 21.5 to 37, and from 52.5 to 68.
        for (id in listOf("lg__1__0-047", "lg__2__1-051")) {
            assertEquals(15, slots[id]?.height)
            assertEquals(FractionalStack.Slot(15, borderTop = 5, legendTop = 0, contentTop = 12), slots["$id#frame"])
        }
    }

    @Test
    fun `list items of a quarter pixel gain one pixel in four across lists`() {
        // 31.25 each, in three lists: 31.25, 62.5, 93.75, 125, 156.25.
        assertEquals(listOf(31, 32, 31, 31, 31), items(slots(LISTS)))
    }

    @Test
    fun `two device pixels per css pixel round at half a css pixel`() {
        // 62.5 device px each.
        assertEquals(listOf(63, 62, 63, 62, 63), items(FractionalStack.slots(page(LISTS), 2f)))
    }

    private fun items(slots: Map<String, FractionalStack.Slot>) = page(LISTS)[0].children!!
        .flatMap { it.children.orEmpty() }.map { slots.getValue(it.id).height!! }

    @Test
    fun `whole heights, floats, tables and margins get no slot`() {
        fun one(vararg p: String): Map<String, Int?> = slots("""{"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"a","name":"a","properties":[${p.joinToString(",") { it }}]}]}""").mapValues { it.value.height }
        val height = """{"type":"Height","data":{"type":"length","px":31.25}}"""
        assertEquals(mapOf("a" to 31), one(height))
        assertEquals(emptyMap<String, Int?>(), one(height.replace("31.25", "31")))
        for (p in listOf(
            """{"type":"Float","data":"LEFT"}""", """{"type":"Display","data":"TABLE"}""",
            """{"type":"MarginTop","data":{"px":4}}""", """{"type":"Position","data":"ABSOLUTE"}""",
            // A length nobody computes here; em has its pixels since wave 60.
            """{"type":"PaddingTop","data":{"original":{"v":1,"u":"VW"}}}""",
        )) assertEquals(p, emptyMap<String, Int?>(), one(height, p))
    }

    @Test
    fun `the renderer reads the slots and the composed capture plans them`() {
        fun source(path: String): String {
            var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
            while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
            return File(requireNotNull(dir) { path }, path).readText()
        }
        assertTrue(source("runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
            .contains("FractionalStack.LocalSlots.current[component.id]?.height"))
        assertTrue(source("runtimes/compose/src/main/java/com/styleconverter/runtime/page/StylePageValues.kt")
            .contains("FractionalStack.slots(roots, canvasDensity.density)"))
    }

    private companion object {
        /** wave57-final css-display/display-contents-dynamic-fieldset-legend-001, the roots and the insides of the first three. */
        const val FIELDSETS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"lg__0-042","name":"lg__0","properties":[],"meta":{"role":"body-root"}},{"id":"lg__1-043","name":"lg__1","properties":[{"type":"Height","data":{"type":"length","px":15.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__2-046","name":"lg__2","properties":[{"type":"Height","data":{"type":"length","px":15.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__3-049","name":"lg__3","properties":[{"type":"Height","data":{"type":"length","px":27}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__4-053","name":"lg__4","properties":[{"type":"Height","data":{"type":"length","px":24}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__5-057","name":"lg__5","properties":[{"type":"Height","data":{"type":"length","px":24}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__6-061","name":"lg__6","properties":[{"type":"Height","data":{"type":"length","px":24}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__7-065","name":"lg__7","properties":[{"type":"Height","data":{"type":"length","px":24}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__8-069","name":"lg__8","properties":[{"type":"Height","data":{"type":"length","px":11.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__9-073","name":"lg__9","properties":[{"type":"Height","data":{"type":"length","px":12.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__10-077","name":"lg__10","properties":[{"type":"Height","data":{"type":"length","px":24}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__11-081","name":"lg__11","properties":[{"type":"Height","data":{"type":"length","px":24}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__12-085","name":"lg__12","properties":[{"type":"Height","data":{"type":"length","px":11.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__13-087","name":"lg__13","properties":[{"type":"Height","data":{"type":"length","px":11.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__14-090","name":"lg__14","properties":[{"type":"Height","data":{"type":"length","px":24}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"lg__15-095","name":"lg__15","properties":[{"type":"Height","data":{"type":"length","px":11.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset"}},{"id":"lg__0__0-044","name":"lg__0__0","properties":[{"type":"Height","data":{"type":"length","px":11.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"lg__1-043"},"meta":{"sourceTag":"fieldset"}},{"id":"lg__0__0__0-045","name":"lg__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":12.5}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"lg__0__0-044"},"text":"LEGEND","meta":{"sourceTag":"legend"}},{"id":"lg__1__0-047","name":"lg__1__0","properties":[{"type":"Height","data":{"type":"length","px":11.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"lg__2-046"},"meta":{"sourceTag":"fieldset"}},{"id":"lg__1__0__0-048","name":"lg__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":12.5}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"lg__1__0-047"},"text":"LEGEND","meta":{"sourceTag":"legend"}},{"id":"lg__2__0-050","name":"lg__2__0","properties":[{"type":"Height","data":{"type":"length","px":12.5}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"lg__3-049"},"text":"OUTER LEGEND","meta":{"sourceTag":"legend","role":"ws-after"}},{"id":"lg__2__1-051","name":"lg__2__1","properties":[{"type":"Height","data":{"type":"length","px":11.5}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"lg__3-049"},"meta":{"sourceTag":"fieldset"}},{"id":"lg__2__1__0-052","name":"lg__2__1__0","properties":[{"type":"Height","data":{"type":"length","px":12.5}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"lg__2__1-051"},"text":"INNER LEGEND","meta":{"sourceTag":"legend"}}]}"""
        /** wave57-final css-counter-styles/arabic-indic/css3-counter-styles-102, the first three lists. */
        const val LISTS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"ar__1-023","name":"ar__1","properties":[]},{"id":"ar__1__0-024","name":"ar__1__0","properties":[],"slot":{"parent":"ar__1-023"}},{"id":"ar__1__0__0-025","name":"ar__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":31.25}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"ar__1__0-024"}},{"id":"ar__1__0__1-027","name":"ar__1__0__1","properties":[{"type":"Height","data":{"type":"length","px":31.25}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"ar__1__0-024"}},{"id":"ar__1__0__2-029","name":"ar__1__0__2","properties":[{"type":"Height","data":{"type":"length","px":31.25}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"ar__1__0-024"}},{"id":"ar__1__1-031","name":"ar__1__1","properties":[],"slot":{"parent":"ar__1-023"}},{"id":"ar__1__1__0-032","name":"ar__1__1__0","properties":[{"type":"Height","data":{"type":"length","px":31.25}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"ar__1__1-031"}},{"id":"ar__1__2-034","name":"ar__1__2","properties":[],"slot":{"parent":"ar__1-023"}},{"id":"ar__1__2__0-035","name":"ar__1__2__0","properties":[{"type":"Height","data":{"type":"length","px":31.25}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"ar__1__2-034"}}]}"""
    }
}
