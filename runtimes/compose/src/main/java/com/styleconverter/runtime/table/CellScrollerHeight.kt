package com.styleconverter.runtime.table

// Wave 57 (lane L10, U5) — a percentage-height SCROLL CONTAINER in a table cell
// whose own height is auto.
//
// css-tables-3 §3.10 lays a cell out twice. While the row height is being found
// such a scroller counts as 0 high (it can scroll, so it asks for no room), with
// its min-height as the floor; the percentage is then taken of the finished
// cell. In a cell of nothing else both passes give the same number: the
// min-height. The runtimes have one pass, where a percentage of an auto height
// is `auto`, so the box took its content's height instead
// (css-tables/height-distribution/percentage-sizing-of-table-cell-007 painted a
// 100x200 green box where Chrome shows 100x100).
//
// The settled height is written onto the box. A cell WITH a height settles the
// percentage elsewhere (percentage-sizing-of-table-cell-children-003 … -006 are
// right today) and a box that does not scroll keeps its content height, so both
// stay as they are. Capture-gated by the caller. Twin of CellScrollerHeight.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object CellScrollerHeight {

    /** Any of these on the cell can make its height definite: not this unit's case. */
    private val CELL_HEIGHTS = setOf("Height", "BlockSize", "MinHeight", "MinBlockSize")

    /** `overflow` values that make a box a scroll container (css-overflow-3 §3.1). */
    private val SCROLLS = setOf("SCROLL", "AUTO", "HIDDEN")

    /** The value of [type] on [c] (last one wins, as in the cascade). */
    private fun value(c: IRComponent, type: String): JsonElement? =
        c.properties.lastOrNull { it.type == type }?.data

    /** An enum value in the wire's upper-case, underscore spelling. */
    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(value(c, type))?.uppercase()?.replace('-', '_')

    /** Is [c] a scroll container on the block axis? */
    private fun scrolls(c: IRComponent): Boolean = keyword(c, "OverflowY") in SCROLLS

    /** The px height of [c] inside an auto-height cell, or null when the rule does not hold. */
    fun settledPx(c: IRComponent): Double? {
        if (!scrolls(c)) return null                                    // §3.10: scroll containers only
        // `Relative` is every unresolved unit; the percent is the one that needs a basis here.
        val height = extractLength(value(c, "Height")) as? LengthValue.Relative ?: return null
        if (height.unit != LengthUnit.PERCENT) return null
        val floor = value(c, "MinHeight") ?: return 0.0                 // no floor: nothing holds the box open
        return ValueExtractors.extractDp(floor)?.value?.toDouble()      // % or em floor: not modelled → null
    }

    /** [cell] with the settled height on its only in-flow child, or the same instance. */
    fun resolve(cell: IRComponent): IRComponent {
        val kids = cell.children ?: return cell
        if (TableBoxTree.roleOf(cell, useUaTagDefaults = true) != TableBoxTree.Role.CELL) return cell
        if (cell.properties.any { it.type in CELL_HEIGHTS }) return cell
        // Company in the cell makes it taller than the floor, and the second pass then differs.
        if (kids.size != 1 || !cell._text.isNullOrBlank()) return cell
        if (keyword(kids[0], "Position") in setOf("ABSOLUTE", "FIXED")) return cell
        val px = settledPx(kids[0]) ?: return cell
        val height = IRProperty("Height", buildJsonObject { put("type", "length"); put("px", px) })
        return cell.copy(children = listOf(kids[0].copy(
            properties = kids[0].properties.map { if (it.type == "Height") height else it })))
    }
}
