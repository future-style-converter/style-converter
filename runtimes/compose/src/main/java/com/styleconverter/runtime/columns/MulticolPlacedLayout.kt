// Wave 59 lane L1 — draws a multicol container by MulticolPlacedBoxes' plan.
package com.styleconverter.runtime.columns

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.roundToInt

/**
 * Every piece is a plain component with the box's paint and a px size, seen
 * through a window; all edges are whole pixels, as a browser paints them.
 * SwiftUI twin: MulticolPlacedView.swift.
 */
internal object MulticolPlacedLayout {

    /**
     * The plan of [component], or null; WPT capture only. A container that an
     * outer column edge cuts ([MulticolNestedRows]) keeps its rows of columns.
     */
    @Composable
    fun rememberPlan(component: IRComponent, capture: Boolean): MulticolPlacedBoxes.Plan? {
        val nested = MulticolNestedRows.LocalCuts.current[component.id] != null
        return remember(component, capture, nested) {
            if (capture && !nested) MulticolPlacedBoxes.plan(component, ComponentRenderer.INHERITED_PROPERTY_TYPES,
                MultiColumnApplier::logFragmentationFallbackOnce) else null
        }
    }

    /** [render] draws one component; [positioned] the absolute children, which the container places. */
    @Composable
    fun Render(
        plan: MulticolPlacedBoxes.Plan, modifier: Modifier,
        render: @Composable (IRComponent) -> Unit, positioned: (@Composable () -> Unit)?
    ) = Layout(
        content = {
            plan.pieces.forEach { Window(it, render) }
            positioned?.invoke()
        }, modifier = modifier
    ) { measurables, constraints ->
        val width = plan.width.dp.roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = plan.height.dp.roundToPx().coerceIn(constraints.minHeight, constraints.maxHeight)
        val drawn = measurables.take(plan.pieces.size).map { it.measure(Constraints()) }
        val placed = measurables.drop(plan.pieces.size).map { it.measure(Constraints(maxWidth = width, maxHeight = height)) }
        layout(width, height) {
            drawn.forEachIndexed { i, piece ->
                piece.place(edge(plan.pieces[i].x).dp.roundToPx(), edge(plan.pieces[i].y).dp.roundToPx())
            }
            placed.forEach { it.place(0, 0) }
        }
    }

    /** The part of a box that one column shows. */
    @Composable
    private fun Window(piece: MulticolPlacedBoxes.Piece, render: @Composable (IRComponent) -> Unit) {
        val width = edge(piece.x + piece.width) - edge(piece.x)
        val height = edge(piece.y + piece.height) - edge(piece.y)
        val fullWidth = maxOf(edge(piece.fullWidth), width)
        val fullHeight = maxOf(edge(piece.fullHeight), height)
        Layout({ render(painted(piece.component, fullWidth, fullHeight)) }, Modifier.clipToBounds()) { measurables, _ ->
            fun px(v: Int) = (v * density).roundToInt()
            val inner = measurables.map { it.measure(Constraints(maxWidth = px(fullWidth), maxHeight = px(fullHeight))) }
            // The last piece ends where the box ends, whatever the rounding before it.
            val x = maxOf(edge(piece.shiftX), width - fullWidth)
            val y = maxOf(edge(piece.shiftY), height - fullHeight)
            layout(px(width), px(height)) { inner.forEach { it.place(px(x), px(y)) } }
        }
    }

    private fun edge(v: Double): Int = MulticolBoxFlow.snapped(v).toInt()

    /** The paint of [box] at a border-box size, without its content. */
    private fun painted(box: IRComponent, width: Int, height: Int): IRComponent = IRComponent(
        id = box.id, name = box.name, variables = box.variables,
        properties = box.properties.filter { it.type in MulticolPlacedReader.PAINT } + listOf(
            IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")),
            IRProperty("Width", length(width)), IRProperty("Height", length(height))))

    /** The wire shape of an absolute length, as the converter writes it. */
    private fun length(px: Int) = buildJsonObject { put("type", "length"); put("px", px) }
}
