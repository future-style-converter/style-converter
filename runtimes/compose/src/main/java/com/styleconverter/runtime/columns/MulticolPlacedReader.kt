// Wave 59 lane L1 — from the document to the strip of MulticolPlacedBoxes.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolPlacedBoxes.Axes
import com.styleconverter.runtime.columns.MulticolPlacedBoxes.Placed
import com.styleconverter.runtime.columns.MulticolPlacedBoxes.Refused
import com.styleconverter.runtime.columns.MulticolPlacedBoxes.Spanner
import com.styleconverter.runtime.columns.MulticolPlacedBoxes.Strip
import com.styleconverter.runtime.core.ir.IRComponent
import kotlin.math.abs
import kotlin.math.roundToInt
import com.styleconverter.runtime.columns.MulticolPlacedValues as Values

/**
 * The list of admitted properties is an ALLOW-list: what nobody thought of
 * keeps the old path. SwiftUI twin: MulticolPlacedReader.swift.
 */
internal class MulticolPlacedReader private constructor(private val axes: Axes) {

    /** The padding box that `top: 0` and its like count from. */
    private data class Holder(
        val start: Double, val room: Double, val line: Double, val width: Double,
        /** How many spanners stand before it. */
        val run: Int
    )

    /** What a box knows of the boxes around it. */
    private data class Around(
        /** The containing blocks of absolute and of fixed boxes; null: outside the columns. */
        val absolute: Holder? = null, val fixed: Holder? = null,
        /** Only plain blocks around it, so a spanner may split them (css-multicol-1 §6). */
        val splits: Boolean = true,
        /** The box is a grid item. */
        val isItem: Boolean = false
    ) {
        /** The containing block of an absolute box. */
        fun holder(v: Values): Holder? = if (v.word("Position") == "FIXED") fixed else absolute
    }

    private class Laid(val size: Double, val flow: List<Placed>, val above: List<Placed>)

    private val spanners = ArrayList<Spanner>()
    private val bands = ArrayList<Pair<Double, Double>>()
    private var overflows = false
    private val runs = MulticolPlacedRuns()

