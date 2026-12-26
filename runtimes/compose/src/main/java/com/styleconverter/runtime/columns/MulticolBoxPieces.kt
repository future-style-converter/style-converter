// Wave 58 lane L4 — MulticolBoxFlow's plan as components to draw.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Plan
import com.styleconverter.runtime.columns.MulticolBoxFlow.snapped
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Every piece is a plain component with the box's paint and a px size, seen
 * through a window: css-break-3 §5.4 `slice` paints the box as if whole and
 * cuts it, so a border or a gradient goes on in the next column. All edges are
 * whole pixels, as a browser paints them. SwiftUI twin: MulticolBoxPieces.swift.
 */
internal object MulticolBoxPieces {

    /** [component] drawn [fullPx] high at [shiftPx] (0 or negative) in a window of [height]. */
    data class Drawn(
        val component: IRComponent, val x: Int, val y: Int, val width: Int, val height: Int,
        val shiftPx: Int, val fullPx: Int
    )

    /** A column rule between two filled columns: its centre line. */
    data class Rule(val x: Double, val y: Double, val height: Double)

    fun drawn(plan: Plan, tree: MulticolBoxTree): List<Drawn> {
        val boxes = HashMap<String, MulticolBoxFlow.Box>()
        fun index(box: MulticolBoxFlow.Box) { boxes[box.id] = box; box.children.forEach(::index) }
        index(tree.root)
        val visible = plan.pieces.filter { p ->
            val box = boxes.getValue(p.id)
            (box.paints || box.lineCount > 0) && p.height > 0 && p.width > 0
        }
        // A stable sort: one level keeps the tree order.
        return visible.sortedBy { tree.layers.level[it.id] ?: 0.0 }.map { p ->
            val source = tree.components.getValue(p.id)
            val left = snapped(p.x)
            val top = snapped(p.y)
            val bottom = snapped(p.y + p.height)
            val full = snapped(p.fullPx)
            val isLast = p.offsetPx + p.height >= p.fullPx - MulticolBoxFlow.EPS
            // The last piece ends where the box ends, whatever the rounding above it.
            val shift = if (isLast) bottom - top - full else -snapped(p.offsetPx)
            Drawn(
                if (boxes.getValue(p.id).lineCount > 0) source
                    else painted(source, snapped(p.x + p.width) - left, full, tree.layers.alpha[p.id]),
                left.toInt(), top.toInt(), (snapped(p.x + p.width) - left).toInt(), (bottom - top).toInt(),
                minOf(shift, 0.0).toInt(), full.toInt())
        }
    }

    /** css-multicol-1 §4.2: a rule stands only between two columns that both have content. */
    fun rules(plan: Plan, gapPx: Double): List<Rule> = plan.rows.flatMap { row ->
        (1 until row.filled).map { i ->
            Rule(plan.columnWidthPx * i + gapPx * (i - 0.5), row.y, row.height)
        }
    }

    /** The paint of [box] at a border-box size, without its content. */
    private fun painted(box: IRComponent, widthPx: Double, heightPx: Double, alpha: Double?) = IRComponent(
        id = box.id, name = box.name, variables = box.variables,
        properties = box.properties.filter { it.type in MulticolBoxTree.PAINT } + listOf(
            IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")),
            IRProperty("Width", length(widthPx)), IRProperty("Height", length(heightPx))) +
            listOfNotNull(alpha?.let { IRProperty("Opacity", buildJsonObject { put("alpha", it) }) }))

    /** The wire shape of an absolute length, as the converter writes it. */
    private fun length(px: Double) = buildJsonObject { put("type", "length"); put("px", px) }
}
