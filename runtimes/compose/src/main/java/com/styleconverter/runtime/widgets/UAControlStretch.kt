package com.styleconverter.runtime.widgets

// Wave 57 (lane L12, U3-stretched-controls) — paint plans for every form
// control that is stretched between its insets, not only buttons.
//
// css-position-3 §4.1 (csswg-drafts issue 6789): an absolutely positioned
// control with both insets on both axes fills the space between them.
// UAButtonStretch found that box for buttons only; the other controls painted
// at their natural size in the corner of the box
// (css-position/position-absolute-semi-replaced-stretch-input and -other).
//
// All numbers were measured on the Chromium reference of those two pages: a
// 144×94 box for the narrow controls, a 344×94 box for the wide ones. Since
// wave 58 the natural size uses the same plans, re-measured on Chromium at one
// and at eight dots per pixel. Twin: UAControlStretch.swift, same numbers.

import com.styleconverter.runtime.widgets.UAWidgetsGeometry as G
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.round

object UAControlStretch {

    /** Half-transparent 1px edge Chromium strokes over tracks and bars. */
    internal const val EDGE = 0x80767676L
    /** The meter's own, lighter edge and its optimum colour at this size. */
    private const val METER_EDGE = 0xFFCBCBCBL
    private const val METER_VALUE = 0xFF107C10L
    /** The resize grip's grey. */
    private const val GRIP = 0xFF666666L
    /** The calendar glyph's grey frame. */
    private const val ICON_EDGE = 0xFF808080L

    /** The controls with a stretched plan. A checkbox, a radio button and a
     *  list box are not in the measured pages and keep their natural size. */
    private val KINDS = setOf(
        G.Kind.BUTTON, G.Kind.TEXTFIELD, G.Kind.COLOR, G.Kind.FILE, G.Kind.RANGE,
        G.Kind.MENULIST, G.Kind.TEXTAREA, G.Kind.PROGRESS, G.Kind.METER,
    )
    fun handles(kind: G.Kind): Boolean = kind in KINDS

    /** The plan of [spec] in a [w]×[h] box, for the kinds [handles] accepts. */
    fun plan(spec: G.Spec, w: Float, h: Float, measure: (String) -> Float): List<UAWidgetOp> {
        val base = UAButtonStretch.labelBaseline(h)              // one centred 15px text line
        return when (spec.kind) {
            G.Kind.TEXTFIELD -> field(w, h) + if (spec.field == G.Field.DATE) date(spec, w, h, base - 1)
                else fieldText(spec, w, base)
            G.Kind.COLOR -> color(w, h)
            G.Kind.FILE -> file(spec, measure)
            G.Kind.RANGE -> range(spec, w, h)
            G.Kind.MENULIST -> menulist(spec, w, h, base)
            G.Kind.TEXTAREA -> textarea(spec, w, h)
            G.Kind.PROGRESS -> progress(spec, w, h)
            G.Kind.METER -> meter(spec, w, h)
            else -> UAButtonStretch.plan(spec, w, h, measure)    // BUTTON: wave 56's plan
        }
    }

    /** White box with a 1px rounded border: text, date, text area, drop-down. */
    private fun field(w: Float, h: Float) = listOf(
        UAWidgetOp.FillRRect(0f, 0f, w, h, G.RADIUS, G.WHITE),
        UAWidgetOp.StrokeRRect(0.5f, 0.5f, w - 1, h - 1, G.RADIUS, G.BORDER),
    )

