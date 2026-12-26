// DecorationOps.kt — pure decoration-line PATTERN + placement geometry
// (applier campaign wave 21, lane TEXTDECOR, B-RC8/B-RC7).
//
// BYTE-PARALLEL TWIN of the iOS runtime's
// runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/
// decoration/DecorationOps.swift — same functions, same constants, same
// pin table. Change one, change both.
//
// Why this file exists: the extractors already parsed
// `text-decoration-style` / `text-decoration-thickness` into
// TextStyleApplier.TextDecorationConfig, but the owned decoration
// painter SILENTLY dropped both — every style painted as a SOLID rect
// at font-derived auto thickness (the exact lossy:false loss this wave
// exists to kill). This file turns one solid band into the styled op
// list (rect runs / circle runs) with Chromium-matched rhythm.
//
// GEOMETRY ORACLE — the algorithm is ported from Blink and then pinned
// against the live wave-21 ref PNGs (tools/wpt/refs/9b5435e55e0b54a6cd0
// 9c1c563861eb3c999cef1/white-black-ink-font-lh/css-text-decor/):
//   Blink sources (chromium main, fetched 2026-07-26):
//     • third_party/blink/renderer/platform/graphics/styled_stroke_data.cc
//       — SelectBestDashGap + DashEffectFromStrokeStyle (dash/dot fit)
//     • third_party/blink/renderer/core/paint/decoration_line_painter.cc
//       — DrawLineAsStroke (round-cap inset, mid-row snap, odd-width
//       half-pixel shift), StrokeIsDashed (dotted ≤3px = square dashes)
//   Measured pins (text-decoration-dotted-001.png, 390×600 canvas, red
//   underline bands for thickness 10/20/30 @92px Arial, run x-start 62,
//   run width W=460 — solved from all three pitches simultaneously):
//     t=10: band rows 207-216, dot pitch 19.565 (gap 9.565)
//     t=20: band rows 363-382, dot pitch 40.000 (gap 20.000)
//     t=30: band rows 519-548, dot pitch 61.429 (gap 31.429)
//   text-decoration-dotted-002.png (same layout, W=409):
//     pitches 19.950 / 38.900 / 63.167 — same algorithm, second W. ✓
//   Underline placement (both refs): band TOP − text ink bottom row =
//   5 / 10 / 15 for t = 10 / 20 / 30 → gap below the snapped baseline
//   = max(1, ceil(t/2)), Blink's ComputeUnderlineOffsetAuto gap term
//   (third_party/blink/renderer/core/layout/text_decoration_offset.cc).
//
// WAVE-35 (lane B8) CLOSEOUT — text-decoration-dotted-001/002 are
// GLYPH-ADVANCE-BOUND, not painter-bound. Wave 34 left both at ~0.53
// composed-vs-ref (iOS 0.5303/0.5416, Android 0.5303/0.5778) and lane B
// skipped them; this wave pixel-diffed them against the frozen refs and
// the residual is NOT attributable to anything in this file:
//   • Underline GAP: bandTop − glyph-ink-bottom = 5 / 10 / 15 px for
//     T = 10 / 20 / 30 on the ref AND on both natives — explicitUnderline
//     GapPx is exact on all three.
//   • Band HEIGHT (10/20/30) and dot DIAMETER (10/20/30) — exact.
//   • Dot PHASE: first dot's left edge sits on x = 62 on ref and both
//     natives — exact.
//   • Dot RHYTHM: feeding each platform's OWN measured run width W back
//     through selectBestDashGap reproduces its observed pitches for all
//     three thicknesses simultaneously to < 0.25px residual. The pitches
//     differ only because W does: ref 460.1 / 409.1 (001 / 002) vs
//     Android 489.3 / 417.7 and iOS 371.1 / 445.9 — a −19%…+9% text
//     ADVANCE divergence at 92px, i.e. font fallback, not dash fitting.
//   • Layer split (red decoration ink vs black glyph ink, scored
//     separately): red 0.85–0.90, black 0.65–0.66. The glyph raster is
//     the dominant loss (glyph ink is 71 rows tall vs the ref's 69) and
//     the per-line block advance is 158/163 vs the ref's 156.
//   Counterfactuals on the frozen captures: re-aligning every band
//   vertically buys +0.03…+0.12; clipping to the ref's content right
//   edge buys +0.002. Both together still land at 0.61–0.67. So even a
//   perfect decoration painter cannot pass these two tests — they are
//   bounded by text metrics (a css-text / metric-probe concern), and
//   should be classified `blocked-platform: glyph-advance`, not
//   `failing`. Probes: _diag35/b8/{scan,runs,solveW,attrib,inkiso}.mjs,
//   validated by reproducing the frozen manifest numbers exactly.
//
// Pure Kotlin over Float — no Compose/Android types — so the JVM suite
// (DecorationOpsTest) pins every branch without a raster.
package com.styleconverter.runtime.typography

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

