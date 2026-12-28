package com.styleconverter.runtime.layout.grid

// ── Wave 60 — the measuring half of a grid on a page ─────────────────────
//
// android-grid-auto-width-hugs: a grid is a block that fills; the older layout hugged its
// tracks unless the wire declared a width, and made every `fr` an `auto`. Here the grid
// takes the width that comes in, which on a page is its own (KnownWidth).
// android-grid-auto-row-align, grid-items-not-stretched: the height of an `auto` row is
// known only after its items; `align-items: normal` then stretches them into it, the
// other values place them in it. So the rows are asked first and the items measured
// after. A subtree that refuses the question is measured first and stands at its place.

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.columns.GapInterval
import com.styleconverter.runtime.columns.GridGapRules
import com.styleconverter.runtime.layout.IntrinsicChannel
import com.styleconverter.runtime.layout.RememberedSizes
import com.styleconverter.runtime.layout.grid.GridRenderer.PlacedItem
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class GridPage(
    val columns: GridTrackForms.Tracks,
    /** Columns that the items ask for beyond the written ones. */
    val columnCount: Int,
    val autoColumns: List<GridTrack>,
    val rows: List<GridTrack>,
    val autoRows: List<GridTrack>,
    val columnGap: Float,
    val rowGap: Float,
    val justify: GridContentDistribution.Justify,
    val align: GridContentDistribution.Justify,
    val stretchColumns: Boolean,
    val stretchRows: Boolean,
    val rtl: Boolean,
    /** The items on a grid of so many written columns; they may ask for more. */
    val place: (Int) -> List<PlacedItem>,
    /** The lines in the gaps, which need the tracks of the layout. */
    val rules: GridGapRules? = null,
)

/** [content] emits one node per item, in the order of [GridPage.place]. */
@Composable
internal fun GridPageLayout(page: GridPage, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = page.rules?.let { modifier.then(it.modifier) } ?: modifier, measurePolicy = RememberedSizes(GridPagePolicy(page)))
}

private class GridPagePolicy(private val page: GridPage) : MeasurePolicy {

    private fun ask(question: () -> Int): Float? = IntrinsicChannel.probe(
        "GridPageLayout", "css-grid-1 §11.5: an item without an intrinsic size adds nothing to its track.", question)?.toFloat()

    private fun columns(items: List<IntrinsicMeasurable>, room: Float?, px: Float, leastOnly: Boolean = false): Pair<List<Float>, List<PlacedItem>> {
        val written = page.columns.repeat?.writeOut(room, page.columnGap, items.size, px) ?: page.columns.list
        val explicit = maxOf(written.size, if (page.columns.repeat == null) page.columnCount else 1)
        val cells = page.place(explicit)
        // An item past the last written column adds columns (§8.5 step 3).
        val count = cells.maxOfOrNull { it.col + it.colSpan }?.coerceAtLeast(explicit) ?: explicit
        val tracks = List(count) { i -> written.getOrNull(i) ?: page.autoColumns[(i - written.size) % page.autoColumns.size] }
        val least = MutableList(count) { 0f }
        val widest = MutableList(count) { 0f }
        fun isContent(b: GridTrack.Bound) = b !is GridTrack.Bound.Px && (b !is GridTrack.Bound.Share || room == null)
        cells.forEachIndexed { i, cell ->
            val covered = cell.col until minOf(cell.col + cell.colSpan, count)
            if (covered.isEmpty() || covered.none { isContent(tracks[it].min) || isContent(tracks[it].max) || (tracks[it].fr > 0f && room == null) }) return@forEachIndexed
            val wide = ask { items[i].maxIntrinsicWidth(Constraints.Infinity) } ?: return@forEachIndexed
            val slim = if (tracks[covered.first].min == GridTrack.Bound.MaxContent) wide else minOf(wide, ask { items[i].minIntrinsicWidth(Constraints.Infinity) } ?: wide)
            if (covered.count() == 1) {
                least[covered.first] = maxOf(least[covered.first], slim)
                widest[covered.first] = maxOf(widest[covered.first], wide)
            } else {
                GridTrackSolver.spanned(least, tracks, covered, slim, page.columnGap)
                GridTrackSolver.spanned(widest, tracks, covered, wide, page.columnGap)
            }
        }
        return GridTrackSolver.sizes(tracks, least, if (leastOnly) least else widest, room, page.columnGap, px, page.stretchColumns) to cells
    }

    private fun total(sizes: List<Float>, gap: Float) = sizes.sum() + gap * (sizes.size - 1).coerceAtLeast(0)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        ceil(total(columns(measurables, null, density).first, page.columnGap)).toInt()

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        ceil(total(columns(measurables, null, density, leastOnly = true).first, page.columnGap)).toInt()

