package com.styleconverter.runtime.columns

// css-gap-decorations-1 §6 — painting the segments GapDecorationSegments
// produced (wave 24, lane GAPS-A).
//
// Stroke semantics are BORROWED, not re-invented: css-gap-decorations-1
// defines `*-rule-style` as the `<line-style>` grammar of
// css-backgrounds-3, i.e. exactly what BorderSideApplier already renders.
// The double/dotted geometry below mirrors that file line for line (and
// reuses its pinned dot-count function) so a gap rule and a border of the
// same width and style put pixels in the same places.
//
// A segment's orientation follows its family and never varies:
// GapAxis.COLUMN segments are VERTICAL bars (thickness = rect width),
// GapAxis.ROW segments are HORIZONTAL bars (thickness = rect height).
// GapDecorationSegments guarantees that for both flex-direction axes.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.borders.sides.BorderSideApplier

/** Paints gap-decoration segments into a [DrawScope]. */
object GapDecorationPainter {

    /**
     * Paint every segment, in the order given (paint order is already
     * resolved by `rule-overlap` upstream — last wins on a crossing).
     */
    fun paint(scope: DrawScope, segments: List<GapSegment>, config: GapDecorationConfig) {
        for (segment in segments) {
            val spec = config.specFor(segment.axis)
            // `currentColor` is the CSS initial for *-rule-color. This
            // runtime resolves inherited colour in a different extractor,
            // so an absent colour degrades to black — reported, never
            // silently skipped, because the rule must still occupy space.
            val color = spec.color ?: run {
                PropertyTracker.markUnhandled("GapRuleColor:currentColor"); Color.Black
            }
            paintOne(scope, segment, spec.style, color)
        }
    }

    /** Dispatch one segment on its `<line-style>`. */
    private fun paintOne(
        scope: DrawScope,
        segment: GapSegment,
        style: ColumnRuleStyle,
        color: Color
    ) {
        // Wave 52 (lane L10, 7(a′)): whole-pixel edges first (see snapped).
        val r = snapped(segment.rect)
        val vertical = segment.axis == GapAxis.COLUMN
        // Thickness runs across the bar, length along it.
        val thickness = if (vertical) r.width else r.height
        val length = if (vertical) r.height else r.width
        if (thickness <= 0f || length <= 0f) return
        when (style) {
            // Solid fills the whole band — WPT flex-gap-decorations-003
            // draws its 10px rules as plain 10px-wide boxes.
            ColumnRuleStyle.SOLID -> fill(scope, r, color)
            // WPT 004: `double`. Two outer thirds of the band, hollow
            // middle third — the ref renders it as `border-left: 10px
            // double`, i.e. Chromium's own border painter.
            ColumnRuleStyle.DOUBLE -> double(scope, r, color, vertical, thickness)
            // WPT 005: `dotted` — circles of diameter = the rule width.
            ColumnRuleStyle.DOTTED -> dotted(scope, r, color, vertical, thickness, length)
            // Not pinned by any css-gaps ref in this section, but part of
            // the same <line-style> grammar: dashes at the border rhythm.
            ColumnRuleStyle.DASHED -> dashed(scope, r, color, vertical, thickness, length)
            // none/hidden never reach here (GapRuleSpec.paints gates them).
            ColumnRuleStyle.NONE, ColumnRuleStyle.HIDDEN -> Unit
            // 3D styles (wave 58, L28): css-gaps-1 "column-row-rule-style": `inset`
            // paints as `ridge` and `outset` as `groove`, both in two half bands.
            ColumnRuleStyle.GROOVE, ColumnRuleStyle.OUTSET, ColumnRuleStyle.RIDGE, ColumnRuleStyle.INSET ->
                carvedBands(r, color, vertical, thickness, style).forEach { (band, shade) -> fill(scope, band, shade) }
        }
    }

    /**
     * Wave 52 (lane L10, queue 7(a′)) — snap a rule rect to whole pixels the
     * way Chromium's `PixelSnappedIntRect` snaps a LayoutRect: each EDGE
     * rounds half-up (floor(v + 0.5)), so the width is round(x + w) −
     * round(x). The cross bands used to be drawn at `Offset(r.left, r.top)`
     * unsnapped — flex-gap-decorations-045's gold rows came out as 4 solid
     * + 2 half-covered rows where the ref paints 5 crisp ones. Integral
     * rects come back unchanged; half-pixel-centred rules ((gap − width)/2
     * not whole: 024/029/030/034–037/050) move ≤ 0.5 px. Twin of the
     * SwiftUI `GapDecorationsPainter.snapped`, pinned with the same table.
     */
    internal fun snapped(r: GapRect): GapRect {
        // Half-up rounding of one coordinate (Math.round's rule, spelled out
        // so the Swift twin can mirror it exactly).
        fun snap(v: Float): Float = kotlin.math.floor(v + 0.5f)
        // Degenerate rects carry no ink; paintOne drops them unchanged.
        if (r.right <= r.left || r.bottom <= r.top) return r
        return GapRect(snap(r.left), snap(r.top), snap(r.right), snap(r.bottom))
    }

