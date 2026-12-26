package com.styleconverter.runtime.layout

// Wave 59 (lane L9) — at which edge of its containing block a lone float stands
// (CSS 2.1 §9.5.1 rule 1). `left` and `right` are physical; `inline-start` and
// `inline-end` follow the direction (css-logical-1 §2.1).
//
// Compose's Start and End turn with the layout direction, so the old wrapper put a
// right float of a right-to-left block at the left, and a left float, which had no
// wrapper, at the right. Twin of the iOS FloatSide.swift.

import androidx.compose.ui.Alignment
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

internal object FloatSide {
    /**
     * The alignment inside a box as wide as the containing block, or null: the box is no
     * float (an absolute box never is, CSS 2.1 §9.7), or block flow puts it there anyway.
     * Reads the wire through FloatExtractor.
     */
    fun alignment(properties: List<IRProperty>, rtl: Boolean): Alignment? {
        val position = properties.lastOrNull { it.type == "Position" }?.let { ValueExtractors.extractKeyword(it.data) }
        if (position == "ABSOLUTE" || position == "FIXED") return null
        return when (FloatExtractor.extractFloatConfig(properties.map { it.type to it.data }).float) {
            FloatValue.INLINE_END -> Alignment.TopEnd
            FloatValue.RIGHT -> if (rtl) null else Alignment.TopEnd     // rtl: the start edge, where blocks stand
            FloatValue.LEFT -> if (rtl) Alignment.TopEnd else null
            else -> null
        }
    }
}
