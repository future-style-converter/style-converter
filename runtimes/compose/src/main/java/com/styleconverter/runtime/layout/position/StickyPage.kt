package com.styleconverter.runtime.layout.position

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import com.styleconverter.runtime.color.PageWindow
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.flexbox.ItemPaintOrder
import com.styleconverter.runtime.spacing.CollapsedMargin
import com.styleconverter.runtime.spacing.MarginInsets
import kotlin.math.roundToInt

/**
 * Wave 63: the sticky boxes of a page while it lives: where the boxes stand that hold them, and what is visible.
 * Only a page that scrolls itself and has a sticky box has one ([Local] is null everywhere else).
 *
 * Places are read while Compose places, never while it composes or measures: a step of the scroll runs the placement
 * of the sticky boxes again and nothing else, in the same frame.
 *
 * @param refuse for the log, once: a box stays at its normal place, because nobody told where a box round it is.
 */
internal class StickyPage(val plan: StickyPlan, private val window: PageWindow, internal val density: Float, private val refuse: () -> Unit = {}) {

    /** A box others stay in. [off]: what lies in it and does not count, in px; [height]: its own, if it says one. */
    private data class Ground(val at: LayoutCoordinates, val size: IntSize, val off: Rect = Rect.Zero, val height: Float? = null)

    /** A box with a transform: [outside] of it and [inside]. */
    private class Frame { var outside: LayoutCoordinates? = null; var inside: LayoutCoordinates? = null }

    private val grounds = mutableStateMapOf<String, Ground>()
    private val frames = HashMap<String, Frame>()
    /** The sticky boxes inside of others: such a box is told when the one round it moved (StickyNode). */
    val carried = LinkedHashSet<StickySlot.StickyNode>()
    private var sheet: LayoutCoordinates? = null
    private var layer: LayoutCoordinates? = null

    /** Read by every sticky box: when a picture arrives above it, its block is carried down and nothing in the block is placed again. */
    private var extent by mutableStateOf(IntSize.Zero)

    /** On the sheet, inside the scroller: a place on it does not change while the page scrolls. */
    val onSheet: Modifier = Modifier.onPlaced { sheet = it; if (extent != it.size) extent = it.size }

    /** On the layer of the boxes that stay on screen. */
    val onLayer: Modifier = Modifier.onPlaced { layer = it }

    /** On the content box of the component [id]; nothing when nobody stays in it. [inside]: the margins in it that CSS puts outside. */
    fun ground(id: String, inside: CollapsedMargin? = null): Modifier = if (id !in plan.grounds) Modifier else {
        val off = plan.tables[id]?.edges?.let(::px) ?: inside?.let { Rect(0f, it.topPx * density, 0f, it.bottomPx * density) } ?: Rect.Zero
        Modifier.onPlaced { place(id, Ground(it, it.size, off)) }
    }

    /** On the cell [cell] of a table whose rows are laid out alone; nothing when no sticky box stays in it. */
    fun cell(cell: IRComponent): Modifier = if (cell.id in plan.areas) area(cell) else Modifier

    /** On the area of the cell [cell], which is as high as its row. */
    fun area(cell: IRComponent): Modifier = px(StickyTable.edges(cell)).let { off -> Modifier.onPlaced { place(cell.id + AREA, Ground(it, it.size, off)) } }

    /** On the column of the top-level blocks. [first], [last]: the gaps in it that CSS puts outside of a body without padding, in px;
     *  [width]: the one the body says, from the same left edge. */
    fun body(first: Float, last: Float, width: Float? = null): Modifier = Modifier.onPlaced {
        val off = Rect(0f, if (plan.body.leavesTop) first else 0f, 0f, if (plan.body.leavesBottom) last else 0f)
        place(BODY, Ground(it, IntSize(width?.roundToInt() ?: it.size.width, it.size.height), off, plan.body.height?.times(density)))
    }

    /** Round the transform of the component [id] and inside it, or null when no sticky box is in it. */
    fun frame(id: String): Pair<Modifier, Modifier>? = if (id !in plan.frames) null else frames.getOrPut(id, ::Frame).let { frame ->
        Modifier.onPlaced { frame.outside = it } to Modifier.onPlaced { frame.inside = it } }

