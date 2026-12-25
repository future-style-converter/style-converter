// typography/inline — wave 56 (lane L18, U1): how much a raised or lowered
// inline box (`<sup>` / `<sub>`) makes ITS line box taller.
package com.styleconverter.runtime.typography.inline

// Blink's round-half-up and the registered face's two ratios live there.
import com.styleconverter.runtime.typography.HalfLeadingBaseline
import com.styleconverter.runtime.typography.ComposedLinePitch
import kotlin.math.floor

/**
 * CSS 2.1 §10.8.1: a line box runs from the uppermost inline-box top to the
 * lowermost inline-box bottom, the strut included. A box moved off the
 * baseline by `vertical-align: super | sub` can therefore stick out of the
 * strut's `line-height` box, and the line grows by exactly what sticks out.
 *
 * Compose cannot express that: LineHeightStyleSpan forces EVERY line of a
 * paragraph to the same height, so the folded host painted its text too high
 * by the missing growth (css-text-decor/text-decoration-inset-005 at the 2em
 * heading face: baseline 160, Chromium 167). This object computes the growth
 * (pure arithmetic, twin of ShiftedSpanLineGrowth.swift — the two pin the same
 * numbers) and turns it into the per-line draw plan ComposedLinePitch models.
 *
 * Scope, stated: only spans that carry a [InlineSpanRing.VerticalShift] are
 * counted (a merely bigger member also grows a line; no corpus document needs
 * it and it would move passing block-ellipsis captures), and only the bundled
 * Inter face's metrics are known here — the caller skips any other face.
 */
object ShiftedSpanLineGrowth {

    /** Extra line-box extent above / below the strut's own box, px, both ≥ 0. */
    data class Edge(val top: Float, val bottom: Float)

    /** The line that nothing sticks out of. */
    val NONE = Edge(0f, 0f)

    /** One shifted member in the FINAL string's coordinates. */
    data class Range(val start: Int, val end: Int, val style: InlineSpanRing.Style)

    /** The plan of one laid-out run: its box height and the per-line draw bands. */
    data class Layout(val heightPx: Int, val plan: ComposedLinePitch.Plan)

    /**
     * An inline box's ascent and descent once `line-height` is split around it.
     * Blink rounds the face's two metrics separately (SimpleFontData), floors
     * the half-leading into the ascent (FontHeight::AddLeading) and lets the
     * descent take the rest — the rule HalfLeadingBaseline is pinned on.
     */
    private fun box(sizePx: Float, lineHeightPx: Float): Pair<Float, Float> {
        // Rounded one by one: rounding their sum would lose a row at some sizes.
        val ascent = HalfLeadingBaseline.blinkRound(HalfLeadingBaseline.ASCENT_EM * sizePx)
        val descent = HalfLeadingBaseline.blinkRound(HalfLeadingBaseline.DESCENT_EM * sizePx)
        // §10.8.1 leading, half above; negative half-leading is legitimate.
        val a = floor(ascent + (lineHeightPx - (ascent + descent)) / 2f)
        // The two parts always add up to the used line-height.
        return a to (lineHeightPx - a)
    }

    /**
     * The growth of one line holding the shifted [styles].
     *
     * @param lineHeightPx the host's used line-height.
     * @param lineHeightScales true when that line-height is a NUMBER (the
     *   reference's `line-height: 1.25`), which a member inherits as a factor of
     *   its own size; false for a length, inherited as is (CSS 2.1 §10.8.1).
     */
    fun edge(
        styles: List<InlineSpanRing.Style>,
        fontSizePx: Float,
        lineHeightPx: Float,
        lineHeightScales: Boolean,
    ): Edge {
        // No size or no CSS box (`normal`): the face's own stacking is the answer.
        if (fontSizePx <= 0f || lineHeightPx <= 0f) return NONE
        // The host's own box is what every line has at least (the strut).
        val (strutUp, strutDown) = box(fontSizePx, lineHeightPx)
        // 0 = nothing sticks out; members can only make the line taller.
        var top = 0f
        var bottom = 0f
        for (style in styles) {
            // Unshifted members are out of scope (header).
            val shift = style.shift ?: continue
            // The member's used size, the same rule InlineSpanContent paints with.
            val size = style.fontSizePx ?: ((style.fontSizeEm ?: 1f) * fontSizePx)
            // The member's own line-height, by the inheritance rule above.
            val own = if (lineHeightScales) lineHeightPx / fontSizePx * size else lineHeightPx
            val (up, down) = box(size, own)
            // Positive = raised: the box top climbs and its bottom climbs with it.
            val raise = InlineSpanRing.shiftPx(shift, fontSizePx)
            // Only what passes the strut's edge counts, and the tallest wins.
            top = maxOf(top, up + raise - strutUp)
            bottom = maxOf(bottom, down - raise - strutDown)
        }
        return Edge(top, bottom)
    }

