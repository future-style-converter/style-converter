// typography/inline — wave 47 (lane Z6): the STYLED-SPAN RING's Compose
// mount. InlineSpanRing admits a folded member's styling and the fold
// records its range over the MERGED string; this module carries those
// ranges through the leaf pipeline's string surgery (soft-hyphen strip +
// rule-B pre-break — InlineSpanRing.alignment) and overlays one
// SpanStyle per span on the final AnnotatedString the single Text
// renders. The Compose twin of the iOS PlaceholderLabel segment build.
package com.styleconverter.runtime.typography.inline

// The final-string span overlay is ordinary AnnotatedString machinery —
// the exact vehicle the small-caps / word-spacing / script-fallback
// passes already use, so member styles compose with (and, added last,
// override) those paragraph-level spans where they overlap.
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.sp
// Wave 48 (lane W4): the registered face's ascent ratio — the sup/sub
// baseline shift converts px → BaselineShift through it (see spanStyle).
import com.styleconverter.runtime.typography.CssFontFamilyResolver
import com.styleconverter.runtime.typography.HalfLeadingBaseline

/**
 * InlineSpanContent — overlay the fold's member [InlineRunFold.Span]s
 * onto the paragraph's final AnnotatedString.
 *
 * Called at the very end of PlaceholderContent's string pipeline (after
 * small caps / word-spacing / script fallback / atom annotation), so:
 *   • the ranges are remapped ONCE, from the fold's merged string into
 *     the final render string, via [InlineSpanRing.alignment] — the two
 *     differ only by the soft-hyphen strip and the rule-B pre-break's
 *     newline surgery (both platforms' op set, proven there);
 *   • member spans are ADDED LAST, so where they overlap a paragraph
 *     span (word-spacing kerns, script-fallback fonts) the member's
 *     attribute wins — the CSS nesting order (the member is the inner
 *     box).
 * Returns null when the alignment cannot explain the surgery — the
 * caller logs and renders the un-spanned base: degraded STYLE, never
 * wrong glyphs (and never silent — the log is the breadcrumb).
 */
object InlineSpanContent {

    /**
     * @param base the paragraph's fully-transformed AnnotatedString (the
     *   exact instance the Text would render without spans).
     * @param original the fold's merged string ([InlineRunFold.Outcome.
     *   Folded.text]) — the coordinate space the spans were recorded in.
     * @param spans the fold's member ranges, wire order.
     * @param paragraphFontSizePx the paragraph's RESOLVED font size — the
     *   base a member's em/% font-size factor multiplies (css-values-4
     *   §6.1.1: the fold host is the member's CSS parent).
     * @param ascentEm the ascent of the paragraph's face; Inter's where it is not known.
     */
    fun overlay(
        base: AnnotatedString,
        original: String,
        spans: List<InlineRunFold.Span>,
        paragraphFontSizePx: Float,
        ascentEm: Float = HalfLeadingBaseline.ASCENT_EM,
    ): AnnotatedString? {
        // One alignment for all spans — null the moment the final string
        // cannot be explained by the modeled op set (caller falls back).
        val map = InlineSpanRing.alignment(original, base.text) ?: return null
        return buildAnnotatedString {
            // The base keeps every existing span style AND annotation
            // (atom InlineTextContent bindings included) — Builder.append
            // copies them all verbatim.
            append(base)
            for (span in spans) {
                // Guard impossible ranges defensively (the fold only
                // emits 0 ≤ start ≤ end ≤ original.length; a leaf's may name the
                // line feed that FoldLine.closed took from the end).
                if (span.start < 0 || span.start > original.length || span.start > span.end) continue
                val start = map[span.start]
                val end = map[minOf(span.end, original.length)]
                // A range fully consumed by the surgery (all its chars
                // deleted) styles nothing — skip the empty overlay.
                if (start >= end) continue
                addStyle(spanStyle(span.style, paragraphFontSizePx, ascentEm), start, end)
            }
            // Wave 60: `background-clip: text`.
            LetterGradient.overlay(this, base.text, spans, paragraphFontSizePx) { map[minOf(it, original.length)] }
        }
    }

    /**
     * Wave 58: a line for the pre-break's measurer, every piece in its own face ([build] makes
     * the paragraph's string of a piece, as the label does).
     */
    fun faced(
        pieces: List<com.styleconverter.runtime.typography.wrapping.FaceMarks.Piece>,
        paragraphFontSizePx: Float,
        build: (String) -> AnnotatedString,
    ): AnnotatedString = buildAnnotatedString {
        for (piece in pieces) {
            val start = length
            append(build(piece.text))
            piece.face?.let { addStyle(spanStyle(it, paragraphFontSizePx), start, length) }
        }
    }

