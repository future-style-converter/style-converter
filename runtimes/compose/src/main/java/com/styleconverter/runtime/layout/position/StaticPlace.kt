package com.styleconverter.runtime.layout.position

// Wave 62 — the static position of a box that is drawn elsewhere (AncestorLift).

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.BlockMarginCollapse
import kotlinx.serialization.json.JsonObject
import kotlin.math.roundToInt

/**
 * Shared by the box without size that stays in the wrapper and the box that left
 * it. [x], [y]: the axes on which the box has no inset and stands at that place;
 * [share]: how much of the box lies before it.
 */
class StaticPlace(val x: Boolean, val y: Boolean, internal val share: StaticShare = StaticShare.START) {

    // The same coordinates object can report a new place, so every write counts.
    private var at: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())
    /** Its x in the padding box of the containing block, once that is placed: the width of the box depends on it. */
    private var start: Int? by mutableStateOf(null)

    /** The room for a box without a width in a containing block of [width]: up to the edge (CSS 2.1 §10.3.7), on both sides of a centre. */
    internal fun room(width: Int): Int = start?.takeIf { x }?.let { from ->
        when (share.x) { 0f -> width - from; 1f -> from; else -> 2 * minOf(from, width - from) }.coerceAtLeast(0) } ?: width

    /**
     * Asked by the layer while it places: the corner in the layer, whose [flow] stands [padding] px inside the containing block. A
     * new answer measures the box again. The box is not left to find the corner itself ([reader]): who reads its `coordinates`
     * while it is placed is laid out again whenever something above it is, and in a host as wide as its content (an inline-block,
     * a button) that measured the host again, without end.
     */
    internal fun found(flow: LayoutCoordinates?, padding: Int): Offset {
        val mark = at?.takeIf { it.isAttached }
        if (mark == null || flow?.isAttached != true) return Offset.Zero
        val corner = flow.localPositionOf(mark, Offset.Zero)
        val from = corner.x.roundToInt() + padding
        if (x && from != start) start = from
        return corner
    }

    /** Where a box of that size begins on an axis without an inset, from the [corner] and its [share] before it. */
    internal fun begin(corner: Float, share: Float, size: Int): Int = (corner - share * size).roundToInt()

    /** The box that stays: nothing to see, only its corner is read. */
    @Composable
    internal fun Marker(box: IRComponent, modifier: Modifier) =
        // The margin above it: BlockMarginRun gives it to the marker, which takes no room.
        Box(modifier.offset(y = (BlockMarginCollapse.LocalCollapsedMargin.current?.topPx ?: 0f).dp).onPlaced { at = it }.layout { measurable, constraints ->
            // Never larger than allowed: Compose would centre it, and its corner would be off.
            val width = constraints.constrainWidth(size(box, "Width").roundToPx())
            val height = constraints.constrainHeight(size(box, "Height").roundToPx())
            val place = measurable.measure(Constraints.fixed(width, height))
            layout(width, height) { place.place(0, 0) }
        })

    private fun size(box: IRComponent, type: String): Dp =
        box.properties.lastOrNull { it.type == type }?.data?.let { (it as? JsonObject)?.let(ValueExtractors::extractDp) } ?: 0.dp

    internal companion object {
        private const val ABOVE = 0.5f

        /**
         * CSS 2.2 appendix E, step 8: a positioned box lies over the plain content that follows it in [wrapper], as a ribbon made by
         * `::before` over the words of its element. Not where another positioned box follows: those keep document order.
         */
        internal fun coversTheRest(child: IRComponent, wrapper: IRComponent): Boolean =
            child.properties.none { it.type == "ZIndex" } && PaintedItem.inOrder(wrapper).lastOrNull()?.id == child.id

        /** The mount of an out-of-flow [child] of the plain block [wrapper] whose containing block is further out ([held]). */
        fun withoutRoom(child: IRComponent, wrapper: IRComponent, held: Boolean, rtl: Boolean): Modifier {
            fun position(c: IRComponent) = PositionExtractor.extractPositionConfig(c.properties.map { it.type to it.data }).type
            if (!held || position(wrapper) != PositionType.STATIC) return Modifier
            if (position(child).let { it != PositionType.ABSOLUTE && it != PositionType.FIXED }) return Modifier
            // The columns place their children by their own rules.
            if (wrapper.properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" }) return Modifier
            val anchor = CanvasRootHoist.zeroFlowAnchor(shrinkToFit = CanvasRootHoist.staticPositionShrinkToFit(child.properties))
                .then(if (coversTheRest(child, wrapper)) Modifier.zIndex(ABOVE) else Modifier)
            // A right-to-left line starts on the right: the box ends there (§10.3.7).
            return if (!rtl) anchor else anchor.layout { measurable, constraints ->
                val box = measurable.measure(constraints)
                layout(box.width, box.height) { box.place(-box.width, 0) }
            }
        }
    }

    /**
     * Moves the box to that corner on its static axes. Read while placing: the
     * wrapper comes first in document order, so its corner is known by then, and
     * a later change places the box again without measuring it.
     */
    internal fun reader(): Modifier = Modifier.layout { measurable, constraints ->
        val box = measurable.measure(constraints)
        layout(box.width, box.height) {
            val here = coordinates
            val mark = at?.takeIf { it.isAttached }
            val by = if (here == null || mark == null) Offset.Zero else here.localPositionOf(mark, Offset.Zero)
            box.place(if (x) begin(by.x, share.x, box.width) else 0, if (y) begin(by.y, share.y, box.height) else 0)
        }
    }
}
