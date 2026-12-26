package com.styleconverter.runtime.table

// Wave 59 (lane L9) — the column widths of a table that has less room, or more, than its
// cells want.
//
// The rule is css-tables-3 §3.9.3 as browsers have it. Four guesses, each wider than the one
// before: every column at its least width; the percentages; the declared widths; every column
// at its one-line width. A room between two guesses takes the same share of the difference in
// every column; room beyond the last one goes to the columns without a width, by their
// one-line widths.
//
// Pure: numbers in, numbers out, in any one unit. Twin of the iOS TableFittedColumns.swift.

object TableFittedColumns {

    /** What one column asks for: least, on one line, whether that is declared, and `width: 30%` as 30. */
    data class Want(val least: Double, val line: Double, val fixed: Boolean = false, val percent: Double? = null)

    /** The used width of every column. [room] is what they may take, [width] the declared table width without the gaps. */
    fun widths(columns: List<Want>, room: Double, width: Double?): List<Double> {
        val least = columns.map { it.least }
        val line = columns.map { maxOf(it.least, it.line) }
        // §3.9.1: an automatic table is as wide as its content, inside the room.
        val natural = if (columns.any { it.percent != null }) percentWidth(columns, line) else line.sum()
        val target = maxOf(width ?: minOf(natural, room), least.sum())
        val share = columns.map { c -> c.percent?.let { maxOf(c.least, target * it / 100) } }
        val guesses = listOf(
            least,
            columns.indices.map { share[it] ?: least[it] },
            columns.indices.map { share[it] ?: if (columns[it].fixed) line[it] else least[it] },
            columns.indices.map { share[it] ?: line[it] },
        )
        for ((small, large) in guesses.zipWithNext()) {
            val from = small.sum()
            val to = large.sum()
            if (target >= to) continue
            val part = maxOf(0.0, target - from) / (to - from)
            return small.zip(large) { a, b -> a + (b - a) * part }
        }
        return widened(guesses.last(), columns, target)
    }

    /** Room beyond the last guess: for the automatic columns, else the declared, else all. */
    private fun widened(widths: List<Double>, columns: List<Want>, target: Double): List<Double> {
        val lack = target - widths.sum()
        if (lack <= 0) return widths
        val open = columns.indices.filter { !columns[it].fixed && columns[it].percent == null }
            .ifEmpty { columns.indices.filter { columns[it].percent == null } }
            .ifEmpty { columns.indices.toList() }
        val sum = open.sumOf { widths[it] }
        return widths.mapIndexed { c, w ->
            if (c !in open) w else w + if (sum > 0) lack * w / sum else lack / open.size
        }
    }

    /** The width at which every percentage column holds its line, and the others the rest. */
    private fun percentWidth(columns: List<Want>, line: List<Double>): Double {
        var widest = 0.0
        var percent = 0.0
        var rest = 0.0
        columns.forEachIndexed { i, column ->
            val p = column.percent
            if (p == null || p <= 0) { rest += line[i]; return@forEachIndexed }
            widest = maxOf(widest, line[i] * 100 / p)
            percent += p
        }
        // All 100 % are given away: whatever else there is asks for the whole room.
        if (percent >= 100) return if (rest > 0) Double.MAX_VALUE else widest
        return maxOf(widest, rest * 100 / (100 - percent))
    }

    /**
     * The columns' wants from the cells' one-line widths and least widths. A spanning cell widens
     * the columns it covers (§3.9.2, TableSpanGrid.columnWidths).
     */
    fun columns(grid: TableSpanGrid.Grid, natural: List<Double>, least: List<Double>, spacing: Double): List<Want> {
        val plain = grid.copy(tableWidth = null)
        val min = TableSpanGrid.columnWidths(plain, least, spacing)
        val line = TableSpanGrid.columnWidths(plain, natural.zip(least, ::maxOf), spacing)
        val fixed = BooleanArray(grid.cols)
        val percent = arrayOfNulls<Double>(grid.cols)
        for (cell in grid.cells) if (cell.colSpan == 1) {
            if (cell.fixedWidth) fixed[cell.col] = true
            cell.percent?.let { percent[cell.col] = maxOf(percent[cell.col] ?: 0.0, it) }
        }
        return List(grid.cols) { Want(min[it], line[it], fixed[it], percent[it]) }
    }
}
