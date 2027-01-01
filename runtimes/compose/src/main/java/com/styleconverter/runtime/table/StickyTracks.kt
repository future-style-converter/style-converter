package com.styleconverter.runtime.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.position.PaintedLater
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.layout.position.PositionApplier
import com.styleconverter.runtime.layout.position.PositionExtractor
import com.styleconverter.runtime.layout.position.StickyBox
import com.styleconverter.runtime.layout.position.StickyPage
import com.styleconverter.runtime.layout.position.StickySlot
import kotlin.math.roundToInt

/**
 * Wave 63: the sticky parts of one table on tracks, while it is laid out (StickyCells says which layers move). A row or
 * a group is no node here, so every layer of its cells gets the node of it, and all of them ask for the one box of the
 * row: its place comes from the tracks, which the layout of the table writes down here before it places a layer.
 */
internal class StickyTracks(val page: StickyPage, val cells: StickyCells) {

    /** What one layout of the table found. All in px; x from the first column's side until [mirrored]. */
    inner class Stands(private val width: Int, private val px: Float, private val mirrored: Boolean, private val area: (IntRange, IntRange) -> Rect) {
        /** The size and place of each layer but the contents. */
        val areas: List<IntRect> = cells.layers.mapIndexed { k, (part, i) ->
            rounded(if (part == TableCellLayers.Part.AREA) cells.areaOf(i, area)
                else if (!cells.standsAlone(i) || cells[k].turn == null) cells.cellOf(i, px, area) else cells.colourOf(i, px, area))
        }
        private val corners = Array(cells.layers.size) { Offset.Zero }

        /** Layer [k], [wide] px, begins at [at]. */
        fun begins(k: Int, at: IntOffset, wide: Int) { corners[k] = Offset((if (mirrored) width - at.x - wide else at.x).toFloat(), at.y.toFloat()) }

        /** The border box of the sticky [box] round layer [k], seen from the corner of that layer. */
        fun boxOf(box: StickyBox, k: Int): Rect {
            val at = cells.boxOf(box, cells.layers[k].cell, px, area)
            return (if (mirrored) Rect(width - at.right, at.top, width - at.left, at.bottom) else at).translate(-corners[k])
        }

        private fun rounded(r: Rect) = IntRect(r.left.roundToInt(), r.top.roundToInt(), maxOf(r.left.roundToInt(), r.right.roundToInt()), maxOf(r.top.roundToInt(), r.bottom.roundToInt()))
    }

    /** Not a state: the table places every layer again after it wrote this, and a node asks when it is placed. */
    private var stands: Stands? = null

    fun stands(width: Int, px: Float, direction: LayoutDirection, area: (IntRange, IntRange) -> Rect): Stands =
        Stands(width, px, direction == LayoutDirection.Rtl, area).also { stands = it }

    private val slots: List<List<StickySlot>> = cells.layers.indices.map { k -> cells[k].movers.map { box ->
        StickySlot(box.id, page, box, level = 0f, isOwn = false, own = { stands?.boxOf(box, k) ?: Rect.Zero }) } }

    /** The cell as its box is painted: a row's colour that does not go with it is a layer of its own. */
    fun boxed(i: Int, cell: IRComponent): IRComponent =
        if (cells.hasGround(i)) cell.copy(properties = cell.properties.filterNot { it.type == "BackgroundColor" }) else cell

    /** A row's colour behind [cell], which goes with a cell that stands beside its place, but is under everything lifted. */
    fun ground(cell: IRComponent): Modifier = (if (KnownFloatContext.keyword(cell, "Position") != "RELATIVE") Modifier else
        PositionApplier.applyPosition(Modifier, PositionExtractor.extractPositionConfig(cell.properties.filter { it.type != "ZIndex" }.map { it.type to it.data })))
        .then(TableRowBoxes.paint(cell))

    /** Layer [k] of [cell], [content] with the modifier that moves it. */
    @Composable
    fun Layer(k: Int, cell: IRComponent, content: @Composable (Modifier) -> Unit) {
        val moved = slots[k].fold(Modifier as Modifier) { all, slot -> all.then(slot.modifier) }
        val turn = cells[k].turn
        val later = turn?.let { PaintedLater.Local.current?.of(it) }
        // The cell comes back to RenderComponent, which must not move or record it again.
        val held = slots[k].lastOrNull { it.id == cell.id } ?: remember(cell.id) { StickySlot(cell.id, page, null, 0f, isOwn = false) }
        CompositionLocalProvider(StickyPage.LocalHeld provides held, PaintedLater.Local provides if (later != null) null else PaintedLater.Local.current) {
            content(if (later == null) moved else moved.then(later.recording(turn, part = k)))
        }
    }

    companion object {
        /** Null for a table without a sticky part, or on a page without one. */
        @Composable
        fun of(grid: TableSpanGrid.Grid, fromRight: Boolean): StickyTracks? {
            val page = StickyPage.Local.current ?: return null
            return remember(page, grid, fromRight) { StickyCells.of(grid, page.plan, fromRight)?.let { StickyTracks(page, it) } }
        }
    }
}