object DecorationOps {

    /**
     * The five css-text-decor-3 §2.3 line styles, mirrored as an OWN
     * enum so this file stays dependency-free (pure Kotlin, no Compose
     * / applier imports — standalone-compilable for the JVM pin suite).
     * The renderer maps TextStyleApplier.TextDecorationStyleType (same
     * member names) at the call site; the iOS twin maps its
     * TextDecorationPattern the same way.
     */
    enum class LineStyle {
        SOLID, DOUBLE, DOTTED, DASHED, WAVY,
        /** The browser's spelling / grammar marker; no CSS keyword. */
        ERROR_MARKER,
    }

    /** One paint op in text-layout px space (density-1 harness). */
    sealed interface Op {
        /** Axis-aligned filled rect — solid bands and dash runs. */
        data class Band(val left: Float, val top: Float, val width: Float, val height: Float) : Op
        /** Filled circle — one thick-dotted dot (Blink round cap, diameter = thickness). */
        data class Dot(val centerX: Float, val centerY: Float, val radius: Float) : Op
        /** One wavy line between two x: a cubic per [period] whose two control points stand [reach] below and above
         *  [centerY] (wave 58). */
        data class Wave(
            val left: Float, val right: Float, val centerY: Float,
            val period: Float, val reach: Float, val thickness: Float,
        ) : Op
    }

    /** Blink kEpsilon (styled_stroke_data.cc): shaves the dot pitch so
     *  rounding along the line never drops the END dot. */
    private const val DASH_FIT_EPSILON = 0.01f

    /**
     * Blink SelectBestDashGap (styled_stroke_data.cc), open-path form:
     * pick the gap that deviates least from [gapLength] while fitting a
     * whole number of dashes into [strokeLength]. Pinned against both
     * dotted refs (file-header table): (460,10,10)→9.565, (460,20,20)→20,
     * (460,30,30)→31.429, (409,30,30)→33.167.
     */
    fun selectBestDashGap(strokeLength: Float, dashLength: Float, gapLength: Float): Float {
        // Open path: one virtual trailing gap is available beyond the end.
        val available = strokeLength + gapLength
        // Candidate dash counts bracketing the ideal-density fit.
        val minNumDashes = floor(available / (dashLength + gapLength))
        val maxNumDashes = minNumDashes + 1f
        // Open path has one fewer gap than dashes.
        val minNumGaps = minNumDashes - 1f
        val maxNumGaps = maxNumDashes - 1f
        // The gap each candidate count forces.
        val minGap = (strokeLength - minNumDashes * dashLength) / minNumGaps
        val maxGap = (strokeLength - maxNumDashes * dashLength) / maxNumGaps
        // Keep whichever deviates least from the ideal (never a ≤0 gap).
        return if (maxGap <= 0f || abs(minGap - gapLength) < abs(maxGap - gapLength)) minGap else maxGap
    }

    /**
     * Blink GetSnappedPointsForTextLine + DrawLineAsStroke: the stroked
     * centerline row = floor(top + max(h/2, 0.5)), shifted +0.5 when the
     * ROUNDED thickness is odd so an odd-width stroke aligns to the
     * pixel grid ("For odd widths, shift the line down by 0.5").
     */
    private fun snappedMidY(top: Float, thicknessPx: Float, roundedThickness: Int): Float {
        // Integer mid row like Blink's gfx::Point snap.
        val mid = floor(top + max(thicknessPx / 2f, 0.5f))
        // Odd-width pixel-grid alignment.
        return if (roundedThickness % 2 == 1) mid + 0.5f else mid
    }

    /**
     * Expand ONE line into the op list of its style. [top] may carry a fraction (a strike's does): each style rounds it
     * its own way. [kind] says on which side the second line of `double` lies and where a wave is centred
     * ([DecorationLineRules]).
     */
    fun styleOps(
        left: Float,
        top: Float,
        width: Float,
        thicknessPx: Float,
        style: LineStyle,
        kind: DecorationColorOps.LineKind = DecorationColorOps.LineKind.UNDERLINE,
    ): List<Op> = if (width <= 0f) emptyList() else when (style) {
        // Chromium round-cap dot runs (≤3px: square-dash runs).
        LineStyle.DOTTED -> dottedOps(left, top, width, thicknessPx)
        // Chromium butt-cap dash runs.
        LineStyle.DASHED -> dashedOps(left, top, width, thicknessPx)
        LineStyle.DOUBLE -> DecorationLineRules.double(left, top, width, thicknessPx, kind)
        LineStyle.WAVY -> listOf(DecorationLineRules.wavy(left, top, width, thicknessPx, kind))
        LineStyle.SOLID -> listOf(DecorationLineRules.solid(left, top, width, thicknessPx))
        LineStyle.ERROR_MARKER -> DecorationLineRules.errorMarker(left, top, width)
    }

