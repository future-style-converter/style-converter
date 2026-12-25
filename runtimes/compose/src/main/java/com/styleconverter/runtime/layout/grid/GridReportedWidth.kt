package com.styleconverter.runtime.layout.grid

// Wave 56 (lane L16, U1) — the width a placed grid REPORTS to Compose.
//
// The defect: a block-level grid with `width: auto` arrives with a minimum
// width equal to its container (CSS 2.1 §10.3.3 fills), but the grid only
// reported the width of its own tracks. Compose centres any layout that
// reports less than its minimum constraint, so the whole grid slid to the
// middle of its box (css-writing-modes/img-intrinsic-size-contribution-001
// and -002: a 202-px track centred in 356 px, where Chrome keeps it at x = 0).
//
// Pure integer arithmetic on purpose: it is unit-tested on the plain JVM.
internal object GridReportedWidth {

    /**
     * The width the grid box reports, in px.
     *
     * @param definiteWidth the grid declared a width (or fills by contract)
     * @param minWidth      the incoming minimum constraint
     * @param maxWidth      the incoming maximum, or null when unbounded
     * @param footprint     the tracks plus the gaps between them
     */
    fun px(definiteWidth: Boolean, minWidth: Int, maxWidth: Int?, footprint: Int): Int {
        val wanted = when {
            // A definite grid is exactly as wide as the box it was given.
            definiteWidth && maxWidth != null -> maxWidth
            // An indefinite one hugs its tracks, but never past the maximum.
            maxWidth != null -> footprint.coerceAtMost(maxWidth)
            // No maximum at all: the tracks are the only size there is.
            else -> footprint
        }
        // Never below the minimum: the grid box IS that wide, and its tracks
        // are then packed inside it by justify-content (css-align-3 §5.1)
        // instead of being centred by Compose behind the grid's back.
        return wanted.coerceAtLeast(minWidth)
    }
}