    /**
     * [c] with its content. [start] and [line] are the corner of its margin box in
     * flow, or the static place of an absolute box; [width] is the room it has.
     */
    private fun box(c: IRComponent, start: Double, line: Double, width: Double, around: Around): Laid {
        val v = Values(c.properties)
        val isGrid = v.word("Display") == "GRID"
        v.types.filter {
            it !in KNOWN && !(v.isAbsolute && it in ABSOLUTE_ONLY) &&
                !(isGrid && it in MulticolPlacedGrid.CONTAINER) && !(around.isItem && it in MulticolPlacedGrid.ITEM)
        }.minOrNull()?.let { throw Refused("${c.name}: $it") }
        plain(c, v, setOf(null, "BLOCK", "GRID"))
        if (v.has("WritingMode") && v.word("WritingMode") != axes.word) throw Refused("${c.name}: writing mode")
        if (v.has("ZIndex") && v.word("ZIndex") != "AUTO") throw Refused("${c.name}: z-index")
        if (!v.transformIsIdentity()) throw Refused("${c.name}: transform")

        val size = blockPx(c, v)
        val lineBands = v.bandPx(axes.lineStart) + v.bandPx(axes.lineEnd)
        val own = v.px(axes.lineSize) ?: v.px("InlineSize") ?: (if (v.isAbsolute) null else width - lineBands -
            (v.px("Margin${axes.lineStart}") ?: 0.0) - (v.px("Margin${axes.lineEnd}") ?: 0.0))
        if (own == null || own < 0) throw Refused("${c.name}: width")
        val blockBands = v.bandPx(axes.blockStart) + v.bandPx(axes.blockEnd)
        val full = size + blockBands
        val fullWidth = own + lineBands
        val (top, left) = corner(c, v, start, line, full, fullWidth, around)
        if (top < -EPS) throw Refused("${c.name}: above the first column")
        if (v.isAbsolute) around.holder(v)?.let { runs.hang(c.name, top, top + full, it.run..spanners.size) }

        val flow = ArrayList<Placed>()
        val above = ArrayList<Placed>()
        if (v.has("BackgroundColor") || v.has("BackgroundImage") || SIDES.any { v.borderPx(it) > 0 })
            flow += Placed(c, top, top + full, left, fullWidth)
        val lead = v.bandPx(axes.blockStart)
        val innerLine = left + v.bandPx(axes.lineStart)
        val children = c.children.orEmpty().filter { it._tag != "br" }   // a line without ink
        if (blockBands > 0 && children.isNotEmpty()) {
            bands += top to top + lead
            bands += top + lead + size to top + full
        }
        val holder = Holder(top + v.borderPx(axes.blockStart),
            full - v.borderPx(axes.blockStart) - v.borderPx(axes.blockEnd),
            left + v.borderPx(axes.lineStart), fullWidth - v.borderPx(axes.lineStart) - v.borderPx(axes.lineEnd),
            spanners.size)
        val inside = Around(
            absolute = if (v.isPositioned) holder else around.absolute,
            fixed = if (v.isTransformed) holder else around.fixed,
            splits = around.splits && blockBands == 0.0 && !v.isAbsolute && !isGrid, isItem = isGrid)

        if (isGrid && (axes.vertical || blockBands > 0)) throw Refused("${c.name}: this grid")
        val cells = if (isGrid) MulticolPlacedGrid.cells(v, children) else emptyList()
        var next = top + lead
        val spannersBefore = spanners.size
        children.forEachIndexed { index, child ->
            val laid = if (isGrid) {
                // An absolute item hangs on its area (css-grid-1 §9).
                val cell = cells[index]
                val area = Holder(top + cell.y, cell.height, innerLine + cell.x, cell.width, holder.run)
                box(child, area.start, area.line, cell.width, inside.copy(
                    absolute = if (v.isPositioned) area else inside.absolute,
                    fixed = if (v.isTransformed) area else inside.fixed))
            } else {
                if (spans(child, inside, next)) return@forEachIndexed
                box(child, next, innerLine, own, inside).also { next += it.size }
            }
            if (Values(child.properties).isPositioned) above += laid.flow + laid.above
            else { flow += laid.flow; above += laid.above }
        }
        val spare = top + lead + size - next
        if (spare < -EPS) overflows = true
        // Whether a spanner counts for a declared height is not known here.
        if (spanners.size > spannersBefore && abs(spare) > EPS) throw Refused("${c.name}: height around a spanner")
        return Laid(if (v.isAbsolute) 0.0 else full, flow, above)
    }

    /** The corner (block, line) of the border box. */
    private fun corner(
        c: IRComponent, v: Values, start: Double, line: Double, full: Double, width: Double, around: Around
    ): Pair<Double, Double> {
        val before = v.px("Margin${axes.blockStart}") ?: 0.0
        val after = v.px("Margin${axes.blockEnd}") ?: 0.0
        val left = v.px("Margin${axes.lineStart}") ?: 0.0
        val right = v.px("Margin${axes.lineEnd}") ?: 0.0
        if (!v.isAbsolute) {
            // Margins on the block axis collapse and are cut off at a column edge.
            if (before != 0.0 || after != 0.0) throw Refused("${c.name}: block margin")
            when (v.word("Position")) {
                null, "STATIC" -> {}
                // A moved box breaks at its flow place and paints at another.
                "RELATIVE" -> if (SIDES.any { (v.px(it) ?: 0.0) != 0.0 }) throw Refused("${c.name}: moved")
                else -> throw Refused("${c.name}: position")
            }
            return start to line + left
        }
        val holder = around.holder(v)
            ?: throw Refused("${c.name}: containing block outside the columns")
        // CSS 2.1 §10.6.4: with a px size the start inset wins; without any the box stays at its static place.
        val block = v.px(axes.blockStart)?.let { holder.start + it + before }
            ?: v.px(axes.blockEnd)?.let { holder.start + holder.room - it - after - full } ?: (start + before)
        val inline = v.px(axes.lineStart)?.let { holder.line + it + left }
            ?: v.px(axes.lineEnd)?.let { holder.line + holder.width - it - right - width } ?: (line + left)
        return block to inline
    }

