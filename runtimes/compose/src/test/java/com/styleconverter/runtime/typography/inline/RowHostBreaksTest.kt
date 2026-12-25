package com.styleconverter.runtime.typography.inline

// Wave 56 (lane L15, U3) — `<br>` ends a line in an INLINE host too. The
// document is css-pseudo/first-line-inherited-with-transition's per-test IR
// from the wave-56 opening run, verbatim: <p><span>Orange on green<br>Black
// on green</span></p> with the span pinned `display: inline`.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RowHostBreaksTest {

    /** The pinned-inline span: the paragraph's only child. */
    private val span: IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(DOC)).first().children!!.single()

    private fun fold(hostIsRow: Boolean) = InlineRunFold.fold(
        entries = InlineRunPlan.resolve(span.runs, span.children)!!.entries,
        children = span.children!!, hostProperties = span.properties,
        hostEffectiveLang = span.lang, hostIsRow = hostIsRow,
    )

    /** ComponentRenderer.kt, found by walking up to the repo root (the SeamReachabilityTest idiom:
     *  a @Composable seam cannot execute in this module's plain JVM tests). */
    private fun rendererSource(): String {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, anchor).readText()
    }

    @Test
    fun `a break-only row host folds to a two-line paragraph`() {
        val folded = fold(hostIsRow = true) as InlineRunFold.Outcome.Folded
        assertEquals("Orange on green\nBlack on green", folded.text)
    }

    @Test
    fun `a stacked host keeps the measured refusal`() {
        // The Column fallback already shows the two lines (InlineRunFold's banner).
        assertEquals("br-stacked-equivalent", (fold(hostIsRow = false) as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `the heading face gate asks the same question as the renderer`() {
        // The same host as an <h1>: it is drawn as one folded paragraph, so the 2em bold face must not stand down.
        val h1 = span.copy(_tag = "h1")
        assertFalse(com.styleconverter.runtime.typography.UAHeadingFoldGate.standsDown(h1, h1.properties))
        // A block heading with the same runs paints a stack of lines and keeps the old answer.
        val block = h1.properties.filterNot { it.type == "Display" }
        assertTrue(com.styleconverter.runtime.typography.UAHeadingFoldGate.standsDown(h1, block))
    }

    @Test
    fun `the renderer tells the fold when the host is a Row`() {
        assertTrue(rendererSource().contains("hostIsRow = displayConfig?.type == DisplayType.INLINE"))
    }

    private companion object {
        val DOC = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-pseudo__first-line-inherited-with-transition__0-203","name":"wpt__css-pseudo__first-line-inherited-with-transition__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"sourceTag":"p"}},
{"id":"first-line-inherited-with-transition__0__0-204","name":"first-line-inherited-with-transition__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"TransitionProperty","data":[{"type":"property-name","name":"background-color"}]},{"type":"TransitionDuration","data":[{"ms":1000000,"original":{"v":1000,"u":"S"}}]},{"type":"TransitionTimingFunction","data":[{"steps":{"n":2,"pos":"start"},"original":{"steps":2,"pos":"start"}}]},{"type":"TransitionDelay","data":[{"ms":0,"original":{"v":0,"u":"S"}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-pseudo__first-line-inherited-with-transition__0-203"},"text":"Orange on greenBlack on green","meta":{"sourceTag":"span","runs":[{"text":"Orange on green"},{"child":"first-line-inherited-with-transition__0__0__0"},{"text":"Black on green"}]}},
{"id":"first-line-inherited-with-transition__0__0__0-205","name":"first-line-inherited-with-transition__0__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"first-line-inherited-with-transition__0__0-204"},"meta":{"sourceTag":"br","role":"line-break"}}]}
""".trim()
    }
}
