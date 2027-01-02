package com.styleconverter.runtime.layout.flexbox

// Wave 56 (lane L15, U5) — align-items places a flex row's own text. The
// document is the first box of css-images/gradient/gradient-analogous-
// missing-components-004's per-test IR from the wave-56 opening run,
// verbatim: a 200x50 flex row, align-items center, holding only text.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildlessFlexTextTest {

    /** Decode + compose a captured v2 document through the production path; its first root. */
    private fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** One property from its wire JSON. */
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** ComponentRenderer.kt, found by walking up to the repo root (the SeamReachabilityTest idiom:
     *  a @Composable seam cannot execute in this module's plain JVM tests). */
    private fun rendererSource(): String {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, anchor).readText()
    }

    private fun place(c: IRComponent, vararg extra: IRProperty) =
        ChildlessFlexText.crossPlace(c, c.properties + extra)

    @Test
    fun `align-items places the text of a childless row`() {
        assertEquals(ChildlessFlexText.CrossPlace.CENTER, place(root(DOC)))
        assertEquals(ChildlessFlexText.CrossPlace.END, place(root(DOC), prop("AlignItems", "\"FLEX_END\"")))
        // self-end is the bottom edge too: a horizontal row's item ends downwards.
        assertEquals(ChildlessFlexText.CrossPlace.END, place(root(DOC), prop("AlignItems", "\"SELF_END\"")))
    }

    @Test
    fun `every other shape keeps the top`() {
        val box = root(DOC)
        // Start-like alignment, a column, a wrapping row, a block, a vertical flow.
        for (p in listOf("AlignItems" to "FLEX_START", "FlexDirection" to "COLUMN", "FlexWrap" to "WRAP",
            "Display" to "BLOCK", "WritingMode" to "VERTICAL_RL")) {
            assertNull(p.first, place(box, prop(p.first, "\"${p.second}\"")))
        }
        // Wave 64: a grid row can give the height; Compose knows it while it places the text.
        val auto = box.copy(properties = box.properties.filter { it.type != "Height" })
        assertEquals(ChildlessFlexText.CrossPlace.CENTER, place(auto))
        // No text, or real flex items.
        assertNull(place(box.copy(_text = null)))
        assertNull(place(box.copy(children = listOf(box))))
    }

    @Test
    fun `the childless branch reads the place in capture mode only`() {
        val source = rendererSource().replace(Regex("\\s+"), "")
        // The dark stage keeps the text at the top, as the web harness does.
        assertTrue(source.contains("valtextPlace=if(LocalWptCaptureMode.current)com.styleconverter.runtime.layout.flexbox.ChildlessFlexText.crossPlace(component,component.properties)elsenull"))
        assertTrue(source.contains("CrossPlace.CENTER->Alignment.CenterStart"))
    }

    private companion object {
        val DOC = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-images__gradient__gradient-analogous-missing-components-004__1-045","name":"wpt__css-images__gradient__gradient-analogous-missing-components-004__1","properties":[{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":90},"stops":[{"color":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}},"position":null},{"color":{"srgb":{"r":1,"g":0,"b":0},"original":{"r":255,"g":0,"b":0}},"position":null}],"interp":"in oklab"}]}],"text":"rgb() contains none","meta":{"role":"ws-after","lang":"en"}}]}
""".trim()
    }
}
