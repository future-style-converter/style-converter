// Wave 59 lane L1 — the areas of a grid with px tracks, for MulticolPlacedReader.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolPlacedBoxes.Refused
import com.styleconverter.runtime.columns.MulticolPlacedValues.Companion.field
import com.styleconverter.runtime.columns.MulticolPlacedValues.Companion.number
import com.styleconverter.runtime.core.ir.IRComponent
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * css-anchor-position/anchor-position-grid-001: four thin boxes around a cut
 * grid item. Items stand in one cell each; every other grid is refused.
 * SwiftUI twin: MulticolPlacedGrid.swift.
 */
internal object MulticolPlacedGrid {

    val CONTAINER = setOf("GridTemplateColumns", "GridTemplateRows")
    val ITEM = setOf("GridColumnStart", "GridRowStart")

    data class Cell(val x: Double, val y: Double, val width: Double, val height: Double)

    /** The area of every item, in order (css-grid-1 §8.5, `grid-auto-flow: row`). */
    fun cells(grid: MulticolPlacedValues, items: List<IRComponent>): List<Cell> {
        val columns = tracks(grid.data("GridTemplateColumns"))
        val rows = tracks(grid.data("GridTemplateRows"))
        // Items with both lines first: the others go around them.
        val lines = items.map { item ->
            val v = MulticolPlacedValues(item.properties)
            val column = line(v, "GridColumnStart", columns.size)
            val row = line(v, "GridRowStart", rows.size)
            if ((column == null) != (row == null)) throw Refused("${item.name}: one grid line")
            // Without lines an absolute item hangs on the whole grid.
            if (row == null && v.isAbsolute) throw Refused("${item.name}: no grid area")
            if (column == null || row == null) null else row * columns.size + column
        }
        val taken = items.indices.filter { !MulticolPlacedValues(items[it].properties).isAbsolute }
            .mapNotNull { lines[it] }.toSet()
        var free = 0
        return lines.map { line ->
            val place = line ?: run {
                while (free in taken) free++
                free++
            }
            val row = place / columns.size
            val column = place % columns.size
            if (row >= rows.size) throw Refused("an implicit grid row")
            Cell(columns.take(column).sum(), rows.take(row).sum(), columns[column], rows[row])
        }
    }

    private fun line(v: MulticolPlacedValues, type: String, count: Int): Int? {
        val data = v.data(type) ?: return null
        val number = number(field(data, "number"))
        if ((field(data, "type") as? JsonPrimitive)?.contentOrNull != "number" || number == null ||
            number < 1 || number > count) throw Refused("$type is no line")
        return number.toInt() - 1
    }

    /** `repeat(2, 100px) 50px` as px; any other track is refused. */
    private fun tracks(data: JsonElement?): List<Double> {
        val list = (data as? JsonArray)?.takeIf { it.isNotEmpty() } ?: throw Refused("grid tracks")
        return list.flatMap { track ->
            val times = number(field(track, "repeat"))
            if (times != null) {
                val inner = tracks(field(track, "tracks"))
                (0 until times.toInt()).flatMap { inner }
            } else listOf(number(field(track, "px")) ?: throw Refused("a grid track is no px"))
        }
    }
}