    /**
     * The fold's shifted members mapped into the final string, or an empty
     * list when none is shifted. An unalignable rewrite also answers empty —
     * InlineSpanContent logged it and drew the run without any member style,
     * so nothing is raised and nothing grows.
     */
    fun ranges(original: String, final: String, spans: List<InlineRunFold.Span>): List<Range> {
        // Unshifted members never grow a line here (scope, header).
        val shifted = spans.filter { it.style.shift != null }
        if (shifted.isEmpty()) return emptyList()
        // Spans index the folded text; text-transform and line breaking may
        // have changed it, so their ends go through the ring's own index map.
        val map = InlineSpanRing.alignment(original, final) ?: return emptyList()
        return shifted.mapNotNull { s ->
            // The same impossible-range guard the overlay applies.
            if (s.start < 0 || s.end > original.length || s.start > s.end) return@mapNotNull null
            // A member the rewrite removed has no fragment and grows nothing.
            Range(map[s.start], map[s.end], s.style).takeIf { it.start < it.end }
        }
    }

    /**
     * Lay the run's lines out on grown line boxes.
     *
     * Every baseline is placed where Chromium has it — boxes above, this
     * line's growth, then the strut's ascent — from the baseline Compose
     * MEASURED, because LineHeightStyleSpan centres the first line's enlarged
     * metrics in the fixed height and so moves the whole run by an amount that
     * depends on the members. The caller must not add its own baseline
     * correction on top.
     *
     * @return null when no line grows: the caller keeps its untouched path.
     */
    fun layout(
        ranges: List<Range>,
        fontSizePx: Float,
        lineHeightPx: Float,
        lineHeightScales: Boolean,
        lineStarts: IntArray,
        lineEnds: IntArray,
        lineTopsPx: FloatArray,
        lineBottomsPx: FloatArray,
        baselinesPx: FloatArray,
        naturalHeightPx: Int,
    ): Layout? {
        // Nothing shifted, or not laid out yet: the untouched path.
        val n = lineStarts.size
        if (ranges.isEmpty() || n == 0) return null
        val edges = List(n) { i ->
            // A member split over two lines grows both (each has a fragment).
            edge(ranges.filter { it.start < lineEnds[i] && it.end > lineStarts[i] }
                .map { it.style }, fontSizePx, lineHeightPx, lineHeightScales)
        }
        // Shifted members that all fit inside the strut change nothing either.
        if (edges.all { it == NONE }) return null
        // The block is the sum of its line boxes, in whole pixels for Compose.
        val height = Math.round(edges.fold(n * lineHeightPx) { h, e -> h + e.top + e.bottom })
        // Where the snap will place the Text inside that height.
        val placement = (height - naturalHeightPx) / 2
        // Every baseline sits this far under its line's un-grown top.
        val strutUp = box(fontSizePx, lineHeightPx).first
        // Kept fractional: rounding per line would add up over the lines.
        var boxTop = 0f
        val bands = List(n) { i ->
            // Where Chromium has this baseline, on a whole row.
            val target = Math.round(boxTop + edges[i].top + strutUp)
            // The next box starts under this one's full grown height.
            boxTop += edges[i].top + lineHeightPx + edges[i].bottom
            ComposedLinePitch.Band(
                // The first band is open upwards: ink may pass the box there.
                clipTopPx = lineTopsPx[i] - if (i == 0) ComposedLinePitch.OPEN_BAND_PX else 0f,
                // A lowered member's descenders hang below the platform's line
                // box by up to the growth, so the band reaches that far down
                // (the next line's ink starts lower than that).
                clipBottomPx = lineBottomsPx[i] +
                    if (i == n - 1) ComposedLinePitch.OPEN_BAND_PX else edges[i].bottom,
                // From where Compose will paint it to where it belongs.
                deltaYPx = target - (placement + baselinesPx[i]),
            )
        }
        // ownsBaseline: no half-leading correction on top (see the contract).
        return Layout(height, ComposedLinePitch.Plan(bands, ownsBaseline = true))
    }
}
