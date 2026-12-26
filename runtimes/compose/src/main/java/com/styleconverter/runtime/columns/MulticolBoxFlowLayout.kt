// Wave 58 lane L4 — draws a multicol container by MulticolBoxFlow's plan.
package com.styleconverter.runtime.columns

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import kotlin.math.roundToInt

internal object MulticolBoxFlowLayout {

    /** The boxes of [component] when the planner knows them, else null; WPT capture only. */
    @Composable
    fun rememberTree(component: IRComponent, capture: Boolean): MulticolBoxTree? = remember(component, capture) {
        if (capture) MulticolBoxTree.of(component, ComponentRenderer.INHERITED_PROPERTY_TYPES,
            MultiColumnApplier::logFragmentationFallbackOnce) else null
    }

    /**
     * [render] draws one component; [positioned] draws the absolute children
     * that stand in the container.
     */
    @Composable
    fun Render(
        tree: MulticolBoxTree, config: MultiColumnConfig, modifier: Modifier,
        render: @Composable (IRComponent) -> Unit, positioned: @Composable () -> Unit
    ) = BoxWithConstraints(modifier) {
        val available = maxWidth.value.toDouble()
        val plan = remember(tree, available) {
            // An unbounded parent offers no width to share: one stand-in for all.
            val width = if (available.isInfinite()) MulticolBoxTree.STAND_IN_WIDTH else available
            MulticolBoxFlow.plan(tree.root, tree.columns.copy(widthPx = width))
        }
        val pieces = remember(plan) { MulticolBoxPieces.drawn(plan, tree) }
        val rules = remember(plan, config) {
            if (config.hasRule) MulticolBoxPieces.rules(plan, tree.columns.gapPx) else emptyList()
        }
        Layout(
            content = {
                pieces.forEach { Window(it) { render(it.component) } }
                if (tree.positioned.isNotEmpty()) positioned()
            },
            // Behind the content: css-multicol-1 §4 draws rules just above the container's own paint.
            modifier = Modifier.drawBehind {
                for (rule in rules) drawLine(
                    config.ruleColor ?: Color.Black, Offset(rule.x.dp.toPx(), rule.y.dp.toPx()),
                    Offset(rule.x.dp.toPx(), (rule.y + rule.height).dp.toPx()),
                    strokeWidth = (config.ruleWidth ?: 0.dp).toPx())
            }
        ) { measurables, constraints ->
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth
                else MulticolBoxTree.STAND_IN_WIDTH.dp.roundToPx()
            val height = plan.heightPx.dp.roundToPx().coerceIn(constraints.minHeight, constraints.maxHeight)
            val drawn = measurables.take(pieces.size).map { it.measure(Constraints()) }
            // The container is their containing block: offered whole.
            val placed = measurables.drop(pieces.size).map { it.measure(Constraints(maxWidth = width, maxHeight = height)) }
            layout(width, height) {
                drawn.forEachIndexed { i, piece -> piece.place(pieces[i].x.dp.roundToPx(), pieces[i].y.dp.roundToPx()) }
                placed.forEach { it.place(0, 0) }
            }
        }
    }

    /** The part of a piece's component that its column shows. */
    @Composable
    private fun Window(piece: MulticolBoxPieces.Drawn, content: @Composable () -> Unit) {
        val cut = piece.height < piece.fullPx
        Layout(content, if (cut) Modifier.clipToBounds() else Modifier) { measurables, _ ->
            fun px(v: Int) = (v * density).roundToInt()
            val inner = measurables.map { it.measure(Constraints(maxWidth = px(piece.width), maxHeight = px(piece.fullPx))) }
            layout(px(piece.width), px(piece.height)) { inner.forEach { it.place(0, px(piece.shiftPx)) } }
        }
    }
}
