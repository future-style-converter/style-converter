package com.styleconverter.runtime.typography.inline

// Wave 47 (lane Z6) — the Compose styled-span MOUNT's pins: the overlay
// maps fold ranges through the string surgery, keeps every base span
// intact, and resolves the member em factor against the paragraph size.
// Plain object construction (AnnotatedString is a value type), no
// composition needed — the same JVM-only approach InlineAtomContentTest
// takes for the atom mount.

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineSpanContentTest {

    /** block-ellipsis-004's span attribution, typed (the ring's output). */
    private val purpleBoldItalic15em = InlineSpanRing.Style(
        ink = InlineSpanRing.Ink(0.5019608f, 0f, 0.5019608f, 1f),
        fontSizeEm = 1.5f,
        fontWeight = 700,
        italic = true,
    )

    @Test
    fun `overlay - the member range styles the final string with em resolved against the paragraph`() {
        // The fold's merged string and its (surgery-free) final twin.
        val original = "Line 1\nLine 2\nLine 3\nLine 4"
        val out = InlineSpanContent.overlay(
            base = AnnotatedString(original),
            original = original,
            spans = listOf(InlineRunFold.Span(5, 14, 27, purpleBoldItalic15em)),
            paragraphFontSizePx = 16f,
        )!!
        // Glyphs untouched; exactly one added span over "Line 3\nLine 4".
        assertEquals(original, out.text)
        val range = out.spanStyles.single()
        assertEquals(14, range.start)
        assertEquals(27, range.end)
        // 1.5em × the paragraph's resolved 16px = 24 (px == sp harness).
        assertEquals(24.sp, range.item.fontSize)
        assertEquals(FontWeight(700), range.item.fontWeight)
        assertEquals(FontStyle.Italic, range.item.fontStyle)
        assertEquals(Color(0.5019608f, 0f, 0.5019608f, 1f), range.item.color)
    }

    @Test
    fun `overlay - ranges remap through pre-break surgery and base spans survive`() {
        // The pre-break rewrote the member-boundary space as '\n' — the
        // member range (over "bbb", original 4..7) must land at 4..7 in
        // the transformed string too, ON TOP of an existing base span
        // (word-spacing kern, script fallback…), which stays untouched.
        val base = buildAnnotatedString {
            append("aaa\nbbb")
            addStyle(SpanStyle(fontWeight = FontWeight(300)), 0, 7)
        }
        val out = InlineSpanContent.overlay(
            base = base,
            original = "aaa bbb",
            spans = listOf(
                InlineRunFold.Span(1, 4, 7, InlineSpanRing.Style(fontWeight = 700, underline = true))
            ),
            paragraphFontSizePx = 16f,
        )!!
        assertEquals(2, out.spanStyles.size)
        // The base paragraph span survives verbatim…
        assertEquals(FontWeight(300), out.spanStyles[0].item.fontWeight)
        // …and the member's own lands after it (added LAST = wins on
        // overlap, the CSS inner-box order), at the remapped range.
        assertEquals(FontWeight(700), out.spanStyles[1].item.fontWeight)
        // Wave 57 (lane L3): its underline is no span attribute any more; the
        // paragraph's painter draws it (InlineRunFold.Outcome.Folded.lines).
        assertNull(out.spanStyles[1].item.textDecoration)
        assertEquals(4, out.spanStyles[1].start)
        assertEquals(7, out.spanStyles[1].end)
    }

    @Test
    fun `overlay - unalignable surgery answers null so the caller renders un-spanned`() {
        // A case rewrite is outside the modeled op set (the fold's
        // font-variant host gate makes this unreachable in production —
        // this pins the defensive fallback, not a live path).
        assertNull(
            InlineSpanContent.overlay(
                base = AnnotatedString("ABC"),
                original = "abc",
                spans = listOf(InlineRunFold.Span(0, 0, 3, InlineSpanRing.Style(underline = true))),
                paragraphFontSizePx = 16f,
            )
        )
    }

    @Test
    fun `overlay - a range fully consumed by surgery styles nothing`() {
        // The member was a lone collapsible space the breaker dropped —
        // an empty overlay range would be invalid; it is skipped instead.
        val out = InlineSpanContent.overlay(
            base = AnnotatedString("ab"),
            original = "a b",
            spans = listOf(InlineRunFold.Span(0, 1, 2, InlineSpanRing.Style(underline = true))),
            paragraphFontSizePx = 16f,
        )!!
        assertTrue(out.spanStyles.isEmpty())
    }

    // ── the sup/sub BaselineShift round trip (wave 48, corrected wave 57) ─
    // BaselineShiftSpan adds ceil(paint.ascent() × multiplier), and the paint
    // still has the PARAGRAPH's size then: Compose sets the shift span before
    // the font-size span. These pins run the REAL overlay and replay that
    // arithmetic, so a drift in the rule or in the conversion fails. The old
    // pins multiplied by the member's size, which the device does not do.

    /** The rows Compose moves the word by: positive = up. */
    private fun rows(multiplier: Float, paragraphPx: Float): Int {
        // TextPaint.ascent() is negative, as in android.text.
        val ascent = -com.styleconverter.runtime.typography.HalfLeadingBaseline.ASCENT_EM * paragraphPx
        return -kotlin.math.ceil((ascent * multiplier).toDouble()).toInt()
    }

    /** The overlay's emitted BaselineShift multiplier for one styled span
     *  over "e = mc2." (subelements-002's shape), or null when none. */
    private fun overlayShiftMultiplier(style: InlineSpanRing.Style, paragraphPx: Float): Float? {
        val out = InlineSpanContent.overlay(
            base = AnnotatedString("e = mc2."),
            original = "e = mc2.",
            spans = listOf(InlineRunFold.Span(0, 6, 7, style)),
            paragraphFontSizePx = paragraphPx,
        )!!
        // Exactly the shifted span's multiplier (null = no shift emitted).
        return out.spanStyles.firstOrNull { it.item.baselineShift != null }
            ?.item?.baselineShift?.multiplier
    }

    @Test
    fun `spanStyle - inset-005's words move by the reference's rows`() {
        // css-text-decor/text-decoration-inset-005, the converter's document:
        // at 32 px Chromium raises "quick" by 12 rows and lowers "row" by 7.
        val s = com.styleconverter.runtime.typography.UAHeadingFaceReplay.site(
            com.styleconverter.runtime.typography.UAHeadingFaceWire.INSET_005, "text-decoration-inset-005__1__0-069")
        val children = s.component.children!!
        val plan = com.styleconverter.runtime.core.renderer.InlineRunPlan.resolve(s.component.runs, children)!!
        val folded = InlineRunFold.fold(plan.entries, children, s.mergedPreUa, s.component.lang)
            as InlineRunFold.Outcome.Folded
        val out = InlineSpanContent.overlay(AnnotatedString(folded.text), folded.text, folded.spans, 32f)!!
        val moved = out.spanStyles.mapNotNull { r ->
            r.item.baselineShift?.let { folded.text.substring(r.start, r.end) to rows(it.multiplier, 32f) }
        }
        assertEquals(listOf("quick" to 12, "row" to -7), moved)
    }

    /** Wave 59: css-text/boundary-shaping-002, a letter raised by 1em in a document font
     *  (Linux Libertine, ascent 1832 / 2048). Fails with Inter's ascent in the conversion. */
    @Test
    fun `spanStyle - a raised letter moves by the ascent of its own face`() {
        val style = InlineSpanRing.Style(shift = InlineSpanRing.VerticalShift(up = true, lengthEm = 1f))
        val ascentEm = 1832f / 2048f
        val out = InlineSpanContent.overlay(AnnotatedString("office"), "office",
            listOf(InlineRunFold.Span(0, 2, 3, style)), 36f, ascentEm)!!
        val m = out.spanStyles.firstNotNullOf { it.item.baselineShift?.multiplier }
        assertEquals(36, -kotlin.math.ceil((-ascentEm * 36f * m).toDouble()).toInt())
    }

    @Test
    fun `spanStyle - sup and sub land on the rounded shift at every probe size`() {
        for (tag in listOf("sup", "sub")) {
            val style = (InlineSpanRing.admit(tag, emptyList(), emptyList())
                as InlineSpanRing.Admission.Admitted).style
            for (paragraphPx in listOf(16f, 32f, 48f, 96f)) {
                val m = overlayShiftMultiplier(style, paragraphPx)!!
                // The one pinned rule: parent/3 + 1 up, parent/5 + 1 down.
                assertEquals("$tag at $paragraphPx", Math.round(InlineSpanRing.shiftPx(style.shift!!, paragraphPx)),
                    rows(m, paragraphPx))
            }
        }
        // A span without a shift carries no BaselineShift at all.
        assertNull(overlayShiftMultiplier(InlineSpanRing.Style(italic = true), 32f))
    }

    @Test
    fun `spanStyle - a nested sup under a 30px outer rebases the shift on the OUTER size`() {
        // subelements-002's `<i>e = mc<sup>2</sup></i>` with a 30px i: the
        // shift parent is 30px, so 30/3 + 1 = 11 rows, whatever the paragraph.
        val outer = (InlineSpanRing.admit("i", emptyList(), emptyList())
            as InlineSpanRing.Admission.Admitted).style.copy(fontSizePx = 30f)
        val nested = (InlineSpanRing.admit("sup", emptyList(), emptyList())
            as InlineSpanRing.Admission.Admitted).style
        val composed = InlineSpanRing.composeNested(outer, nested)!!
        assertEquals(11, rows(overlayShiftMultiplier(composed, 16f)!!, 16f))
    }
}
