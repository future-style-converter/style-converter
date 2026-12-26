// Wave 59 (lane L3) — `backdrop-filter` on an inline box (InlineBackdrop). The
// documents are converter output of filter-effects/backdrop-filter-inline-
// positioning ("AB" and its box) and backdrop-filter-border-radius-change (its
// last span). Twin: InlineBackdropTests.swift.
package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.geometry.Rect
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.effects.backdrop.BackdropOp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineBackdropTest {

    @Test
    fun `a member that filters its backdrop stays in its line`() {
        val h = SlotComposer.compose(IRDocumentDecoder.decode(POSITIONING)).first()
        val folded = InlineRunFold.fold(
            entries = InlineRunPlan.resolve(h.runs, h.children)!!.entries,
            children = h.children!!, hostProperties = h.properties, hostEffectiveLang = h.lang)
        // A refusal draws the box as a block of its own, under "AB".
        val box = (folded as InlineRunFold.Outcome.Folded).boxes.single()
        assertEquals("3", folded.text.substring(box.start, box.end))
        assertEquals(listOf(51f, 51f, 50f, 50f), listOf(box.leadPx, box.trailPx, box.padTopPx, box.padBottomPx))
        assertTrue(box.backdrop!!.ops.single() is BackdropOp.Invert)
    }

    @Test
    fun `an opaque box keeps its filter for what it does not cover`() {
        val span = IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[$SPAN]}""").components.first()
        assertNotNull(InlineBoxFragments.of(span, enabled = true)!!.backdrop)
        // The two lines of the reference picture: one rectangle, wider than the first line.
        val lines = listOf(Triple(0f, 2f, 241f), Triple(0f, 127f, 278f))
        assertEquals(Rect(0f, 2f, 278f, 248f), InlineBackdrop.around(lines, height = 121f))
    }

    @Test
    fun `no filter and an identity need no pass`() {
        val h = SlotComposer.compose(IRDocumentDecoder.decode(POSITIONING.replace("\"v\":100", "\"v\":0"))).first()
        assertNull(InlineBackdrop.chain(h.children!!.single().properties))
        assertNull(InlineBackdrop.chain(h.properties))
    }

    private companion object {
        private const val POSITIONING = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-inline-positioning__4-149","name":"wpt__filter-effects__backdrop-filter-inline-positioning__4","properties":[{"type":"MarginBottom","data":{"px":120}}],"text":"AB","meta":{"role":"ws-after","runs":[{"text":"AB"},{"child":"backdrop-filter-inline-positioning__3__0"}]}},{"id":"backdrop-filter-inline-positioning__3__0-150","name":"backdrop-filter-inline-positioning__3__0","properties":[{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"PaddingTop","data":{"px":50}},{"type":"PaddingRight","data":{"px":50}},{"type":"PaddingBottom","data":{"px":50}},{"type":"PaddingLeft","data":{"px":50}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-inline-positioning__4-149"},"text":"3","meta":{"sourceTag":"span"}}]}"""
        private const val SPAN = """{"id":"wpt__filter-effects__backdrop-filter-border-radius-change__3-029","name":"wpt__filter-effects__backdrop-filter-border-radius-change__3","properties":[{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":5}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"BorderTopLeftRadius","data":{"px":150}},{"type":"BorderTopRightRadius","data":{"px":150}},{"type":"BorderBottomRightRadius","data":{"px":150}},{"type":"BorderBottomLeftRadius","data":{"px":150}}],"text":"Hello World","meta":{"sourceTag":"span"}}"""
    }
}