    /** Fill a whole segment rectangle. */
    private fun fill(scope: DrawScope, r: GapRect, color: Color) {
        scope.drawRect(color, Offset(r.left, r.top), Size(r.width, r.height))
    }

    /**
     * `groove` / `ridge`: the bands a top border (row rule) or a left border
     * (column rule) of that style has, so 017 and 018 show a light and a dark
     * half instead of one flat bar. Too thin for two halves: one flat bar.
     */
    internal fun carvedBands(
        r: GapRect, color: Color, vertical: Boolean, thickness: Float, style: ColumnRuleStyle
    ): List<Pair<GapRect, Color>> {
        if (thickness < 2f) return listOf(r to color)
        val groove = style == ColumnRuleStyle.GROOVE || style == ColumnRuleStyle.OUTSET
        val side = if (vertical) BorderSideApplier.Side.START else BorderSideApplier.Side.TOP
        val (first, second) = BorderSideApplier.grooveRidgeBandShades(color, side, groove)
        val half = kotlin.math.ceil(thickness / 2f)
        return if (vertical) listOf(
            GapRect(r.left, r.top, r.left + half, r.bottom) to first,
            GapRect(r.left + half, r.top, r.right, r.bottom) to second)
        else listOf(
            GapRect(r.left, r.top, r.right, r.top + half) to first,
            GapRect(r.left, r.top + half, r.right, r.bottom) to second)
    }

    /**
     * `double`: two bands of one third the thickness at the two outer
     * edges. Degrades to solid below 3px for the same reason
     * BorderSideApplier.drawDouble does — the middle gap would be
     * sub-pixel and read as a fuzzy smear.
     */
    private fun double(
        scope: DrawScope,
        r: GapRect,
        color: Color,
        vertical: Boolean,
        thickness: Float
    ) {
        if (thickness < 3f) { fill(scope, r, color); return }
        val band = thickness / 3f
        if (vertical) {
            scope.drawRect(color, Offset(r.left, r.top), Size(band, r.height))
            scope.drawRect(color, Offset(r.right - band, r.top), Size(band, r.height))
        } else {
            scope.drawRect(color, Offset(r.left, r.top), Size(r.width, band))
            scope.drawRect(color, Offset(r.left, r.bottom - band), Size(r.width, band))
        }
    }

    /**
     * `dotted`: circles of diameter = [thickness], first and last flush
     * with the segment ends, count from the pinned Chromium fit in
     * BorderSideApplier.dottedDotCount (half-UP rounding — see its doc).
     */
    private fun dotted(
        scope: DrawScope,
        r: GapRect,
        color: Color,
        vertical: Boolean,
        thickness: Float,
        length: Float
    ) {
        val radius = thickness / 2f
        val count = BorderSideApplier.dottedDotCount(length, thickness)
        if (count <= 0) return
        // Centre line of the bar; dots march along it.
        val axisFixed = if (vertical) r.left + radius else r.top + radius
        val axisStart = if (vertical) r.top else r.left
        if (count == 1) {
            val mid = axisStart + length / 2f
            scope.drawCircle(color, radius, center(vertical, axisFixed, mid)); return
        }
        val step = (length - thickness) / (count - 1).toFloat()
        for (i in 0 until count) {
            val d = axisStart + radius + step * i
            scope.drawCircle(color, radius, center(vertical, axisFixed, d))
        }
    }

    /**
     * `dashed`: alternating filled runs at the border rhythm (dash and
     * gap both ≈ 2× the thickness, an integer count fitted to the
     * segment so it starts and ends on a full dash — the same fitting
     * BorderSideApplier applies per edge).
     */
    private fun dashed(
        scope: DrawScope,
        r: GapRect,
        color: Color,
        vertical: Boolean,
        thickness: Float,
        length: Float
    ) {
        // n dashes leave n-1 equal gaps, so the segment holds (2n-1) units
        // of one dash length d: length = (2n-1)·d. Pick n from the nominal
        // 2×thickness rhythm, then solve d exactly so the last dash ends
        // flush with the segment (no half dash at the far end).
        val nominal = thickness * 2f
        val n = kotlin.math.max(1, kotlin.math.round((length / nominal + 1f) / 2f).toInt())
        val d = length / (2 * n - 1).toFloat()
        val axisStart = if (vertical) r.top else r.left
        for (i in 0 until n) {
            val start = axisStart + 2f * d * i
            if (vertical) scope.drawRect(color, Offset(r.left, start), Size(thickness, d))
            else scope.drawRect(color, Offset(start, r.top), Size(d, thickness))
        }
    }

    /** Build a dot centre from the fixed cross coordinate and the along-axis one. */
    private fun center(vertical: Boolean, fixed: Float, along: Float): Offset =
        if (vertical) Offset(fixed, along) else Offset(along, fixed)
}