    /** One member [InlineSpanRing.Style] → the Compose SpanStyle the
     *  range renders with. Unset fields stay null/unspecified so the
     *  paragraph's own style shows through — the CSS inheritance model. */
    private fun spanStyle(
        style: InlineSpanRing.Style, paragraphFontSizePx: Float, ascentEm: Float = HalfLeadingBaseline.ASCENT_EM
    ): SpanStyle {
        // Member font-size: absolute px, or the em/% factor against the
        // paragraph's resolved size (px == sp in the density-1 harness).
        val sizePx = style.fontSizePx ?: style.fontSizeEm?.let { it * paragraphFontSizePx }
        // Wave 48 (lane W4) — the sup/sub UA shift. Blink resolves the
        // super/sub keywords as PIXELS off the PARENT's computed size
        // (LayoutBoxModelObject::VerticalPosition: super raises size/3+1,
        // sub lowers size/5+1 — ref-verified in VerticalShift's banner).
        // Compose's BaselineShiftSpan adds `ceil(ascent × multiplier)` to
        // TextPaint.baselineShift. The ascent there is the PARAGRAPH face's,
        // not the member's smaller one: SpannableExtensions.setSpanStyle sets
        // the shift span before the font-size span, and spans run in that
        // order (ui-text 1.13.1). Dividing by the member's size moved words
        // 1.2 times too far (wave 57 probe, inset-005 at 32 px: "quick" 14
        // rows up and "row" 9 down, against Chromium's 12 and 7).
        // The half row lands `ceil` on the whole row wanted for both signs:
        // ceil(−12.5) = −12 raises by 12, ceil(6.5) = 7 lowers by 7.
        val baselineShift = style.shift?.let { s ->
            // The pixel rule lives in ONE pinned helper (fix lane F5 —
            // InlineSpanRing.shiftPx: parentPx ?? parentEm × paragraph,
            // then super parent/3+1 / sub −(parent/5+1)), shared with the
            // iOS twin so the two seams cannot drift.
            val rows = InlineSpanRing.paintedShiftPx(s, paragraphFontSizePx) + 0.5f
            // `ascentEm` is the face's own for a font of the document (wave 59): with
            // Inter's, a letter of css-text/boundary-shaping-002 whose font has an
            // ascent of .894em went up 34 rows of its 36. NAMED LIMITATION: a system
            // face (serif, monospace) and a script-fallback face still count with
            // Inter's ascent (DocumentFontTypefaces.ascentEm is null for them), and
            // the raise is off by the ratio of the two.
            BaselineShift(rows / (ascentEm * paragraphFontSizePx))
        }
        // No textDecoration: a member's lines are drawn by the paragraph's own
        // painter, with their colour, inset and box (wave 57, lane L3 —
        // MemberDecorationLines, InlineRunFold.Outcome.Folded.lines).
        return SpanStyle(
            // The member's own `color`, or unspecified = inherit. Under a gradient the ink is opaque: a brush takes
            // the alpha of the colour below it.
            color = if (style.letters != null) Color.Black else style.ink?.let { Color(it.r, it.g, it.b, it.a) } ?: Color.Unspecified,
            // TextUnit.Unspecified inherits the paragraph size.
            fontSize = sizePx?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            fontWeight = style.fontWeight?.let { FontWeight(it) },
            fontStyle = if (style.italic) FontStyle.Italic else null,
            // Wave 59: a `<code>` leaves the paragraph's face for the monospaced one.
            fontFamily = if (style.mono) CssFontFamilyResolver.resolveEntry("monospace")
                // Wave 60: the member's own family, resolved like a paragraph's.
                else style.own.family?.let { CssFontFamilyResolver.resolve(it.data) },
            letterSpacing = style.own.trackingPx(paragraphFontSizePx)?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            // Wave 48 (lane W4): null for every shift-less span keeps the
            // pre-wave-48 SpanStyle byte-identical.
            baselineShift = baselineShift,
            fontFeatureSettings = style.own.features,
            // Wave 50 (lane B9): a glyph-less member's own background band,
            // and since wave 56 (lane L19) a flat glyph-bearing member's
            // (css-backgrounds-3 §2.1) — Unspecified, hence byte-identical,
            // for every member the ring admits without one.
            background = style.background?.let { Color(it.r, it.g, it.b, it.a) }
                ?: Color.Unspecified,
        )
    }
}
