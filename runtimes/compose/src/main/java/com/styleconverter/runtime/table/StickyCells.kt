package com.styleconverter.runtime.table

import androidx.compose.ui.geometry.Rect
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.position.StickyBox
import com.styleconverter.runtime.layout.position.StickyLines
import com.styleconverter.runtime.layout.position.StickyPaint
import com.styleconverter.runtime.layout.position.StickyPlan
import com.styleconverter.runtime.table.TableCellLayers.Layer
import com.styleconverter.runtime.table.TableCellLayers.Part

/**
 * Wave 63: a table on tracks with sticky cells, rows or row groups: which of its layers move, and in which order the
 * table is painted (CSS 2.2 appendix E, css-position-3 §3.4). A sticky part is positioned, so it is painted after
 * everything plain, the collapsed lines too, one cell after the other: a later header covers the text of an earlier one.
 * The collapsed lines themselves stay in the table, as in browsers. Pure; TableSpanLayout draws it.
 */
internal class StickyCells private constructor(
    private val grid: TableSpanGrid.Grid,
    private val steps: List<Step>,
    private val lines: StickyLines?,
    private val fromRight: Boolean,
) {
    /** One layer: the sticky boxes that move it, the outermost first, and the box whose turn in the page's paint order
     *  it has; null for one that is painted with the table. */
    class Step(val layer: Layer, val movers: List<StickyBox>, val turn: String?)

    /** Back to front. */
    val layers: List<Layer> = steps.map { it.layer }
    operator fun get(layer: Int): Step = steps[layer]

    private val standing = steps.filter { it.turn != null }.mapTo(HashSet()) { it.layer.cell }
    private val apart = steps.filter { it.layer.part == Part.GROUND }.mapTo(HashSet()) { it.layer.cell }

    /** Is cell [i] painted by itself? */
    fun standsAlone(i: Int): Boolean = i in standing

    /** Has the colour behind cell [i] a layer of its own, because it does not go with the cell? */
    fun hasGround(i: Int): Boolean = i in apart

    /** The whole area of cell [i] on the tracks. */
    fun areaOf(i: Int, area: (IntRange, IntRange) -> Rect): Rect = grid.cells[i].let {
        area(it.row until it.row + it.rowSpan, it.col until it.col + it.colSpan) }

    /** The border box of cell [i]. [area]: rows and columns to where they stand, [px]: of one css px. */
    fun boxOf(i: Int, px: Float, area: (IntRange, IntRange) -> Rect): Rect = grid.cells[i].let {
        inside(it.row until it.row + it.rowSpan, it.col until it.col + it.colSpan, px, area) }

    private val gaps = CollapsedLineShare.outerGaps(grid, fromRight)

    /** What cell [i] draws in: its area without the room beside a thicker outer line of another row. */
    fun cellOf(i: Int, px: Float, area: (IntRange, IntRange) -> Rect): Rect = areaOf(i, area).let {
        Rect(it.left + gaps[i].first.toFloat() * px, it.top, it.right - gaps[i].second.toFloat() * px, it.bottom) }

    /** What the colour of a cell that is painted by itself covers: collapsed lines stay in the table, whole, so it ends
     *  at them (its padding box); it would hide the half of each that lies in its border box. */
    fun colourOf(i: Int, px: Float, area: (IntRange, IntRange) -> Rect): Rect {
        val whole = cellOf(i, px, area)
        if (lines == null) return whole
        fun line(side: String) = (CollapsedBorderConflict.edge(grid.cells[i].component, side)?.px ?: 0.0).toFloat() * px
        val (start, end) = if (fromRight) "Right" to "Left" else "Left" to "Right"
        return Rect(whole.left + line(start), whole.top + line("Top"), whole.right - line(end), whole.bottom - line("Bottom"))
    }

    /** That of the sticky [box] round cell [i]: all cells of a row or a group ask for the same one, so they stop together. */
    fun boxOf(box: StickyBox, i: Int, px: Float, area: (IntRange, IntRange) -> Rect): Rect {
        val row = grid.cells[i].row
        val rows = grid.bands.groups.firstOrNull { it.box.id == box.id }?.range ?: (row..row).takeIf { grid.bands.rows[row].box.id == box.id }
        return if (rows == null) boxOf(i, px, area) else inside(rows, 0 until grid.cols, px, area)
    }

    private fun inside(rows: IntRange, cols: IntRange, px: Float, area: (IntRange, IntRange) -> Rect): Rect {
        val whole = area(rows, cols)
        val off = lines?.inside(rows, cols) ?: return whole
        return Rect(whole.left + off.left.toFloat() * px, whole.top + off.top.toFloat() * px,
            whole.right - off.right.toFloat() * px, whole.bottom - off.bottom.toFloat() * px)
    }

    /** One box of a cell that is painted by itself: its level, and the first cell in it for the document order. */
    private class Turn(val id: String, val level: Float, val first: Int)

    /** Cell [index] with the boxes it stands in, [around]: its group, its row and itself. [ground]: how many of them hold its colour. */
    private class Seat(val index: Int, val around: List<IRComponent>, val turns: List<Turn>, plan: StickyPlan) {
        private val ground = plan.grounds(around.last().id)?.let { from -> around.indexOfFirst { it.id == from } + 1 } ?: around.size
        val movers = around.mapNotNull { plan.boxes[it.id] }
        val groundMovers = around.take(ground).mapNotNull { plan.boxes[it.id] }
        /** The colour is a track's and is painted with that, not at the turn of the cell. */
        val splits = groundMovers.size < movers.size || ground < around.size && turns.any { it.id == around.last().id }
        val groundTurns = around.take(ground).any { box -> turns.any { it.id == box.id } }
        val holds = around.last().id in plan.areas
        val isOne = turns.any { it.id == around.last().id } && CellAsOneBox.isOne(around.last())
    }

    companion object {
        /** Null for a table without a sticky part, a sticky box in a cell and a cell that is drawn at its turn (StickyTurns). [fromRight]: its first column is the right one. */
        fun of(grid: TableSpanGrid.Grid, plan: StickyPlan, fromRight: Boolean): StickyCells? {
            val seats = seats(grid, plan)
            if (seats.all { seat -> seat.movers.isEmpty() && !seat.holds && seat.around.none { it.id in plan.later } }) return null
            val steps = mutableListOf<Step>()
            fun add(part: Part, seat: Seat, movers: List<StickyBox>, turn: String?) { steps += Step(Layer(part, seat.index), movers, turn) }
            fun lift(alone: List<Seat>) = alone.groupBy { it.turns.first().id }.forEach { (turn, inIt) ->
                // The colour of a sticky row under all its cells, also under one that moves in it.
                inIt.filter { it.splits && it.groundTurns }.forEach { add(Part.GROUND, it, it.groundMovers, turn) }
                inIt.forEach {
                    if (it.holds) add(Part.AREA, it, it.movers, turn)
                    if (it.isOne) add(Part.WHOLE, it, it.movers, turn) else {
                        add(Part.BOX, it, it.movers, turn)
                        add(Part.CONTENT, it, it.movers, turn)
                    }
                }
            }
            val (alone, plain) = seats.partition { it.turns.isNotEmpty() }
            val sorted = alone.sortedWith(ORDER)
            lift(sorted.filter { it.turns.first().level < 0f })
            TableCellLayers.order(grid).forEach { (part, i) ->
                val seat = seats[i]
                if (part == Part.LINES) add(part, seat, emptyList(), null)
                else if (seat in plain) {
                    if (part == Part.BOX && seat.holds) add(Part.AREA, seat, emptyList(), null)
                    add(part, seat, emptyList(), null)
                } else if (part == Part.BOX && seat.splits && !seat.groundTurns) add(Part.GROUND, seat, emptyList(), null)
            }
            lift(sorted.filter { it.turns.first().level >= 0f })
            return StickyCells(grid, steps, if (grid.resolved) StickyLines.of(grid, fromRight) else null, fromRight)
        }

        private fun seats(grid: TableSpanGrid.Grid, plan: StickyPlan): List<Seat> {
            val first = HashMap<String, Int>()
            return grid.cells.mapIndexed { i, cell ->
                val group = grid.bands.groups.firstOrNull { cell.row in it.range }?.box
                val around = listOfNotNull(group, grid.bands.rows[cell.row].box, cell.component)
                around.forEach { first.putIfAbsent(it.id, i) }
                Seat(i, around, around.mapNotNull { box ->
                    // A track has lost its `z-index` with its `position` (StickyInFlow): the plan still has it.
                    val level = plan.levels[box.id] ?: StickyPaint.level(box)
                    if (level != 0f || box.id in plan.boxes) Turn(box.id, level, first.getValue(box.id)) else null
                }, plan)
            }
        }

        /** By the outermost box that is painted by itself, then inside it; one that is not comes at level 0. */
        private val ORDER = Comparator<Seat> { a, b ->
            for (depth in 0 until maxOf(a.turns.size, b.turns.size)) {
                val (x, y) = a.turns.getOrNull(depth) to b.turns.getOrNull(depth)
                val by = compareValues(x?.level ?: 0f, y?.level ?: 0f).takeIf { it != 0 } ?: compareValues(x?.first ?: a.index, y?.first ?: b.index)
                if (by != 0) return@Comparator by
            }
            compareValues(a.index, b.index)
        }
    }
}
