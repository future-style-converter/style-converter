// typography/inline — wave 56 (lane L18, U1): how much a raised or lowered
// inline box (`<sup>` / `<sub>`) makes ITS line box taller.
package com.styleconverter.runtime.typography.inline

// Blink's round-half-up and the registered face's two ratios live there.
import com.styleconverter.runtime.typography.HalfLeadingBaseline
import com.styleconverter.runtime.typography.ComposedLinePitch
import kotlin.math.ceil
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
 * Scope, stated: spans that carry a [InlineSpanRing.VerticalShift], and since
 * wave 58 (lane L11, U8) spans of another font size: a 24 px word in a 16 px line
 * of `line-height: 1.25` makes it 30 px high (css-overflow/line-clamp/block-
 * ellipsis-007). Only the bundled Inter face's metrics are known here — the
 * caller skips any other face.
 */
object ShiftedSpanLineGrowth {

    /** Extra line-box extent above / below the strut's own box, px, both ≥ 0. */
    data class Edge(val top: Float, val bottom: Float)

    /** The line that nothing sticks out of. */
    val NONE = Edge(0f, 0f)

    // How far the bundled Inter's ink reaches from the baseline, in em: "(" and
    // "f" up, "g" down (glyf bounds of Regular and Bold). Accented capitals
    // pass the first value; see [cut] for what then happens.
    private const val INK_UP_EM = 0.7725f
    private const val INK_DOWN_EM = 0.2158f
    /** Round letters reach this far below the baseline. */
    private const val OVERSHOOT_EM = 0.02f

    /** One shifted member in the FINAL string's coordinates. */
    data class Range(val start: Int, val end: Int, val style: InlineSpanRing.Style)

    /** The plan of one laid-out run: its box height and the per-line draw bands. */
    data class Layout(val heightPx: Int, val plan: ComposedLinePitch.Plan) {
        /** In the pixels of a screen with [density] of them in a css px. */
        fun scaled(density: Float): Layout = if (density == 1f) this else Layout(Math.round(heightPx * density),
            plan.copy(bands = plan.bands.map { ComposedLinePitch.Band(it.clipTopPx * density, it.clipBottomPx * density, it.deltaYPx * density) }))
    }

