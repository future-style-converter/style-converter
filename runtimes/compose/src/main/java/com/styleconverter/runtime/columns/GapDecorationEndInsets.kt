package com.styleconverter.runtime.columns

// css-gaps-1 `*-rule-inset`, per segment END. An end is a CAP (it stops at the container's edge)
// or a JUNCTION (it stops at a crossing gap); each of the four has its own longhand, and a
// percentage counts from the crossing gap at that end (0 at a cap). Twin of the SwiftUI
// GapDecorationEndInsets.swift.

/** One `<length-percentage>` inset: [px] plus [percent] of the crossing gap. */
data class GapRuleInset(val px: Float = 0f, val percent: Float = 0f) {
    fun resolve(crossingGapPx: Float): Float = px + percent / 100f * crossingGapPx
}

/** The four longhands; null means the `*-rule-inset` shorthand value applies. */
data class GapRuleEndInsets(
    val capStart: GapRuleInset? = null,
    val capEnd: GapRuleInset? = null,
    val junctionStart: GapRuleInset? = null,
    val junctionEnd: GapRuleInset? = null,
) {
    /** The same insets in real pixels (percentages are already relative). */
    fun scaled(s: Float): GapRuleEndInsets {
        fun GapRuleInset.by() = copy(px = px * s)
        return GapRuleEndInsets(capStart?.by(), capEnd?.by(), junctionStart?.by(), junctionEnd?.by())
    }

    /** One longhand applied; [end] is the wire suffix (`CapStart` …). */
    fun with(end: String, value: GapRuleInset): GapRuleEndInsets = when (end) {
        "CapStart" -> copy(capStart = value)
        "CapEnd" -> copy(capEnd = value)
        "JunctionStart" -> copy(junctionStart = value)
        "JunctionEnd" -> copy(junctionEnd = value)
        else -> this
    }

    companion object {
        /** `ColumnRuleInsetCapStart` and its seven siblings. */
        val WIRE_TYPES: List<String> = listOf("Column", "Row").flatMap { axis ->
            listOf("CapStart", "CapEnd", "JunctionStart", "JunctionEnd").map { "${axis}RuleInset$it" }
        }

        /** A shorthand with a percentage: every end is that percentage. */
        fun all(value: GapRuleInset) = GapRuleEndInsets(value, value, value, value)
    }
}

/**
 * [piece] shortened (or, negative, lengthened) at both ends by [spec]'s insets.
 * [startGap] / [endGap] are the crossing gap widths at a junction, null at a cap.
 */
internal fun GapRuleSpec.insetPiece(piece: GapInterval, startGap: Float?, endGap: Float?): GapInterval? {
    val start = (if (startGap == null) ends.capStart else ends.junctionStart)?.resolve(startGap ?: 0f) ?: insetPx
    val end = (if (endGap == null) ends.capEnd else ends.junctionEnd)?.resolve(endGap ?: 0f) ?: insetPx
    val adjusted = GapInterval(piece.start + start, piece.end - end)
    return if (adjusted.isEmpty) null else adjusted
}
