// Wave 58 lane L4, finished in wave 59 (L2) — a grid in balanced columns breaks between its rows.
package com.styleconverter.runtime.columns

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.Columns
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/**
 * css-grid-1 §10: a grid container fragments between its rows. The rows of an
 * auto-placed grid become one grid each, and the measured rows are balanced as
 * boxes that stay whole. Two things the split does not do: a row whose content
 * is wider than its `fr` share sizes its tracks alone, and a row that is taller
 * than the balanced column is not cut, though a browser cuts inside it (its
 * columns are then shorter).
 *
 * SwiftUI twin: MulticolGridRows.swift, same test rows.
 */
internal object MulticolGridRows {
    private val CONTAINER = setOf("ColumnCount", "ColumnGap", "Width", "BackgroundColor")
    private val GRID = setOf("Display", "GridTemplateColumns", "GridAutoRows", "ColumnGap")
    private val PLACED = setOf("GridRowStart", "GridRowEnd", "GridColumnEnd", "GridArea", "Order", "Position", "Float")

    /**
     * One grid per row of the only child of [container], or null when it is
     * another shape. [inherited] names the text properties in the container's list.
     */
    fun of(container: IRComponent, inherited: Set<String>): List<IRComponent>? {
        val grid = container.children?.singleOrNull() ?: return null
        if (word(grid.properties, "Display") != "GRID" || container._text != null || container.runs != null ||
            container.properties.none { it.type == "ColumnCount" } ||
            container.properties.any { it.type !in CONTAINER && it.type !in inherited } ||
            grid.properties.any { it.type !in GRID } || grid.pseudos != null) return null
        // Named lines, `repeat()` and content-sized tracks need the whole grid.
        val tracks = grid.properties.lastOrNull { it.type == "GridTemplateColumns" }?.data as? JsonArray ?: return null
        if (tracks.any { t -> (t as? JsonObject)?.keys?.let { it == setOf("fr") || it == setOf("px") } != true }) return null
        val rows = ArrayList<ArrayList<IRComponent>>()
        // css-grid-1 §8.5, sparse row flow: a column at or before the last one starts a row.
        var column = tracks.size + 1
        for (item in grid.children.orEmpty()) {
            if (item.properties.any { it.type in PLACED }) return null
            val start = item.properties.lastOrNull { it.type == "GridColumnStart" }?.let { p ->
                ((p.data as? JsonObject)?.get("number") as? JsonPrimitive)?.doubleOrNull?.roundToInt()
                    ?.takeIf { it in 1..tracks.size } ?: return null
            }
            if (start ?: column > tracks.size || start != null && start < column) rows += ArrayList<IRComponent>()
            rows.last() += item
            column = (start ?: if (column > tracks.size) 1 else column) + 1
        }
        if (rows.size < 2) return null
        // A block-level grid fills its column. Said aloud, or every row sizes its `fr` tracks by its own text.
        val full = IRProperty("Width", buildJsonObject { put("type", "percentage"); put("value", 100) })
        return rows.mapIndexed { i, items ->
            grid.copy(id = "${grid.id}-row$i", children = items, properties = grid.properties + full)
        }
    }

    /** Column and y of every row: contiguous, each whole, the columns as short as possible. */
    fun slots(heights: List<Double>, count: Int): Pair<List<Pair<Int, Double>>, Double> {
        val rows = heights.mapIndexed { i, h -> Box(i.toString(), height = h, whole = true) }
        // One unit per column: x is the column index.
        val plan = MulticolBoxFlow.plan(Box("root", rows), Columns(count.toDouble(), count))
        return plan.pieces.map { it.x.roundToInt() to it.y } to plan.heightPx
    }

    /** [of] for a WPT capture; null everywhere else. */
    @Composable
    fun remembered(component: IRComponent, capture: Boolean): List<IRComponent>? = remember(component, capture) {
        if (capture) of(component, ComponentRenderer.INHERITED_PROPERTY_TYPES) else null
    }

    @Composable
    fun Render(container: IRComponent, modifier: Modifier, rows: @Composable () -> Unit) {
        val config = remember(container) {
            MulticolCaptureContent.withNormalGap(
                MultiColumnExtractor.extractMultiColumnConfig(container.properties.map { it.type to it.data }),
                container, capture = true)
        }
        Layout(rows, modifier) { measurables, constraints ->
            val gap = config.columnGap?.roundToPx() ?: 0
            val bounded = constraints.hasBoundedWidth
            val used = if (bounded) MultiColumnApplier.resolveUsedColumns(constraints.maxWidth, config.columnCount ?: 1, gap) else null
            // Without a width there is one column.
            val offered = used?.let { Constraints(maxWidth = it.widthPx) } ?: Constraints()
            val placeables = measurables.map { it.measure(offered) }
            val (places, height) = slots(placeables.map { it.height.toDouble() }, used?.count ?: 1)
            layout(if (bounded) constraints.maxWidth else placeables.maxOfOrNull { it.width } ?: 0,
                maxOf(constraints.minHeight, ceil(height).toInt())) {
                placeables.forEachIndexed { i, p ->
                    p.place(places[i].first * ((used?.widthPx ?: 0) + gap), places[i].second.roundToInt())
                }
            }
        }
    }

    private fun word(properties: List<IRProperty>, type: String): String? =
        (properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull
}