    /**
     * The value of a text field on [baseline]. A password shows one dot per
     * character instead: the bullet is 0.35em wide and its centre is 4.75px
     * above the baseline. Shared with the natural-size plan.
     *
     * A `::placeholder` brings its own ink and may bring a background (L2 U5),
     * which fills the line inside the padding of the [w] wide field — ref
     * revert-layer-015: x 20..165, y 20..35 in a field at (16, 17).
     */
    fun fieldText(spec: G.Spec, w: Float, baseline: Float): List<UAWidgetOp> {
        if (spec.field != G.Field.PASSWORD) {
            val lineY = baseline - G.LABEL_BASELINE_Y + G.FIELD_LINE_Y // the line box above the baseline
            return listOfNotNull(
                spec.labelBand?.let { UAWidgetOp.FillRect(G.FIELD_PAD_X, lineY, w - 2 * G.FIELD_PAD_X, G.FIELD_LINE_H, it) },
                UAWidgetOp.Label(spec.label, G.FIELD_PAD_X, baseline, G.FONT, false, spec.labelInk),
            )
        }
        val step = 0.35f * G.FONT                                // 4.67px per dot
        return spec.label.indices.map { i ->
            UAWidgetOp.FillCircle(G.FIELD_PAD_X + step * (i + 0.5f), baseline - 4.75f, 1.75f, G.BLACK)
        }
    }

    /** A date field: day / month / year in the monospace face, each part 1px
     *  after the last, and the calendar glyph at the right edge. */
    private fun date(spec: G.Spec, w: Float, h: Float, baseline: Float): List<UAWidgetOp> {
        // HTML §2.3.5.2: a valid date is yyyy-mm-dd; anything else is no value
        // and shows the placeholder letters, as `value="text"` does in the page.
        val m = Regex("(\\d{4,})-(\\d{2})-(\\d{2})").matchEntire(spec.label)?.groupValues
        val parts = listOf(m?.get(3) ?: "dd", "/", m?.get(2) ?: "mm", "/", m?.get(1) ?: "yyyy")
        val ops = mutableListOf<UAWidgetOp>()
        var x = G.FIELD_PAD_X                                    // running left edge of the next part
        for (part in parts) {
            ops += UAWidgetOp.Label(part, x, baseline, G.FONT, true, G.BLACK)
            x += UAControlFontMetrics.monoAdvance(part, G.FONT) + 1
        }
        val top = floor(h / 2)                                   // the glyph's vertical middle
        fun grey(l: Float, t: Float, gw: Float, gh: Float) =
            UAWidgetOp.FillRect(w - l, top + t, gw, gh, ICON_EDGE)
        ops += UAWidgetOp.FillRect(w - 15, top - 5, 9f, 2f, G.BLACK) // the header band
        ops += grey(15f, -6f, 9f, 1f)                            // its top edge
        ops += grey(14f, -7f, 1f, 1f)                            // left ring
        ops += grey(8f, -7f, 1f, 1f)                             // right ring
        ops += grey(16f, -5f, 2f, 9f)                            // left side
        ops += grey(7f, -5f, 2f, 9f)                             // right side
        ops += grey(15f, 3f, 9f, 2f)                             // bottom side
        return ops
    }

    /** Grey frame around the black default colour (no page sets a value). The
     *  swatch keeps its 5px / 6px frame and grows with the box. */
    private fun color(w: Float, h: Float) = listOf(
        UAWidgetOp.FillRRect(0f, 0f, w, h, G.RADIUS, G.CHROME),
        UAWidgetOp.StrokeRRect(0.5f, 0.5f, w - 1, h - 1, G.RADIUS, G.BORDER),
        UAWidgetOp.FillRect(5f, 6f, w - 10, h - 12, G.BORDER),   // the swatch's 1px edge
        UAWidgetOp.FillRect(6f, 7f, w - 12, h - 14, G.BLACK),
    )

    /** A file input does not stretch its parts: the natural button stays in
     *  the top left corner with the status text after it. */
    private fun file(spec: G.Spec, measure: (String) -> Float): List<UAWidgetOp> = G.plan(spec, measure)

    /** The track spans the width and stays 8px high in the vertical middle. */
    private fun range(spec: G.Spec, w: Float, h: Float): List<UAWidgetOp> {
        val y = floor((h - G.TRACK_H) / 2)
        val track = w - 2 * G.TRACK_X
        // The thumb travels between the two track ends and sits on whole pixels.
        val left = G.TRACK_X + (spec.fraction ?: 0.5f) * (track - 2 * G.THUMB_R)
        val cx = floor(left + 0.5f) + G.THUMB_R
        return listOf(
            UAWidgetOp.FillRRect(G.TRACK_X, y, track, G.TRACK_H, G.BAR_R, G.CHROME),
            UAWidgetOp.FillRRect(G.TRACK_X, y, cx - G.TRACK_X, G.TRACK_H, G.BAR_R, spec.accent),
            UAWidgetOp.StrokeRRect(G.TRACK_X + 0.5f, y + 0.5f, track - 1, G.TRACK_H - 1, G.BAR_R, EDGE),
            UAWidgetOp.FillCircle(cx, y + G.TRACK_H / 2, G.THUMB_R, spec.accent),
        )
    }

