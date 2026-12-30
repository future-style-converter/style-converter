package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * Wave 61 — `width`, `min-width`, `max-width`, `height` and `min-height` of a table, for the columns and rows of
 * TableSpanLayout (css-tables-3 §3.9.1: the columns share the used width of the table, its limits applied; §3.10 for the rows).
 *
 * The table's own modifier has put the limits into the constraints, without the table's edges. They count here only
 * where the table declares them: a parent stretches a box with the same constraints. Twin: the widths of
 * TableColumnPlan.swift and TableTrackSizes.innerHeight.
 */
data class TableOwnLimits(val minWidth: Boolean = false, val maxWidth: Boolean = false, val height: Boolean = false) {

    /** The used width inside the edges, px of the screen: [declared] in the limits, or what [columns] with their gaps lack. */
    fun width(declared: Double?, columns: Double, least: Int, most: Int): Double? {
        var used = declared
        if (maxWidth && used != null) used = minOf(used, most.toDouble())
        if (minWidth && (used ?: columns) < least) used = least.toDouble()
        return used
    }

    /** [heights] with the rest of [least], the least height of the grid: for the rows without a [floors] of their own first. */
    fun rows(heights: List<Double>, floors: List<Double>, gap: Double, least: Int): List<Double> {
        val lack = least - heights.sum() - gap * (heights.size + 1)
        if (!height || lack <= 0) return heights
        val open = heights.indices.filter { floors[it] == 0.0 }.ifEmpty { heights.indices.toList() }
        val sum = open.sumOf { heights[it] }
        return heights.mapIndexed { r, h -> if (r !in open) h else h + if (sum > 0) lack * h / sum else lack / open.size }
    }

    companion object {
        private fun has(table: IRComponent, vararg types: String) = table.properties.any { it.type in types }

        fun of(table: IRComponent) = TableOwnLimits(has(table, "MinWidth", "MinInlineSize"), has(table, "MaxWidth", "MaxInlineSize"),
            has(table, "Height", "BlockSize", "MinHeight", "MinBlockSize"))

        /** The declared `width` without the table's edges, px; the edges of a [resolved] table belong to its cells. */
        fun innerWidth(table: IRComponent, resolved: Boolean): Double? {
            fun last(type: String) = table.properties.lastOrNull { it.type == type }
            fun px(type: String) = ValueExtractors.extractDp(last(type)?.data)?.value?.toDouble()
            val width = px("Width") ?: return null
            if (resolved || ValueExtractors.extractKeyword(last("BoxSizing")?.data)?.uppercase()?.replace('-', '_') != "BORDER_BOX") return width
            return maxOf(0.0, width - listOf("Left", "Right").sumOf { side ->
                val drawn = last("Border${side}Style")?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() } !in setOf(null, "NONE", "HIDDEN")
                (px("Padding$side") ?: 0.0) + if (drawn) px("Border${side}Width") ?: 0.0 else 0.0
            })
        }
    }
}
