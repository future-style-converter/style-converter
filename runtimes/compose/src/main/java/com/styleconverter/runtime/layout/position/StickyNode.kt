package com.styleconverter.runtime.layout.position

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.spacing.MarginInsets

/**
 * Wave 63: one box beside or under the rule of [page]: its node and what it tells it. [own]: its border box in the node,
 * for a part of a table, whose layers are not as large as the part; else the node less the margins the box draws.
 */
internal class StickySlot(val id: String, private val page: StickyPage, private val box: StickyBox?, level: Float, isOwn: Boolean, private val own: (() -> Rect)? = null) {
    /** The margins the box draws inside its chain, after collapsing. The box writes them, its placement reads them. */
    var draws by mutableStateOf(MarginInsets.NONE)

    /** The margin below the border box in the node, in px. */
    val under: Float get() = draws.bottom.value * page.density

    /** Read by the placement alone, so a state moves the box and measures nothing again. */
    private var insets by mutableStateOf(box?.insets)

    /** [state]: the declarations of the states in force. */
    fun say(state: List<IRProperty>) {
        val base = box?.insets ?: return
        val now = state.filter { it.type in StickyInset.TYPES }
        if (now == said) return
        said = now
        insets = base.with(now)
    }
    private var said: List<IRProperty> = emptyList()

    /** A box with a number for `z-index` has it in its own chain already, and levels on one chain add up. */
    private val extra = if (!isOwn || level == StickyPaint.POSITIONED) level else 0f

    val modifier: Modifier = if (box != null) StickyElement(this) else if (extra != 0f) Modifier.zIndex(extra) else Modifier

    private data class StickyElement(val slot: StickySlot) : ModifierNodeElement<StickyNode>() {
        override fun create() = StickyNode(slot)
        override fun update(node: StickyNode) {
            if (node.slot === slot) return
            node.leave()
            node.slot = slot
            node.join()
            node.invalidatePlacement()
        }
        override fun InspectorInfo.inspectableProperties() { name = "sticky" }
    }

    /**
     * Measures as if it were not there; the place of the page is read in the placement alone (css-position-3 §3.4: only the box moves).
     *
     * It moves by its LAYER and stays at 0 for the layout. Compose takes a box that is placed elsewhere for a new
     * baseline of what is around it: a line that had asked for that baseline (BoxLineLayout) was measured again, asked
     * again, for which Compose places the box without its shift, and so on without end in one frame.
     */
    internal class StickyNode(var slot: StickySlot) : Modifier.Node(), LayoutModifierNode {
        private var by = IntOffset.Zero
        private var moves: GraphicsLayerScope.() -> Unit = {}

        override fun onAttach() = join()
        override fun onDetach() = leave()
        fun join() { if (slot.within.isNotEmpty()) slot.page.carried += this }
        fun leave() { slot.page.carried -= this }

        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val content = measurable.measure(constraints)
            return layout(content.width, content.height) {
                // Null while a parent only asks for a baseline: then it stays where it is.
                coordinates?.let { move(slot.shift(it, IntSize(content.width, content.height))) }
                // A layer of its own: moving it draws nothing again.
                content.placeWithLayer(0, 0, slot.extra, moves)
            }
        }

        private fun move(to: IntOffset) {
            if (to == by) return
            by = to
            moves = { translationX = to.x.toFloat(); translationY = to.y.toFloat() }
            // Compose tells nobody below about a layer. In a step of the scroll they are placed anyway.
            slot.page.carried.forEach { if (slot.id in it.slot.within) it.invalidatePlacement() }
        }
    }

    private val within: List<String> get() = box?.within.orEmpty()

    private fun shift(at: LayoutCoordinates, size: IntSize): IntOffset = page.shift(box!!, at, own?.invoke() ?: page.borderBox(size, draws), insets!!)
}
