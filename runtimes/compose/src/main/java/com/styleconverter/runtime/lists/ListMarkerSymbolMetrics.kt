package com.styleconverter.runtime.lists

// Wave 56 (lane L4, U5) — the geometry of a `disc` / `circle` / `square` marker, from
// the font ascent. BYTE-PARALLEL TWIN of ListMarkerSymbolMetrics.swift.
//
// css-counter-styles-3 §6.3 leaves the symbols' size and spacing to the UA. The
// reference pictures are Chromium's, whose integer arithmetic is reproduced here
// (third_party/blink/renderer/core/layout/list/list_marker.cc):
//
//     offset = ascent * 2 / 3            side = (offset + 1) / 2
//     top    = 3 * (ascent - offset) / 2 (from the font box's top)
//     inside : advance = -1 + (side + 2) + 1em    ink starts at the content edge
//     outside: ink starts offset + 7 before the content edge
//
// Checked against the reference PNGs, not only the source: css-lists/change-list-
// style-type-001 (16px: 5x5 ink at x56, 9px below the line top, text 22px after the
// origin; outside ink at -17) and css-pseudo/first-letter-exclude-block-child-marker
// (12px: 4x4 ink, 6px below the line top).

import kotlin.math.roundToInt

/** Symbol-marker geometry at one font size. All values are CSS px. */
data class ListMarkerSymbolMetrics(
    /** The resolved font size (1em). */
    val fontSize: Float,
    /** The font ascent, rounded to a whole px as Chromium's font metrics are. */
    val ascent: Int,
    /** The font descent, rounded the same way. */
    val descent: Int
) {
    /** Two thirds of the ascent, truncated: the unit every other value builds on. */
    private val offset: Int get() = ascent * 2 / 3

    /** Width and height of the painted shape. */
    val side: Int get() = (offset + 1) / 2

    /** The shape's top edge, measured from the top of the font box. */
    val top: Int get() = 3 * (ascent - offset) / 2

    /** The shape's top edge inside a line box of [boxHeight], whose half-leading is
     *  split evenly around the font box; never above the box's own top. */
    fun topIn(boxHeight: Float): Float =
        ((boxHeight - (ascent + descent)) / 2f + top).coerceAtLeast(0f)

    /**
     * Width of the marker box the row lays out, ink at its start edge. The caller adds
     * [ListMarkerRow.gapDp] after the box, so that gap is taken out here.
     */
    fun boxWidth(hangsOutside: Boolean): Float =
        (if (hangsOutside) (offset + OUTSIDE_PADDING).toFloat() else side + 1 + fontSize) -
            ListMarkerRow.gapDp.value

    companion object {
        /** Chromium's `kCMarkerPaddingPx`: the space between an outside symbol's
         *  ascent-sized slot and the item. */
        const val OUTSIDE_PADDING: Int = 7

        /** Inter's ascent and descent per em (hhea 1984 and 494 over 2048 units). The
         *  marker paints in the document face, and this call site has no metrics. */
        const val ASCENT_EM: Float = 1984f / 2048f
        const val DESCENT_EM: Float = 494f / 2048f

        /** The metrics at [fontSize] CSS px. */
        fun of(fontSize: Float): ListMarkerSymbolMetrics = ListMarkerSymbolMetrics(
            fontSize = fontSize,
            ascent = (fontSize * ASCENT_EM).roundToInt(),
            descent = (fontSize * DESCENT_EM).roundToInt()
        )
    }
}
