package com.styleconverter.runtime.sizing

// Wave 58 (lane L2, U7) — `auto` inside `calc-size(auto, …)` beside a ratio.
//
// css-sizing-4 §4.1: with an aspect ratio and a definite other axis, the
// automatic size IS the size the ratio gives. `calc-size(auto, size + 50px)`
// took the size of the (empty) content instead and came out 50 px wide
// (css-values/calc-size/calc-size-aspect-ratio-001).

import com.styleconverter.runtime.core.types.LengthValue

internal object RatioCalcSize {

    /**
     * The length that `auto` means on one axis when the ratio gives it: from
     * [other], the px length of the other axis; null when the ratio does not
     * decide. [horizontal]: is the calc-size on the width?
     */
    fun transferred(other: LengthValue?, ratio: Double, horizontal: Boolean): Double? {
        val px = (other as? LengthValue.Exact)?.px ?: return null
        if (ratio <= 0.0) return null
        return if (horizontal) px * ratio else px / ratio
    }
}
