package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.typography.HalfLeadingBaseline
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 58 (L40) — backgrounds of inline boxes stand on the baseline (css-cascade/scope-visited). */
class SpanFillsTest {

    /** The first line of the corpus page, folded and styled as the renderer does it. */
    private fun line(): AnnotatedString {
        val link = CorpusTree.of("css-cascade", "scope-visited").first { it._tag == "a" }
        val host = PaintedInlineHost.asMember(link)
        val fold = InlineRunFold.fold(InlineRunPlan.resolve(host.runs, host.children)!!.entries, host.children!!, host.properties, null)
        fold as InlineRunFold.Outcome.Folded
        return InlineSpanContent.overlay(AnnotatedString(fold.text), fold.text, fold.spans, 16f)!!
    }

    @Test
    fun `the backgrounds leave the text and everything else stays`() {
        val text = line()
        val (rest, fills) = SpanFills.take(text, 16f)
        assertEquals("Visited Span", rest.text)
        assertTrue(rest.spanStyles.none { it.item.background != Color.Unspecified })
        assertEquals(text.spanStyles.map { Triple(it.start, it.end, it.item.color) },
            rest.spanStyles.map { Triple(it.start, it.end, it.item.color) })
        // Coral first, the white of the inner box over it.
        assertEquals(Color(1f, 0.4980392156862745f, 0.3137254901960784f), fills.first().color)
        assertEquals(Color.White to "Span", fills.last().run { color to rest.text.substring(start, end) })
    }

    /**
     * The geometry SpanFills.behind takes from InlineBoxFragments; that it is drawn
     * there is shown by the picture of css-cascade/scope-visited. 20px line at
     * 16px, the first at row 16: the platform baseline is 15px down, the text is
     * moved by 1px, and the browser fills rows 16 to 36.
     */
    @Test
    fun `the fill begins a whole ascent above the baseline`() {
        val moved = HalfLeadingBaseline.deltaY(16f, 20f, 15f)
        assertEquals(1f, moved, 0f)
        val top = InlineBoxFragments.pieces(listOf(0f), listOf(0f), listOf(15f), 16f).single().top
        assertEquals(0f, top + moved, 0f)
        assertEquals(20f, InlineBoxFragments.contentHeight(16f), 0f)
    }

    @Test
    fun `raised spans and plain texts are left alone`() {
        val plain = AnnotatedString("plain")
        assertSame(plain, SpanFills.take(plain, 16f).first)
        val raised = AnnotatedString("ab", listOf(AnnotatedString.Range(
            SpanStyle(background = Color.Red, baselineShift = BaselineShift.Superscript), 0, 1)))
        assertSame(raised, SpanFills.take(raised, 16f).first)
        // A member with its own size is as high as that size.
        val big = AnnotatedString("ab", listOf(AnnotatedString.Range(SpanStyle(background = Color.Red, fontSize = 32.sp), 0, 1)))
        assertEquals(32f, SpanFills.take(big, 16f).second.single().fontPx, 0f)
        // Only where the baseline is placed, and only with the known face.
        assertTrue(SpanFills.applies(true, 20f, emptyList()))
        assertFalse(SpanFills.applies(false, 20f, emptyList()))
        assertFalse(SpanFills.applies(true, 0f, emptyList()))
        assertFalse(SpanFills.applies(true, 20f, listOf(IRProperty("FontFamily", JsonPrimitive("Ahem")))))
    }
}