    /** White slab, centred line, and the arrow: a 2px stroke 8px wide and 4px
     *  high that ends 3px from the right edge, in the vertical middle. */
    private fun menulist(spec: G.Spec, w: Float, h: Float, baseline: Float): List<UAWidgetOp> {
        val mid = floor(h / 2)
        return field(w, h) + listOf(
            UAWidgetOp.Label(spec.label, G.MENU_LABEL_X, baseline, G.FONT, false, G.BLACK),
            UAWidgetOp.Polyline(w - 11, mid - 2, w - 7, mid + 2, w - 3, mid - 2, 2f, G.BLACK),
        )
    }

    /** The text starts in the top left corner, the grip sits bottom right. */
    private fun textarea(spec: G.Spec, w: Float, h: Float) = field(w, h) +
        UAWidgetOp.Label(spec.label, 3f, G.AREA_BASELINE_Y, G.FONT, true, G.BLACK) + grip(w - 1, h - 1)

    /**
     * The `resize` grip in the bottom right corner of a box whose inner edges
     * (inside the border) are [right] and [bottom]: two diagonals of seven and
     * three whole pixels, as Chromium draws them. Also used for a plain box
     * with `resize` (UAResizeGrip).
     */
    fun grip(right: Float, bottom: Float): List<UAWidgetOp> =
        listOf(7, 3).flatMap { n ->
            (0 until n).map { i ->
                UAWidgetOp.FillRect(right - n - 2 + i, bottom - 3 - i, 1f, 1f, GRIP)
            }
        }

    /** A bar half as high as its box, in the vertical middle. */
    private fun progress(spec: G.Spec, w: Float, h: Float): List<UAWidgetOp> {
        val ink = h / 2
        val y = (h - ink) / 2
        val r = ink / 2                                          // fully round ends
        val track = UAWidgetOp.FillRRect(0f, y, w, ink, r, G.CHROME)
        val edge = UAWidgetOp.StrokeRRect(0.5f, y + 0.5f, w - 1, ink - 1, r, EDGE)
        // Without a value the bar is indeterminate and only the track shows.
        val value = spec.fraction?.let { chunk(0f, y, floor(w * it), ink, r, it >= 1f, spec.accent) }.orEmpty()
        return listOf(track) + value + edge
    }

    /** Like progress, with its own edge, a 1px inset value and 20px corners. */
    private fun meter(spec: G.Spec, w: Float, h: Float): List<UAWidgetOp> {
        val ink = h / 2
        val y = floor((h - ink) / 2 + 0.5f)
        val r = min(20f, ink / 2)
        val f = spec.fraction ?: 0f
        return listOf(UAWidgetOp.FillRRect(0f, y, w, ink, r, G.CHROME)) +
            chunk(1f, y + 1, round((w - 2) * f), ink - 2, r - 1, f >= 1f, METER_VALUE) +
            UAWidgetOp.StrokeRRect(0.5f, y + 0.5f, w - 1, ink - 1, r, METER_EDGE)
    }

    /** The value part of a bar: round at the start, square where it ends,
     *  unless it is too short for that or reaches the other end. */
    private fun chunk(x: Float, y: Float, w: Float, h: Float, r: Float, full: Boolean, color: Long): List<UAWidgetOp> =
        when {
            w <= 0f -> emptyList()
            full || w < 2 * r -> listOf(UAWidgetOp.FillRRect(x, y, w, h, min(r, w / 2), color))
            else -> listOf(
                UAWidgetOp.FillRRect(x, y, 2 * r, h, r, color),
                UAWidgetOp.FillRect(x + r, y, w - r, h, color),
            )
        }
}