    /**
     * `text-decoration-style: dotted` — Blink DashEffectFromStrokeStyle.
     * Thickness > 3px: zero-length dashes + round caps = CIRCLES of
     * diameter = thickness; the line is inset t/2 per end so caps don't
     * overhang (ref: dot LEFT edges sit exactly on the run start x=62
     * for all three thicknesses). Thickness ≤ 3px (StrokeIsDashed):
     * square t-on/t-off dashes, butt caps, no gap fitting.
     */
    fun dottedOps(left: Float, top: Float, width: Float, thicknessPx: Float): List<Op> {
        // Zero inked extent → nothing (browser paints nothing).
        if (width <= 0f) return emptyList()
        // Blink DrawLineAsStroke: pattern lengths use the ROUNDED int
        // thickness (roundf), floored at 1 so thin lines still pattern.
        val t = max(1, Math.round(thicknessPx))
        // Stroke centerline row (odd widths ride +0.5 — header helper).
        val midY = snappedMidY(top, thicknessPx, t)
        // ≤3px dotted is drawn as square dashes (StrokeIsDashed) with
        // dash = gap = t and NO SelectBestDashGap (only kDashedStroke
        // adjusts its gap in Blink).
        if (t <= 3) return dashRunOps(left, midY, width, thicknessPx, t.toFloat(), t.toFloat(), fitGap = false)
        // Round caps extend t/2 beyond each endpoint → Blink insets the
        // stroked segment; the DASH PHASE then runs over width − t.
        val insetPathLength = width - t
        // Blink: path_length (the PRE-inset width) too short for 2 dots
        // → a single dot at the inset start.
        if (width < 2f * t) return listOf(Op.Dot(left + t / 2f, midY, thicknessPx / 2f))
        // Chromium-fit gap (pinned: 9.565 / 20.0 / 31.429 at W=460).
        val gap = selectBestDashGap(width, t.toFloat(), t.toFloat())
        // Dash interval {0, gap + t − ε}: dot centers every gap+t−ε.
        val pitch = gap + t - DASH_FIT_EPSILON
        // One circle per pattern point that lands on the inset segment
        // (the ε above is exactly what keeps the END dot inside). The
        // FIRST dot is unconditional (do-while): at width == 2t exactly,
        // SelectBestDashGap divides by zero gaps → gap = +Inf (Blink hits
        // the same IEEE Inf) and 0·Inf = NaN would skip the k=0 test —
        // but Skia always paints the phase-0 dot of a dash interval, so
        // Blink renders ONE dot there, not zero (wave-21 skeptic pin).
        val ops = mutableListOf<Op>()
        var k = 0
        do {
            // Center = inset start + k pitches; radius = t/2 (round cap).
            // k=0 must not touch pitch at all: 0·Inf = NaN, and the
            // phase-0 dot sits exactly at the inset start regardless.
            val dx = if (k == 0) 0f else k * pitch
            ops.add(Op.Dot(left + t / 2f + dx, midY, thicknessPx / 2f))
            k++
        } while (k * pitch <= insetPathLength)
        return ops
    }

    /**
     * `text-decoration-style: dashed` — Blink DashEffectFromStrokeStyle
     * kDashedStroke: dash = t × (t≥3 ? 2 : 3), ideal gap = t ×
     * (t≥3 ? 1 : 2) (thin lines need longer dashes/gaps to stay legible
     * — Blink's DashLengthRatio/DashGapRatio), gap then refitted via
     * SelectBestDashGap. Butt caps, no endpoint inset.
     */
    fun dashedOps(left: Float, top: Float, width: Float, thicknessPx: Float): List<Op> {
        // Zero inked extent → nothing.
        if (width <= 0f) return emptyList()
        // Rounded pattern thickness, 1px floor (as in dottedOps).
        val t = max(1, Math.round(thicknessPx))
        // Stroke centerline row.
        val midY = snappedMidY(top, thicknessPx, t)
        // Blink DashLengthRatio / DashGapRatio.
        val dash = t * (if (t >= 3) 2f else 3f)
        val gap = t * (if (t >= 3) 1f else 2f)
        // Shared dash-run emitter (also serves thin dotted above).
        return dashRunOps(left, midY, width, thicknessPx, dash, gap, fitGap = true)
    }

