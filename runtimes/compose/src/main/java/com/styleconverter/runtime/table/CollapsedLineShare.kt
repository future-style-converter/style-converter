package com.styleconverter.runtime.table

// Wave 63 — how wide a column is for CSS, and how wide its track is.
//
// A cell of a collapsed table ends in the middle of its lines (CSS 2.1 §17.6.2). The tracks give each line whole to the
// cell before it, and the outer one whole to the first cell (CollapsedBorderConflict). So the first track holds a whole
// line more than its column. The room of the table is shared out between the columns: shared out between the tracks, the
// first one got too much of it, and every line after it stood too far right.
// Pure. Twin: CollapsedLineShare.swift.

internal object CollapsedLineShare {

    /**
     * Per track what it holds beside its column, css px: half the line at its end, and at its start half the outer line,
     * or less the half that the track before it holds. The sum is the half of both outer lines, which belongs to the table.
     * @param rightToLeft the first column stands on the right (MirroredTable).
     */
    fun of(grid: TableSpanGrid.Grid, rightToLeft: Boolean = false): List<Double> {
        if (!grid.resolved) return List(grid.cols) { 0.0 }
        val (first, last) = if (rightToLeft) "Right" to "Left" else "Left" to "Right"
        fun px(cell: TableSpanGrid.Cell, side: String) = CollapsedBorderConflict.edge(cell.component, side)?.takeIf { it.style != "NONE" }?.px ?: 0.0
        val ends = DoubleArray(grid.cols)
        var start = 0.0
        for (cell in grid.cells) {
            val end = cell.col + cell.colSpan - 1
            ends[end] = maxOf(ends[end], px(cell, last))
            if (cell.col == 0) start = maxOf(start, px(cell, first))
        }
        return ends.mapIndexed { c, end -> (end + if (c == 0) start else -ends[c - 1]) / 2 }
    }

    /**
     * Per cell how far it stands inside its tracks at both ends of its row, css px. The outer lines of all rows have one
     * middle, and the widest makes the room (CSS 2.1 §17.6.2): beside a thicker one a cell ends in half the difference.
     */
    fun outerGaps(grid: TableSpanGrid.Grid, rightToLeft: Boolean = false): List<Pair<Double, Double>> {
        if (!grid.resolved) return List(grid.cells.size) { 0.0 to 0.0 }
        val (first, last) = if (rightToLeft) "Right" to "Left" else "Left" to "Right"
        fun line(cell: TableSpanGrid.Cell, side: String) = CollapsedBorderConflict.edge(cell.component, side)?.takeIf { it.style != "NONE" }?.px ?: 0.0
        fun isLast(cell: TableSpanGrid.Cell) = cell.col + cell.colSpan == grid.cols
        val start = grid.cells.filter { it.col == 0 }.maxOfOrNull { line(it, first) } ?: 0.0
        val end = grid.cells.filter(::isLast).maxOfOrNull { line(it, last) } ?: 0.0
        return grid.cells.map { cell ->
            (if (cell.col == 0) (start - line(cell, first)) / 2 else 0.0) to (if (isLast(cell)) (end - line(cell, last)) / 2 else 0.0) }
    }

    /** [want] without [px] of lines that belong to others. */
    fun less(want: TableFittedColumns.Want, px: Double) = want.copy(least = (want.least - px).coerceAtLeast(0.0), line = (want.line - px).coerceAtLeast(0.0))
}
