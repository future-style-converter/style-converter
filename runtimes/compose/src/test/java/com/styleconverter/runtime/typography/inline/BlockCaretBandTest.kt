package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Wave-56 lane L19, unit U2 — a FLAT inline member keeps its own background
 * behind its glyphs. Pinned on the converted document of
 * css-ui/caret-shape-block-color-001 (the block caret baked as a lime span
 * around "a"). The Swift twin (BlockCaretBandTests) also rasterizes it.
 */
class BlockCaretBandTest {

    /** The production path the renderer takes: decode, compose, plan, fold. */
    private fun foldOf(doc: String): InlineRunFold.Outcome {
        val host = SlotComposer.compose(IRDocumentDecoder.decode(doc))[0]
        val plan = InlineRunPlan.resolve(host.runs, host.children)!!
        return InlineRunFold.fold(plan.entries, host.children!!, host.properties, host.lang)
    }

    @Test
    fun `the baked caret is one line of text with a lime band behind its first letter`() {
        val folded = foldOf(CARET_LIME) as InlineRunFold.Outcome.Folded
        assertEquals("abc", folded.text)
        val span = folded.spans.single()
        assertEquals(0 to 1, span.start to span.end)
        assertEquals(InlineSpanRing.Ink(0f, 1f, 0f, 1f), span.style.background)
        // What Compose is handed: the band on "a" only.
        val drawn = InlineSpanContent.overlay(AnnotatedString("abc"), folded.text, folded.spans, 80f)!!
        val range = drawn.spanStyles.single()
        assertEquals(0 to 1, range.start to range.end)
        assertEquals(Color(0f, 1f, 0f, 1f), range.item.background)
    }

    @Test
    fun `a member that is not flat still refuses its background`() {
        // The caller does not vouch for the shape: a nested member, or one
        // with nested members, whose box the composed styles would lose.
        val bg = listOf(IRProperty("BackgroundColor", Json.parseToJsonElement("""{"srgb":{"r":1,"g":0,"b":0}}""")))
        assertEquals(
            InlineSpanRing.Admission.Refused("member-prop:BackgroundColor"),
            InlineSpanRing.admit("span", bg, emptyList()),
        )
        // `white-space` stays a paragraph policy, flat or not.
        val ws = listOf(IRProperty("WhiteSpace", Json.parseToJsonElement(""""PRE_WRAP"""")))
        assertEquals(
            InlineSpanRing.Admission.Refused("member-prop:WhiteSpace"),
            InlineSpanRing.admit("span", ws, emptyList(), flat = true),
        )
    }

    private companion object {
        /** caret-shape-block-color-001 as this unit's extraction converts it. */
        const val CARET_LIME = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"caret-shape-block-color-001__0-001","name":"caret-shape-block-color-001__0","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":5.0,"u":"EM"}}}},{"type":"CaretColor","data":{"type":"color","srgb":{"r":0.0,"g":1.0,"b":0.0},"original":"lime"}},{"type":"CaretShape","data":"BLOCK"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358.0}},{"type":"Height","data":{"type":"length","px":100.0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0.0}},{"type":"MarginRight","data":{"px":0.0}},{"type":"MarginBottom","data":{"px":0.0}},{"type":"MarginLeft","data":{"px":0.0}},{"type":"PaddingTop","data":{"px":0.0}},{"type":"PaddingRight","data":{"px":0.0}},{"type":"PaddingBottom","data":{"px":0.0}},{"type":"PaddingLeft","data":{"px":0.0}},{"type":"BorderTopWidth","data":{"px":0.0}},{"type":"BorderRightWidth","data":{"px":0.0}},{"type":"BorderBottomWidth","data":{"px":0.0}},{"type":"BorderLeftWidth","data":{"px":0.0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0,"a":0.0},"original":{"r":0,"g":0,"b":0,"a":0.0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"bc","meta":{"runs":[{"child":"caret-shape-block-color-001__0__caret"},{"text":"bc"}]}},{"id":"caret-shape-block-color-001__0__caret-002","name":"caret-shape-block-color-001__0__caret","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":1.0,"b":0.0},"original":"lime"}}],"slot":{"parent":"caret-shape-block-color-001__0-001"},"text":"a","meta":{"sourceTag":"span"}}]}"""
    }
}