    /** The content size on the block axis: declared, or what the children in flow take. */
    private fun blockPx(c: IRComponent, v: Values): Double {
        (v.px(axes.blockSize) ?: v.px("BlockSize"))?.let { return it }
        if (v.isAbsolute || v.word("Display") == "GRID") throw Refused("${c.name}: height")
        return c.children.orEmpty().sumOf { child ->
            val w = Values(child.properties)
            if (w.isAbsolute || w.word("ColumnSpan") == "ALL") 0.0
            else blockPx(child, w) + w.bandPx(axes.blockStart) + w.bandPx(axes.blockEnd)
        }
    }

    /**
     * Takes [c] when it is a spanner (css-multicol-1 §6). It stands between the
     * columns, so it has no place in the strip.
     */
    private fun spans(c: IRComponent, around: Around, at: Double): Boolean {
        val v = Values(c.properties)
        if (v.word("ColumnSpan") != "ALL" || v.isAbsolute) return false
        v.types.filter { it !in KNOWN }.minOrNull()?.let { throw Refused("${c.name}: $it") }
        plain(c, v)
        val size = v.px(axes.blockSize)
        val width = v.px(axes.lineSize)
        if (!around.splits || !c.children.isNullOrEmpty() || v.isPositioned || size == null || width == null ||
            SIDES.any { (v.px("Margin$it") ?: 0.0) != 0.0 }) throw Refused("${c.name}: this spanner")
        spanners += Spanner(c, at, size + v.bandPx(axes.blockStart) + v.bandPx(axes.blockEnd),
            width + v.bandPx(axes.lineStart) + v.bandPx(axes.lineEnd))
        return true
    }