    // Without these two Compose runs [measure] for the answer.
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = tall(measurables, width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = tall(measurables, width)

    private fun IntrinsicMeasureScope.tall(measurables: List<IntrinsicMeasurable>, width: Int): Int {
        val at = Constraints(maxWidth = width)
        val across = across(measurables, at, density)
        return rows(across, at, density) { i -> ask { measurables[i].minIntrinsicHeight(across.w[i]) } ?: 0f }.height
    }

    /** The columns, and where every item stands in them. */
    private class Across(val width: Int, val cells: List<PlacedItem>, val x: IntArray, val w: IntArray, val tracks: List<GapInterval>)

    private fun across(items: List<IntrinsicMeasurable>, constraints: Constraints, px: Float): Across {
        val room = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else null
        val (columns, cells) = columns(items, room, px)
        val width = (room ?: ceil(total(columns, page.columnGap))).toInt().coerceIn(constraints.minWidth, constraints.maxWidth)
        val lefts = GridContentDistribution.trackOrigins(columns.map { it.toDouble() }, page.columnGap.toDouble(), width.toDouble(), page.justify, rtl = false)
        val x = IntArray(cells.size)
        val w = IntArray(cells.size) { i ->
            val last = minOf(cells[i].col + cells[i].colSpan, columns.size) - 1
            x[i] = lefts[cells[i].col].roundToInt()
            ((lefts[last] + columns[last]).roundToInt() - x[i]).coerceAtLeast(0)
        }
        return Across(width, cells, x, w, columns.mapIndexed { i, it -> GapInterval(lefts[i].toFloat(), lefts[i].toFloat() + it) })
    }

    private class Rows(val height: Int, val tops: List<Double>, val heights: List<Float>)

    /** The rows, for items of the height that [height] tells. */
    private fun rows(across: Across, constraints: Constraints, px: Float, height: (Int) -> Float): Rows {
        val cells = across.cells
        val rowCount = maxOf(page.rows.size, cells.maxOfOrNull { it.row + it.rowSpan } ?: 0, 1)
        val rows = List(rowCount) { r -> page.rows.getOrNull(r) ?: page.autoRows[(r - page.rows.size) % page.autoRows.size] }
        val tall = MutableList(rowCount) { 0f }
        cells.forEachIndexed { i, cell -> if (cell.rowSpan == 1) tall[cell.row] = maxOf(tall[cell.row], height(i)) }
        cells.forEachIndexed { i, cell -> if (cell.rowSpan > 1)
            GridTrackSolver.spanned(tall, rows, cell.row until cell.row + cell.rowSpan, height(i), page.rowGap) }
        val inner = if (constraints.hasFixedHeight) constraints.maxHeight.toFloat() else null
        var heights = GridTrackSolver.sizes(rows, tall, tall, inner, page.rowGap, px, page.stretchRows)
        // A least height of the box stretches the rows as a height would (§12.1).
        if (inner == null && total(heights, page.rowGap) < constraints.minHeight)
            heights = GridTrackSolver.sizes(rows, tall, tall, constraints.minHeight.toFloat(), page.rowGap, px, page.stretchRows)
        val all = (inner ?: maxOf(total(heights, page.rowGap), constraints.minHeight.toFloat())).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        return Rows(all, GridContentDistribution.trackOrigins(heights.map { it.toDouble() }, page.rowGap.toDouble(), all.toDouble(), page.align, rtl = false), heights)
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val across = across(measurables, constraints, density)
        val (cells, x, w) = Triple(across.cells, across.x, across.w)
        val asked = measurables.indices.map { i -> ask { measurables[i].minIntrinsicHeight(w[i]) } }
        val placed = measurables.indices.map { i ->
            if (asked[i] != null) null else measurables[i].measure(Constraints(minWidth = w[i], maxWidth = w[i])) }
        val down = rows(across, constraints, density) { i -> placed[i]?.height?.toFloat() ?: asked[i] ?: 0f }
        val (width, height) = across.width to down.height
        val (tops, heights) = down.tops to down.heights
        page.rules?.report(across.tracks, heights.mapIndexed { i, it -> GapInterval(tops[i].toFloat(), tops[i].toFloat() + it) }, cells, page.rtl)
        val y = IntArray(cells.size)
        val boxes = cells.mapIndexed { i, cell ->
            val last = cell.row + cell.rowSpan - 1
            y[i] = tops[cell.row].roundToInt()
            placed[i] ?: measurables[i].measure(Constraints.fixed(w[i], ((tops[last] + heights[last]).roundToInt() - y[i]).coerceAtLeast(0)))
        }
        return layout(width, height) {
            boxes.forEachIndexed { i, p -> p.place(if (page.rtl) width - x[i] - w[i] else x[i], y[i]) }
        }
    }
}
