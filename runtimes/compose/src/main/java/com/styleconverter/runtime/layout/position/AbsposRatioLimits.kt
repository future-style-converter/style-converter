package com.styleconverter.runtime.layout.position

// The min/max sizes of a box that is stretched between two insets AND has an
// aspect-ratio (css-sizing-4 §4.4, "transferred" size limits). A limit on one
// axis also limits the other one, through the ratio.
//
// Before this file `AbsposInsetStretch.resolve` knew no limits: it stretched
// css-sizing/aspect-ratio/abspos-021 (`inset: 0; max-height: 100px;
// aspect-ratio: 1/1` in a 200 px wide parent) to 200 wide, derived 200 tall,
// and the sizing step cut only the height — a 200×100 bar for a 100×100 square.
//
// Pure math, mirrored by StyleEngine/layout/position/AbsposRatioLimits.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength

/** The four px limits of one box; null = no limit this rule can honestly read. */
data class AbsposRatioLimits(
    val minW: Double? = null, val maxW: Double? = null,
    val minH: Double? = null, val maxH: Double? = null,
) {
    /**
     * Limit a stretched WIDTH before the height is derived from it.
     * [ratio] is width / height, so a height limit becomes `limit × ratio`.
     */
    fun limitWidth(stretched: Double, ratio: Double): Double =
        limit(stretched, minW, maxW, minH?.times(ratio), maxH?.times(ratio))

    /** Limit a stretched HEIGHT before the width is derived from it. */
    fun limitHeight(stretched: Double, ratio: Double): Double =
        limit(stretched, minH, maxH, minW?.div(ratio), maxW?.div(ratio))

    /**
     * The order of the four steps is the cascade of limits in the spec: the
     * transferred limits act on the automatic size first, and the axis's OWN
     * limits come after them, so `min-width` still beats a carried max. Within
     * each pair the minimum is applied last (CSS 2.1 §10.4: min beats max).
     */
    private fun limit(size: Double, min: Double?, max: Double?, carriedMin: Double?, carriedMax: Double?): Double {
        var out = size
        if (carriedMax != null) out = minOf(out, carriedMax)
        if (carriedMin != null) out = maxOf(out, carriedMin)
        if (max != null) out = minOf(out, max)
        if (min != null) out = maxOf(out, min)
        return out
    }

    companion object {
        /** No limit at all: every step above is then the identity. */
        val NONE = AbsposRatioLimits()

        /**
         * Read the limits off the wire. Only exact px counts — a percentage,
         * `none` or an intrinsic keyword stays null and the box keeps the size
         * it had before this rule (the same honesty the insets are read with).
         */
        fun read(properties: List<IRProperty>): AbsposRatioLimits {
            fun px(vararg types: String): Double? = types.firstNotNullOfOrNull { type ->
                properties.lastOrNull { it.type == type }?.data?.let { (extractLength(it) as? LengthValue.Exact)?.px }
            }
            return AbsposRatioLimits(
                minW = px("MinWidth", "MinInlineSize"), maxW = px("MaxWidth", "MaxInlineSize"),
                minH = px("MinHeight", "MinBlockSize"), maxH = px("MaxHeight", "MaxBlockSize"),
            )
        }
    }
}