    private fun px(edges: StickyTable.Edges) =
        Rect(edges.left.toFloat() * density, edges.top.toFloat() * density, edges.right.toFloat() * density, edges.bottom.toFloat() * density)

    /** Written only when it is another one: whoever reads it is placed again. */
    private fun place(id: String, ground: Ground) { if (grounds[id] != ground) grounds[id] = ground }

    /**
     * Where the corner of [at] is on [frame], as if the boxes [through] had no transform: it counts for the picture, not
     * for where a box sticks (css-transforms-1 §3: it does not affect the layout around it). So from box to box; null
     * when one of them is not known: through a transform any number would be a wrong one.
     */
    private fun corner(at: LayoutCoordinates, through: List<String>, frame: LayoutCoordinates): Offset? {
        var sum = Offset.Zero
        var from = at
        for (id in through) {
            val next = frames[id] ?: return null
            val inside = next.inside?.takeIf { it.isAttached } ?: return null
            val outside = next.outside?.takeIf { it.isAttached } ?: return null
            sum += inside.localPositionOf(from, Offset.Zero)
            from = outside
        }
        return sum + frame.localPositionOf(from, Offset.Zero)
    }

    /**
     * How far [box] is moved now. For the placement of its node, whose own place [at] is: that has the shifts of the
     * sticky boxes round it and not its own. [own]: its border box, seen from there; [insets]: those in force.
     */
    fun shift(box: StickyBox, at: LayoutCoordinates, own: Rect, insets: StickyInset.Sides = box.insets): IntOffset {
        // Read first, so that the box follows the page also when it is not ready yet.
        val scrolled = window.scrolled().toFloat()
        extent
        val stays = box.scroller == StickyScroller.Window
        val frame = (if (stays) layer else sheet)?.takeIf { it.isAttached } ?: return IntOffset.Zero
        val border = own.translate(corner(at, box.frames.own, frame) ?: return lost(box))
        val block = area(limitId(box.limit), box.frames.limit, frame) ?: return lost(box)
        val view = when (val scroller = box.scroller) {
            StickyScroller.Page -> Rect(0f, scrolled, window.size.width, scrolled + window.size.height)
            StickyScroller.Window -> Rect(0f, 0f, window.size.width, window.size.height)
            is StickyScroller.Area -> area(scroller.id, box.frames.scroller, frame) ?: return lost(box)
        }
        val margin = box.margins.of(block.width / density)
        fun StickyInset?.on(room: Float) = this?.of(room / density)?.times(density)
        return IntOffset(
            StickyShift.of(border.left, border.width, margin.left.value * density, margin.right.value * density, block.left, block.right, view.left, view.right,
                insets.left.on(view.width), insets.right.on(view.width), maxWins = box.fromRight).whole(),
            StickyShift.of(border.top, border.height, margin.top.value * density, margin.bottom.value * density, block.top, block.bottom, view.top, view.bottom,
                insets.top.on(view.height), insets.bottom.on(view.height), maxWins = false).whole())
    }

    /** A box in a transform without an inverse (`scale(0)`) has no place: it stays. */
    private fun Float.whole(): Int = if (isFinite()) roundToInt() else 0

    /** The border box in a node of [size] that has the margins the box [draws] itself. */
    fun borderBox(size: IntSize, draws: MarginInsets) = Rect(draws.left.value * density, draws.top.value * density,
        size.width - draws.right.value * density, size.height - draws.bottom.value * density)

    private fun limitId(limit: StickyLimit): String = when (limit) {
        // As high as its row, where the table says so.
        is StickyLimit.Block -> (limit.id + AREA).takeIf { limit.id in plan.areas && it in grounds } ?: limit.id
        is StickyLimit.Table -> limit.id
        StickyLimit.Body -> BODY
    }

    private fun area(id: String, through: List<String>, frame: LayoutCoordinates): Rect? {
        val ground = grounds[id]?.takeIf { it.at.isAttached } ?: return null
        val corner = corner(ground.at, through, frame) ?: return null
        val top = corner.y + ground.off.top
        return Rect(corner.x + ground.off.left, top, corner.x + ground.size.width - ground.off.right,
            ground.height?.let { top + it } ?: (corner.y + ground.size.height - ground.off.bottom))
    }