    companion object {
        private const val EPS = 1e-6

        /** `font-size: medium`. */
        private const val DEFAULT_FONT_PX = 16.0

        private val SIDES = listOf("Top", "Right", "Bottom", "Left")
        private val PARTS = listOf("Width", "Style", "Color")
        private val LOGICAL_BORDERS = listOf("BlockStart", "BlockEnd", "InlineStart", "InlineEnd")
            .flatMap { edge -> PARTS.map { "Border$edge$it" } }.toSet()

        /** What a piece paints. */
        val PAINT = SIDES.flatMap { side -> PARTS.map { "Border$side$it" } }.toSet() +
            setOf("BackgroundColor", "BackgroundImage", "Color")

        /** Values that change nothing about a box without text. */
        private val INERT = setOf("FontSize", "FontFamily", "FontWeight", "FontStyle", "LineHeight", "TextAlign",
            "WhiteSpace", "AnchorName", "PositionAnchor")
        private val KNOWN = PAINT + INERT + LOGICAL_BORDERS + SIDES +
            SIDES.flatMap { listOf("Padding$it", "Margin$it") } + setOf(
            "Width", "Height", "InlineSize", "BlockSize", "BoxSizing", "Display", "Position", "Transform",
            "OverflowX", "OverflowY", "WritingMode", "ColumnSpan", "ZIndex")
        private val CONTAINER = KNOWN + setOf("ColumnCount", "ColumnGap", "RowGap", "ColumnFill")

        /** Self-alignment is used up when an absolute box has px insets and a px size. */
        private val ABSOLUTE_ONLY = setOf("AlignSelf", "JustifySelf")

        /** Is an absolute box below [box]? One directly in the container hangs on a box outside the columns. */
        fun holdsAbsolute(box: IRComponent): Boolean = box.children.orEmpty().any {
            Values(it.properties).isAbsolute || holdsAbsolute(it)
        }

        /**
         * An absolute block whose lines run vertically, with content in flow. Its
         * blocks go across (css-writing-modes-4 §3.1): the strip of ONE column, and
         * the runtime's own block flow does not turn it (anchor-position-multicol-008).
         */
        fun isAbsoluteVerticalBlock(box: IRComponent): Boolean {
            val v = Values(box.properties)
            return v.isAbsolute && !v.has("ColumnCount") && !v.has("ColumnWidth") &&
                v.word("WritingMode") in setOf("VERTICAL_RL", "VERTICAL_LR") &&
                box.children.orEmpty().any { !Values(it.properties).isAbsolute }
        }

        fun strip(container: IRComponent, inherited: Set<String>): Strip {
            val v = Values(container.properties)
            v.types.filter { it !in CONTAINER && it !in inherited }.minOrNull()?.let { throw Refused("container: $it") }
            plain(container, v)
            val axes = when (v.word("WritingMode")) {
                null, "HORIZONTAL_TB" -> Axes()
                "VERTICAL_LR" -> Axes(vertical = true)
                "VERTICAL_RL" -> Axes(vertical = true, reversed = true)
                else -> throw Refused("container: writing mode")
            }
            if (v.word("Direction") !in setOf(null, "LTR")) throw Refused("container: direction")
            // Without columns the box is one column that never breaks.
            val single = !v.has("ColumnCount")
            val count = (if (single) 1.0 else Values.number(v.data("ColumnCount")))?.takeIf { it >= 1 }
                ?: throw Refused("no column-count")
            val room = v.px(axes.blockSize) ?: throw Refused("container: size")
            val line = v.px(axes.lineSize) ?: throw Refused("container: size")
            // `normal` is 1em in a multicol container (css-align-3 §8).
            val gap = v.px("ColumnGap") ?: v.px("FontSize") ?: DEFAULT_FONT_PX
            val empty = Strip(axes, room, line, count.roundToInt(), gap, single || v.word("ColumnFill") == "AUTO",
                0.0, emptyList(), emptyList(), emptyList(), emptyList(), breaks = !single)
            val reader = MulticolPlacedReader(axes)
            val flow = ArrayList<Placed>()
            val above = ArrayList<Placed>()
            var length = 0.0
            for (child in container.children.orEmpty()) {
                val w = Values(child.properties)
                // An absolute child of the container is not in its columns: the container places it.
                if (w.isAbsolute || reader.spans(child, Around(), length)) continue
                val laid = reader.box(child, length, 0.0, empty.columnPx, Around())
                length += laid.size
                if (w.isPositioned) above += laid.flow else flow += laid.flow
                above += laid.above
            }
            if (single && (length > room + EPS || reader.spanners.isNotEmpty() || above.isNotEmpty()))
                throw Refused("more than one plain column")
            reader.runs.check(reader.spanners.map { it.at })
            // Content out of a box of a declared height: known where nothing is balanced.
            if (reader.overflows && (!empty.fillAuto || reader.spanners.isNotEmpty())) throw Refused("overflow")
            return empty.copy(lengthPx = length, flow = flow, above = above, spanners = reader.spanners, bands = reader.bands)
        }

        /** Nothing generated, conditional, clipped or written. */
        private fun plain(c: IRComponent, v: Values, displays: Set<String?> = setOf(null, "BLOCK")) {
            if (c.pseudos != null || c.markerText != null || !c.decorations.isNullOrEmpty() || c.attrs != null ||
                c.selectors.isNotEmpty() || c.media.isNotEmpty() || c.runs != null || !c._text.isNullOrBlank())
                throw Refused("${c.name}: text or generated")
            if (v.word("Display") !in displays) throw Refused("${c.name}: display")
            if (v.word("BoxSizing") !in setOf(null, "CONTENT_BOX")) throw Refused("${c.name}: box-sizing")
            if (listOf("OverflowX", "OverflowY").any { v.word(it) !in setOf(null, "VISIBLE") })
                throw Refused("${c.name}: overflow")
            // A logical border is known when the four physical ones say the same (a browser's computed values).
            if (v.types.any { it in LOGICAL_BORDERS } && SIDES.any { !v.has("Border${it}Width") })
                throw Refused("${c.name}: logical border")
        }
    }
}
