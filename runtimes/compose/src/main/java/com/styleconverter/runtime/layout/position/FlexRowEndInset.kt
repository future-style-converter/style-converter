package com.styleconverter.runtime.layout.position

// Wave 56 (lane L10, U3) — `right` on an absolutely positioned child of a
// flex ROW whose width is declared.
//
// PositionConfig turns a lone `right: r` into an offset of −r and relies on
// the mount to put the box's end edge on the containing block's end edge
// first (EndInsetAnchor, rule A1). The flex Row mount never did, because it
// had no containing-block extent to hand over (rule A4), so the box kept its
// START anchor: css-images/gradient/gradient-powerless-hue-* (`right: -10px;
// transform: translateX(100%)` labels) painted each label 10 px inside the
// box's left edge instead of beside its right one.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

object FlexRowEndInset {

    /** Breadcrumb: an end-anchored box the gate below leaves at the start. */
    const val UNANCHORED_BREADCRUMB = "Right[flex-row-start-anchored]"

    /**
     * The containing block's end edge in px from the row's content start, or
     * null to keep the start anchor.
     *
     * Honoured only where that distance is exactly known: the child is the
     * row's only one (otherwise Row starts it after its siblings), the row
     * is LTR, justify-content does not place it, and the row declares a
     * width and no inline padding (the containing block is the PADDING box,
     * css-position-3 §2.1, and a `border-box` width would include both).
     */
    fun endEdgePx(
        containerProperties: List<IRProperty>,
        childProperties: List<IRProperty>,
        contentWidthPx: Double?,
        onlyChild: Boolean,
        ltr: Boolean,
        justifyPlaces: Boolean,
    ): Float? {
        // anchorGate, not the raw config: it withdraws the anchor when a
        // `left` is declared in a form only the live style chain can read.
        val config = PositionedAncestorAnchor.anchorGate(childProperties.map { it.type to it.data })
        // Start-anchored, over-constrained or inset-free (A2/A3).
        if (!config.anchorsFromEndX) return null
        val known = contentWidthPx != null && onlyChild && ltr && !justifyPlaces &&
            containerProperties.none { p ->
                p.type in INLINE_PADDING ||
                    (p.type == "BoxSizing" &&
                        ValueExtractors.extractKeyword(p.data)?.uppercase()?.replace('-', '_') == "BORDER_BOX")
            }
        if (!known) {
            // Not silent: the box stays where it was before this wave.
            PropertyTracker.markUnhandled(UNANCHORED_BREADCRUMB)
            return null
        }
        return EndInsetAnchor.endEdge(true, androidx.compose.ui.unit.Dp(contentWidthPx!!.toFloat()))?.value
    }

    /** Physical and logical inline paddings (LTR horizontal-tb). */
    private val INLINE_PADDING = setOf(
        "PaddingLeft", "PaddingRight", "PaddingInlineStart", "PaddingInlineEnd",
    )
}