    /** Where [cut] cuts, seen from [from]. For the drawing. */
    fun edge(cut: StickyCut, from: LayoutCoordinates): RoundRect? =
        area(cut.id, emptyList(), from)?.let { StickyTurnsLayer.edge(it, cut, density) }

    private var hasRefused = false

    /**
     * What is round a box is placed before it: a box round [box] that said nothing yet is one the renderer draws without a
     * probe. (One that is only gone, with its page, says nothing about that.) Asked again for every step of the page.
     */
    private fun lost(box: StickyBox): IntOffset {
        if (hasRefused) return IntOffset.Zero
        val isSilent = limitId(box.limit) !in grounds || (box.scroller as? StickyScroller.Area)?.id?.let { it !in grounds } == true ||
            box.frames.own.any { frames[it]?.inside == null || frames[it]?.outside == null }
        if (isSilent) { hasRefused = true; refuse() }
        return IntOffset.Zero
    }

    companion object {
        private const val BODY = "#body"
        private const val AREA = "#area"

        val Local = staticCompositionLocalOf<StickyPage?> { null }

        /** The box that has its node already: RenderComponent comes back to one box several times. */
        val LocalHeld = compositionLocalOf<StickySlot?> { null }

        /** What the states of [component] in force say about its insets (css-position-3 §3.4): the page moves it by those, once. */
        @Composable
        fun states(component: IRComponent, active: () -> List<IRProperty>) {
            LocalHeld.current?.takeIf { it.id == component.id }?.say(active())
        }

        /** Does the page move [component]? */
        @Composable
        fun sticks(component: IRComponent): Boolean = Local.current?.plan?.boxes?.containsKey(component.id) == true

        /** What [component] needs from the page as the outermost part of its chain; null for nothing, or nothing more. */
        @Composable
        fun slot(component: IRComponent): StickySlot? {
            val page = Local.current ?: return null
            if (LocalHeld.current?.id == component.id) return null
            return remember(page, component) {
                val box = page.plan.boxes[component.id]
                val level = page.plan.level(component)
                if (box == null && level == null) null else StickySlot(component.id, page, box, level ?: 0f, isOwn = component.id in page.plan.levels)
            }
        }

        /**
         * For the row [row] of a [table] whose rows are laid out alone: it moves when it is sticky or the only row of a
         * sticky group, and lies over the rows after it when a cell of it is.
         */
        @Composable
        fun row(table: IRComponent, row: IRComponent): Modifier {
            val page = Local.current ?: return Modifier
            val tracks = remember(table, row) { listOfNotNull(table.children.orEmpty().firstOrNull { it.children.orEmpty().any { inner -> inner.id == row.id } }, row) }
            val moved = remember(page, tracks) {
                val level = (tracks + row.children.orEmpty()).mapNotNull { page.plan.levels[it.id] }.maxOrNull() ?: 0f
                tracks.mapNotNull { page.plan.boxes[it.id] }.fold(if (level == 0f) Modifier else Modifier.zIndex(level) as Modifier) { all, box ->
                    all.then(StickySlot(box.id, page, box, 0f, isOwn = false).modifier) }
            }
            val outer = PaintedLater.Local.current ?: return moved
            val turn = tracks.firstOrNull { outer.of(it.id) != null }?.id ?: return moved
            return moved.then(outer.of(turn)!!.recording(turn))
        }

        /** [content] with the slot of its box in force. */
        @Composable
        fun Held(slot: StickySlot, content: @Composable () -> Unit) = CompositionLocalProvider(LocalHeld provides slot, content = content)

        /** For a box of the renderer round [child]: the parent orders that box, so it takes the level. [otherwise] beside no sticky box. */
        @Composable
        fun order(child: IRComponent, otherwise: Modifier = Modifier): Modifier =
            Local.current?.plan?.level(child)?.let { Modifier.zIndex(it) } ?: otherwise

        /** [order] for an item of a flex box or a grid, whose `z-index` counts by itself. */
        @Composable
        fun orderItem(item: IRComponent): Modifier = order(item, ItemPaintOrder.of(item))
    }
}