    /**
     * Butt-cap dash run — the shared tail of Blink's StrokeIsDashed
     * branch. [fitGap] mirrors Blink: only kDashedStroke refits its gap.
     */
    private fun dashRunOps(
        left: Float,
        midY: Float,
        width: Float,
        strokeHeightPx: Float,
        dash: Float,
        idealGap: Float,
        fitGap: Boolean
    ): List<Op> {
        // A stroke of width h centered on midY covers [midY−h/2, +h/2].
        val bandTop = midY - strokeHeightPx / 2f
        // Blink: "No space for dashes" (L ≤ 2·dash) → nullopt → the
        // stroke paints SOLID. Not a silent loss: it is Blink behavior.
        if (width <= dash * 2f) return listOf(Op.Band(left, bandTop, width, strokeHeightPx))
        // Exactly-two-dashes window: both dash and gap scale down
        // proportionally so dash+gap+dash spans the line exactly.
        val twoDashesWithGap = 2f * dash + idealGap
        if (width <= twoDashesWithGap) {
            // Proportional multiplier (Blink: length / two_dashes_...).
            val m = width / twoDashesWithGap
            // First dash at the start, second flush with the end.
            return listOf(
                Op.Band(left, bandTop, dash * m, strokeHeightPx),
                Op.Band(left + (dash + idealGap) * m, bandTop, dash * m, strokeHeightPx)
            )
        }
        // Fitted (dashed) or fixed (thin dotted) gap.
        val g = if (fitGap) selectBestDashGap(width, dash, idealGap) else idealGap
        // Emit dashes from the line start; the LAST dash clips at the
        // line end exactly like Skia clips a dash interval mid-pattern.
        val ops = mutableListOf<Op>()
        var x = 0f
        while (x < width) {
            // Clip the final partial dash to the remaining extent.
            ops.add(Op.Band(left + x, bandTop, min(dash, width - x), strokeHeightPx))
            x += dash + g
        }
        return ops
    }

    /** Inter's ascent in em: every row above the baseline hangs on it. */
    internal const val ASCENT_EM = 1984f / 2048f

    /** Inter's descent in em. */
    internal const val DESCENT_EM = 494f / 2048f

    // ---- unbreakable-run detection (B-RC7, UAX #14 approximation) ----

    /**
     * True when [text] offers at least one soft-wrap opportunity — the
     * UAX #14 approximation this wave prescribes: whitespace (class BA/
     * SP/BK…), explicit break enablers (soft hyphen U+00AD, ZWSP
     * U+200B), break-AFTER punctuation (hyphen-minus, U+2010 hyphen,
     * en/em dashes — UAX #14 classes HY/BA), or any ideographic char
     * (class ID breaks between any pair — CJK, kana, Hangul, fullwidth
     * forms). 'fooשלוםbaz' (dotted-001) and 'foobarbaz' (dotted-002)
     * contain NONE of these → unbreakable → the run must lay out on one
     * overflowing line like the Chromium ref (which keeps each on ONE
     * line at 92px inside a 390px canvas), instead of the engines'
     * emergency mid-run wrap.
     */
    fun hasSoftWrapOpportunity(text: String): Boolean = text.any { ch ->
        // Whitespace of any flavor (space, tab, newline) EXCEPT NBSP —
        // Kotlin's isWhitespace includes the SPACE_SEPARATOR category,
        // but NBSP FORBIDS breaks (css-text-3 §5.5 / UAX #14 class GL).
        // The Swift twin carves out the same scalar.
        (ch.isWhitespace() && ch != '\u00A0') ||
            // NEL U+0085 (UAX #14 class BK, a MANDATORY break): Java's
            // isWhitespace/isSpaceChar both exclude it (category Cc)
            // while Swift's Unicode White_Space includes it, so carve it
            // IN explicitly to keep the twins identical (skeptic pin).
            ch == '\u0085' ||
            // Soft hyphen / zero-width space: explicit opportunities.
            ch == '\u00AD' || ch == '\u200B' ||
            // Break-after hyphens and dashes (UAX #14 HY/BA).
            ch == '-' || ch == '\u2010' || ch == '\u2013' || ch == '\u2014' ||
            // Ideographic (UAX #14 ID): breaks allowed between any two.
            isIdeographic(ch)
    }

    /** UAX #14 class-ID block approximation (see caller). */
    private fun isIdeographic(ch: Char): Boolean {
        val c = ch.code
        // CJK radicals … unified ideographs (incl. kana + CJK punct).
        return (c in 0x2E80..0x9FFF) ||
            // Hangul syllables.
            (c in 0xAC00..0xD7AF) ||
            // CJK compatibility ideographs.
            (c in 0xF900..0xFAFF) ||
            // Full-width / half-width forms.
            (c in 0xFF00..0xFFEF)
    }
}
