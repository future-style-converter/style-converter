package com.styleconverter.runtime.columns

// ── Wave 60 (U12, multicol-order) ────────────────────────────────────────
//
// Columns of boxes that may not be cut (`break-inside: avoid`, the usual cards of a
// "masonry" page). css-multicol-1 §7.1: the content runs down the first column, then
// down the second, and the columns are as low as that allows. The distribution put every
// box in the shortest column instead, which changes the reading order.
//
// Twin: StyleEngine/columns/MulticolWholeBoxes.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

internal object MulticolWholeBoxes {

    /** Do all boxes of the flow refuse to be cut? Only then is a box in one place. */
    fun holds(children: List<IRComponent>): Boolean = children.size > 1 && children.all { child ->
        ValueExtractors.extractKeyword(child.properties.lastOrNull { it.type == "BreakInside" }?.data)
            ?.uppercase()?.replace('-', '_') in setOf("AVOID", "AVOID_COLUMN")
    }

    /** The boxes in order, in columns of the least height that holds them all. */
    fun distribute(heights: List<Int>, columns: Int): List<MultiColumnDistribution.Slot> {
        // The least height is the sum of some run of neighbours.
        val sums = sortedSetOf<Int>()
        for (i in heights.indices) { var sum = 0; for (h in heights.drop(i)) { sum += h; sums += sum } }
        return sums.firstNotNullOfOrNull { fill(heights, maxOf(1, columns), it) }
            ?: heights.map { MultiColumnDistribution.Slot(columnIndex = 0, yOffsetPx = 0) }
    }

    private fun fill(heights: List<Int>, columns: Int, limit: Int): List<MultiColumnDistribution.Slot>? {
        var column = 0
        var y = 0
        return heights.map { h ->
            if (y > 0 && y + h > limit) { column += 1; y = 0 }
            if (column >= columns || h > limit) return null
            MultiColumnDistribution.Slot(columnIndex = column, yOffsetPx = y).also { y += h }
        }
    }
}
