package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.table.CollapsedBorderConflict
import com.styleconverter.runtime.table.CollapsedTableGeometry
import com.styleconverter.runtime.table.TableBoxTree
import com.styleconverter.runtime.table.TableCaptionWrapper
import com.styleconverter.runtime.table.TableContentsFixup
import com.styleconverter.runtime.table.TableSpanGrid

/**
 * Wave 63: what a table with a sticky part is, before it is drawn. Pure. Rows and row groups have no box of their own
 * in this runtime: on the tracks of TableSpanLayout each of their cells moves (StickyCells), on the older path a row does.
 */
internal class StickyTable private constructor(
    /** Its cells stand on tracks; else each row is laid out alone. */
    val hasTracks: Boolean,
    /** What of the table's box (with its caption) no part may enter, in css px. */
    val edges: Edges,
    /** The track that gives a cell its colour, by the id of the cell; a cell with a colour of its own is not in it. */
    val grounds: Map<String, String>,
) {
    /** In css px. */
    data class Edges(val top: Double = 0.0, val right: Double = 0.0, val bottom: Double = 0.0, val left: Double = 0.0)

    companion object {
        private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)

        fun isTrack(c: IRComponent) = role(c).let { it == TableBoxTree.Role.ROW || it == TableBoxTree.Role.ROW_GROUP }

        /** How many rows [track] has, itself or in it. */
        fun rows(track: IRComponent): Int = if (role(track) == TableBoxTree.Role.ROW) 1 else
            track.children.orEmpty().count { KnownFloatContext.keyword(it, "Display") != "NONE" }

        fun of(table: IRComponent): StickyTable {
            // The way RenderComponent goes with a table.
            val whole = TableCaptionWrapper.resolve(TableContentsFixup.resolve(StickyInFlow.rewrite(listOf(table)).single()))
            val box = whole.children.orEmpty().firstOrNull { it.id == table.id + TableCaptionWrapper.GRID }
            val drawn = CollapsedBorderConflict.resolve(CollapsedTableGeometry.withHalvedOwnBorder(box ?: whole))
            val grid = TableSpanGrid.of(drawn)
            // Without a caption the content box of the table is asked, which has neither border nor padding.
            var edges = if (box == null) Edges() else edges(drawn)
            // Of a line that cells share, one half belongs to the table (CSS 2.1 §17.6.2); here a cell draws all of it.
            if (grid != null && grid.resolved) edges = plus(edges, StickyLines.of(grid, KnownFloatContext.keyword(drawn, "Direction") == "RTL").outer)
            else CollapsedTableGeometry.overlapPx(drawn).takeIf { it > 0.0 }?.let { edges = plus(edges, Edges(it / 2, it / 2, it / 2, it / 2)) }
            return StickyTable(grid != null, edges, grounds(table))
        }

        private fun plus(a: Edges, b: Edges) = Edges(a.top + b.top, a.right + b.right, a.bottom + b.bottom, a.left + b.left)

        /** Border and padding of [box]. */
        fun edges(box: IRComponent): Edges {
            fun px(type: String) = ValueExtractors.extractDp(box.properties.lastOrNull { it.type == type }?.data)?.value?.toDouble() ?: 0.0
            fun edge(side: String) = px("Padding$side") + if ((KnownFloatContext.keyword(box, "Border${side}Style") ?: "NONE") in setOf("NONE", "HIDDEN")) 0.0 else px("Border${side}Width")
            return Edges(edge("Top"), edge("Right"), edge("Bottom"), edge("Left"))
        }

        /** The colour behind a cell is the cell's, else its row's, else its group's (CSS 2.1 §17.5.1), and moves with that box. */
        private fun grounds(table: IRComponent): Map<String, String> = buildMap {
            fun row(row: IRComponent, group: IRComponent?) {
                val from = listOfNotNull(row, group).firstOrNull(::hasColour) ?: return
                row.children.orEmpty().filterNot(::hasColour).forEach { put(it.id, from.id) }
            }
            table.children.orEmpty().forEach { c ->
                if (role(c) == TableBoxTree.Role.ROW) row(c, null)
                else if (role(c) == TableBoxTree.Role.ROW_GROUP) c.children.orEmpty().forEach { row(it, c) }
            }
        }

        /** One that cannot be read (`currentColor`) is one. */
        private fun hasColour(c: IRComponent) = c.properties.lastOrNull { it.type == "BackgroundColor" }
            ?.let { (ValueExtractors.extractColor(it.data)?.alpha ?: 1f) > 0f } ?: false

        /** Does an absolute box count from [track]? It has no box here, so the absolute one would lose its corner. One in a box that
         *  holds absolute ones itself, placed or transformed, does not (css-position-3 §2.1, css-transforms-1 §3). */
        fun holdsAbsolute(track: IRComponent): Boolean = track.children.orEmpty().any { c ->
            when (KnownFloatContext.keyword(c, "Position")) {
                "ABSOLUTE", "FIXED" -> true
                "RELATIVE", "STICKY" -> false
                else -> !OutOfFlowContainingBlock.establishes(c.properties) && !TransformContainingBlock.establishes(c.properties) && holdsAbsolute(c)
            }
        }
    }
}

/**
 * How far the box of a cell with collapsed borders lies inside or outside its track: CSS gives each neighbour half of a
 * line (CSS 2.1 §17.6.2). [starts]: the lines between the columns from the first one on, which is right in a table [fromRight].
 */
internal class StickyLines private constructor(private val tops: DoubleArray, private val starts: DoubleArray, fromRight: Boolean) {
    /** The outer halves, which are the table's border. */
    val outer = StickyTable.Edges(tops.first(), if (fromRight) starts.first() else starts.last(), tops.last(), if (fromRight) starts.last() else starts.first())

    /** What to take off the area of the rows [rows] and columns [cols], `left` being the first column's side;
     *  negative: the box begins on the line of its neighbour. */
    fun inside(rows: IntRange, cols: IntRange) = StickyTable.Edges(
        top = if (rows.first == 0) tops[0] else -tops[rows.first], bottom = tops[rows.last + 1],
        left = if (cols.first == 0) starts[0] else -starts[cols.first], right = starts[cols.last + 1])

    companion object {
        /** From a table whose lines are found: each belongs whole to the cell above or before it, the first ones to the first cells. */
        fun of(grid: TableSpanGrid.Grid, fromRight: Boolean): StickyLines {
            val tops = DoubleArray(grid.rows + 1); val starts = DoubleArray(grid.cols + 1)
            grid.cells.forEach { c ->
                fun half(side: String) = (ValueExtractors.extractDp(c.component.properties.lastOrNull { it.type == "Border${side}Width" }?.data)?.value?.toDouble() ?: 0.0) / 2
                if (c.row == 0) tops[0] = maxOf(tops[0], half("Top"))
                if (c.col == 0) starts[0] = maxOf(starts[0], half(if (fromRight) "Right" else "Left"))
                (c.row + c.rowSpan).let { tops[it] = maxOf(tops[it], half("Bottom")) }
                (c.col + c.colSpan).let { starts[it] = maxOf(starts[it], half(if (fromRight) "Left" else "Right")) }
            }
            return StickyLines(tops, starts, fromRight)
        }
    }
}