    /**
     * An inline box's ascent and descent once `line-height` is split around it.
     * Blink rounds the face's two metrics separately (SimpleFontData), floors
     * the half-leading into the ascent (FontHeight::AddLeading) and lets the
     * descent take the rest — the rule HalfLeadingBaseline is pinned on.
     */
    internal fun box(sizePx: Float, lineHeightPx: Float): Pair<Float, Float> {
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
            // An empty box on the baseline: all of it is above (LineStrut).
            if (style.strutPx != null) {
                top = maxOf(top, style.strutPx - strutUp)
                continue
            }
            // The member's used size, the same rule InlineSpanContent paints with.
            val size = style.fontSizePx ?: ((style.fontSizeEm ?: 1f) * fontSizePx)
            // The member's own line-height, by the inheritance rule above.
            // Wave 60: or the one it declares (`sup { line-height: 0 }` moves no line).
            val own = style.own.line?.usedPx(size)
                ?: if (lineHeightScales) lineHeightPx / fontSizePx * size else lineHeightPx
            val (up, down) = box(size, own)
            // Positive = raised: the box top climbs and its bottom climbs with it.
            val raise = style.shift?.let { InlineSpanRing.shiftPx(it, fontSizePx) } ?: 0f
            // Only what passes the strut's edge counts, and the tallest wins.
            top = maxOf(top, up + raise - strutUp)
            bottom = maxOf(bottom, down - raise - strutDown)
        }
        return Edge(top, bottom)
    }

    /**
     * The row where line i's draw band ends and the next one starts.
     *
     * The run is drawn once per line, clipped to the line's band and moved by
     * the line's own amount, so every pixel row must belong to exactly one
     * line, and to the line whose ink is on it. The platform's line edge does
     * that for plain text. A lowered word hangs below it and a raised word
     * reaches above it: their letters were cut there and the rest was drawn
     * with the neighbour, away from the word (wave 57 probe, text-decoration-
     * inset-005, -006 and -subelements-003). The edge therefore moves just far
     * enough to leave the shifted word's ink on its own line.
     *
     * Limit: the inks of two lines can share rows, and the cut then goes
     * through the middle of what they share. That happens where a lowered word
     * stands over a raised one, and also in tight text, where a raised word
     * reaches the descenders of the line above (32 px letters on a 32 px
     * line-height share 8 rows; on 40 px the raised word just fits).
     */
    private fun cut(
        edgePx: Float, above: List<InlineSpanRing.Style>, below: List<InlineSpanRing.Style>,
        aboveBaselinePx: Float, belowBaselinePx: Float, fontSizePx: Float, aboveDownEm: Float,
    ): Float {
        // No shifted word on either side: the platform's edge is right.
        if (above.isEmpty() && below.isEmpty()) return edgePx
        val end = inkEnd(above, aboveBaselinePx, fontSizePx, aboveDownEm)
        val start = inkStart(below, belowBaselinePx, fontSizePx)
        return if (end <= start) edgePx.coerceIn(end, start) else Math.round((end + start) / 2f).toFloat()
    }

    /** The last ink row of a line and the first one of the next, whole rows, so that no row is drawn half by each. */
    private fun inkEnd(styles: List<InlineSpanRing.Style>, baselinePx: Float, fontSizePx: Float, downEm: Float): Float =
        ceil(baselinePx + reach(styles, fontSizePx, downEm, INK_DOWN_EM, -1))

    private fun inkStart(styles: List<InlineSpanRing.Style>, baselinePx: Float, fontSizePx: Float): Float =
        floor(baselinePx - reach(styles, fontSizePx, INK_UP_EM, INK_UP_EM, 1))

    /** Ink of the host's own text ([hostEm]) and of every shifted word ([em]), at the row
     *  InlineSpanContent paints it on (positive = up). */
    private fun reach(styles: List<InlineSpanRing.Style>, fontSizePx: Float, hostEm: Float, em: Float, sign: Int): Float =
        styles.fold(hostEm * fontSizePx) { far, style ->
            val size = style.fontSizePx ?: ((style.fontSizeEm ?: 1f) * fontSizePx)
            val raise = style.shift?.let { InlineSpanRing.paintedShiftPx(it, fontSizePx) } ?: 0
            maxOf(far, em * size + sign * raise)
        }

    /** Can a letter of [line] reach below the baseline? Only what surely does not is listed. */
    fun descends(line: CharSequence): Boolean =
        line.any { it !in " \n.:-\u2026" && !(it in '0'..'9') && !(it in 'A'..'Z' && it != 'Q') && !(it in 'a'..'z' && it !in "gjpqy") }

    /** Any other member has the line box of the host (scope, header). */
    private fun canGrow(style: InlineSpanRing.Style): Boolean =
        style.shift != null || style.fontSizePx != null || style.fontSizeEm != null || style.strutPx != null ||
            style.own.line != null

    /**
     * The fold's shifted or resized members mapped into the final string, or an empty
     * list when there is none. An unalignable rewrite also answers empty —
     * InlineSpanContent logged it and drew the run without any member style,
     * so nothing is raised and nothing grows.
     */
    fun ranges(original: String, final: String, spans: List<InlineRunFold.Span>): List<Range> {
        val shifted = spans.filter { canGrow(it.style) }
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
        /** Per line: does a letter of the host's own size reach below the baseline ([descends])? */
        lineDescends: BooleanArray? = null,
    ): Layout? {
        // Nothing shifted, or not laid out yet: the untouched path.
        val n = lineStarts.size
        if (ranges.isEmpty() || n == 0) return null
        val shifted = List(n) { i ->
            // A member split over two lines grows both (each has a fragment).
            ranges.filter { it.start < lineEnds[i] && it.end > lineStarts[i] }.map { it.style }
        }
        // A strut has no ink that could need another cut.
        val inked = shifted.map { line -> line.filter { it.strutPx == null } }
        // Rows the letters of line i's own words take below its baseline.
        val downEm = FloatArray(n) { if (lineDescends?.get(it) == false) OVERSHOOT_EM else INK_DOWN_EM }
        // A merely bigger word under another line (wave 58, L11 U8): where its ink starts within the ink of
        // that line the cut would leave its uppermost row there, so the lines then keep their height (wave 59:
        // only then, not under every line; css-overflow/line-clamp/block-ellipsis-005 stood 4 px too high).
        val touches = ranges.all { it.style.shift == null && it.style.strutPx == null } && (1 until n).any { i ->
            shifted[i].isNotEmpty() && inkEnd(shifted[i - 1], baselinesPx[i - 1], fontSizePx, downEm[i - 1]) >
                inkStart(shifted[i], baselinesPx[i], fontSizePx)
        }
        if (touches) return null
        val edges = shifted.map { edge(it, fontSizePx, lineHeightPx, lineHeightScales) }
        // Shifted members that all fit inside the strut change nothing either.
        if (edges.all { it == NONE }) return null
        // The block is the sum of its line boxes, in whole pixels for Compose.
        val height = Math.round(edges.fold(n * lineHeightPx) { h, e -> h + e.top + e.bottom })
        // Where the snap will place the Text inside that height.
        val placement = (height - naturalHeightPx) / 2
        // Every baseline sits this far under its line's un-grown top.
        val strutUp = box(fontSizePx, lineHeightPx).first
        // Where each line's band ends and the next begins.
        val cuts = List(n - 1) { i ->
            cut(lineBottomsPx[i], inked[i], inked[i + 1], baselinesPx[i], baselinesPx[i + 1], fontSizePx, downEm[i])
        }
        // Kept fractional: rounding per line would add up over the lines.
        var boxTop = 0f
        val bands = List(n) { i ->
            // Where Chromium has this baseline, on a whole row.
            val target = Math.round(boxTop + edges[i].top + strutUp)
            // The next box starts under this one's full grown height.
            boxTop += edges[i].top + lineHeightPx + edges[i].bottom
            ComposedLinePitch.Band(
                // Open upwards and downwards at the run's two ends: ink may
                // pass the box there.
                clipTopPx = if (i == 0) lineTopsPx[0] - ComposedLinePitch.OPEN_BAND_PX else cuts[i - 1],
                clipBottomPx = if (i == n - 1) lineBottomsPx[i] + ComposedLinePitch.OPEN_BAND_PX else cuts[i],
                // From where Compose will paint it to where it belongs.
                deltaYPx = target - (placement + baselinesPx[i]),
            )
        }
        // ownsBaseline: no half-leading correction on top (see the contract).
        return Layout(height, ComposedLinePitch.Plan(bands, ownsBaseline = true))
    }
}
