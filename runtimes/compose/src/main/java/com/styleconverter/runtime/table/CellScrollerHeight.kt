package com.styleconverter.runtime.table

// Wave 57 (lane L10, U5) — a percentage-height SCROLL CONTAINER in a table cell
// whose own height is auto.
//
// css-tables-3 §3.10 lays a cell out twice. While the row height is being found
// such a scroller counts as 0 high (it can scroll, so it asks for no room), with
// its min-height as the floor; the percentage is then taken of the finished
// cell. Both passes give the same number, the min-height, when nothing else can
// make the cell higher: no company in the cell, no second cell in its row, and no
// height on the cell, its row, its row group or the table. Every other table is
// left alone. The runtimes have one pass, where a percentage of an auto height
// is `auto`, so the box took its content's height instead
// (css-tables/height-distribution/percentage-sizing-of-table-cell-007 painted a
// 100x200 green box where Chrome shows 100x100).
//
// The settled height is written onto the box. A cell WITH a height settles the
// percentage elsewhere (percentage-sizing-of-table-cell-children-003 … -006 are
// right today) and a box that does not scroll keeps its content height, so both
// stay as they are. Called with the TABLE, which sees all of that.
//
// LIMIT: a percentage height on the table counts as `auto`, which it is on -007
// (its parent has no height). Under a parent WITH one the cell would be higher.
// Capture-gated by the caller. Twin of CellScrollerHeight.swift.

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

    /** Any of these on a cell, a row or a row group can make the cell higher: not this unit's case. */
    private val HEIGHTS = setOf("Height", "BlockSize", "MinHeight", "MinBlockSize")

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

    /** Declared display first, HTML tag second: the reading of the whole table path. */
    private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

    /** Does [c] declare a height that is neither `auto` nor a percentage? */
    private fun hasOwnHeight(c: IRComponent): Boolean = HEIGHTS.any { type ->
        value(c, type) != null && keyword(c, type) != "AUTO" &&
            (extractLength(value(c, type)) as? LengthValue.Relative)?.unit != LengthUnit.PERCENT
    }

    /** [table] with the settled heights in its cells, or the same instance. */
    fun resolve(table: IRComponent): IRComponent =
        if (role(table) != TableBoxTree.Role.TABLE || hasOwnHeight(table)) table else inPart(table)

    /** The same for a table, row group or row: down to a cell that is alone in its row. */
    private fun inPart(part: IRComponent): IRComponent {
        val kids = part.children ?: return part
        // A taller neighbour would make the row, and with it the finished cell, higher.
        val alone = kids.count { role(it) == TableBoxTree.Role.CELL } == 1
        val out = kids.map { kid ->
            when {
                kid.properties.any { it.type in HEIGHTS } -> kid
                // Directly in a table or group too: the anonymous row (§17.2.1) may be missing.
                role(kid) == TableBoxTree.Role.CELL -> if (alone) inCell(kid) else kid
                role(kid) == TableBoxTree.Role.ROW || role(kid) == TableBoxTree.Role.ROW_GROUP -> inPart(kid)
                else -> kid                                             // captions and columns hold no cell
            }
        }
        return if (out.indices.all { out[it] === kids[it] }) part else part.copy(children = out)
    }

    /** [cell] with the settled height on its only in-flow child, or the same instance. */
    private fun inCell(cell: IRComponent): IRComponent {
        val kids = cell.children ?: return cell
        // Company in the cell makes it taller than the floor, and the second pass then differs.
        if (kids.size != 1 || !cell._text.isNullOrBlank()) return cell
        if (keyword(kids[0], "Position") in setOf("ABSOLUTE", "FIXED")) return cell
        val px = settledPx(kids[0]) ?: return cell
        val height = IRProperty("Height", buildJsonObject { put("type", "length"); put("px", px) })
        return cell.copy(children = listOf(kids[0].copy(
            properties = kids[0].properties.map { if (it.type == "Height") height else it })))
    }
}
