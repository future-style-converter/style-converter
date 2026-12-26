package com.styleconverter.runtime.borders.sides

/**
 * The `dashed` rhythm Chrome paints for a border side or an outline side
 * (css-backgrounds-3 §3.2 leaves it to the browser; Chrome draws the reference
 * pictures). Blink `StrokeData::SetupPaintDashPathEffect` + `SelectBestDashGap`,
 * measured again on Chrome 155 at 1, 2, 3, 4, 5, 6, 8 and 10 px and lengths of
 * 40 to 300 px (borders and outlines draw the same runs).
 *
 * Twin: `StyleEngine/borders/sides/BlinkDashRhythm.swift`.
 */
object BlinkDashRhythm {

    /**
     * Nominal `[dash, gap]` for a line [width] wide: 3w and 2w under 3 px,
     * 2w and w from 3 px. The threshold is one of the USED width, so a CSS
     * [zoom] magnifying the drawing counts (2 px under zoom 5 is 10 px).
     */
    fun nominal(width: Float, zoom: Float = 1f): FloatArray =
        if (width * zoom >= 3f) floatArrayOf(width * 2, width)
        else floatArrayOf(width * 3, width * 2)

    /**
     * `[dash, gap]` for a side [len] long, so it starts AND ends on a dash:
     * the dash keeps its length and only the gap stretches. A side of two
     * dashes or less is solid; one with room for no nominal gap between two
     * dashes shrinks the pair together.
     */
    fun fitted(len: Float, width: Float, zoom: Float = 1f): FloatArray {
        val (dash, gap) = nominal(width, zoom).let { it[0] to it[1] }
        // Nothing to fit against: the caller never sees NaN intervals.
        if (len <= 0f) return floatArrayOf(dash, gap)
        if (len <= dash * 2) return floatArrayOf(len, 0f)
        if (len <= dash * 2 + gap) {
            val scale = len / (dash * 2 + gap)
            return floatArrayOf(dash * scale, gap * scale)
        }
        // Open line: n dashes and n-1 gaps. Try the count below and above.
        val fewer = kotlin.math.floor((len + gap) / (dash + gap))
        val wide = (len - fewer * dash) / (fewer - 1)
        val narrow = (len - (fewer + 1) * dash) / fewer
        val takeWide = narrow <= 0f || kotlin.math.abs(wide - gap) < kotlin.math.abs(narrow - gap)
        return floatArrayOf(dash, if (takeWide) wide else narrow)
    }

    /**
     * `[dash, gap]` for a CLOSED line [len] long (a rounded border drawn in one
     * stroke): the dash keeps its length and the gap is set so whole periods
     * fill the line (Blink `SelectBestDashGap`, closed path). A line too short
     * for one period keeps the nominal pair. Twin: `ClosedDashFit.swift`.
     */
    fun closed(len: Float, width: Float, zoom: Float = 1f): FloatArray {
        val (dash, gap) = nominal(width, zoom).let { it[0] to it[1] }
        val fewer = kotlin.math.floor(len / (dash + gap))
        if (!len.isFinite() || fewer < 1f) return floatArrayOf(dash, gap)
        val wide = len / fewer - dash
        val narrow = len / (fewer + 1) - dash
        // Whichever gap is nearer to the nominal one; a gap must stay a gap.
        val takeWide = narrow <= 0f || kotlin.math.abs(wide - gap) < kotlin.math.abs(narrow - gap)
        return floatArrayOf(dash, if (takeWide) wide else narrow)
    }
}
