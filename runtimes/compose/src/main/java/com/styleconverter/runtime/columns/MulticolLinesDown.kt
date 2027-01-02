package com.styleconverter.runtime.columns

// ── Wave 60, round 3 — plain text and boxes run down the columns ─────────
//
// `columns: 2` without a height. css-multicol-1 §7.1: the content is one flow; it runs down the
// first column and goes on in the second, and the columns are as low as that allows. The
// distribution put whole boxes into the shortest column (they read across), and a text alone
// stayed in the first column.
//
// The content is laid out once, as one strip of a column's width. Here is decided where the
// strip may be cut (between two boxes; between two lines of a text, two lines at least on each
// side, css-break-3 §3.3) and how high the columns are; MultiColumnApplier paints the strip
// once for each column (FragmentGeometry.Fragment).
//
// Refused, the container keeps its old path: a spanner, a float, a box out of the flow, columns
// in columns. A box with boxes in it is not cut inside.
//
// Round 8: a forced break (css-break-3 §3.1), `break-inside: avoid`, `orphans` and `widows` (§3.3), and columns of a
// known height (Room): what does not fit goes into further columns beside them (css-multicol-1 §8.2) or, with
// `column-height`, into the next row of columns (css-multicol-2 §5).
// Twin: StyleEngine/columns/MulticolLinesDown.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.spacing.TextAmongBlocks
import kotlin.math.ceil
import kotlin.math.roundToInt

object MulticolLinesDown {

    /** What the wire says of one box of the flow, in px. @param isText its lines are lines of text, and it may be cut between them. */
    data class Box(val marginTop: Float = 0f, val marginBottom: Float = 0f, val above: Float = 0f, val below: Float = 0f, val isText: Boolean = false,
                   val breakBefore: Boolean = false, val breakAfter: Boolean = false, val orphans: Int = 2, val widows: Int = 2,
                   val whole: Boolean = false)

    /** Columns of [height] css px, filled one after the other when [fills]; [rowGap] is set when they go on in a next row. */
    data class Room(val height: Float, val fills: Boolean, val rowGap: Float? = null)

    /** [room] is null for columns as low as the content allows. @param words every box of the flow holds letters. */
    class Flow(val boxes: List<Box>, val room: Room?, val words: Boolean = false) {
        /** The older passes for columns of a known height read no rule about breaks and no rows of columns; this one does.
         *  And they cut a text at the edge of the column, through a line, and balance nothing (round 9). */
        val decides: Boolean get() = room != null && (words || room.fills && room.rowGap != null || boxes.any {
            it.whole || it.breakBefore || it.breakAfter || it.orphans != 2 || it.widows != 2 })
    }

    /** Letters on its own lines, not in a box inside it. */
    private fun hasWords(c: IRComponent): Boolean = !c._text.isNullOrBlank() || c.children.orEmpty().any { InlineLevel.holds(it) && hasWords(it) }

    /** A measured box: [first] and [last] are its baselines, or null. */
    data class Measured(val height: Int, val first: Int?, val last: Int?)

    private val FORCED = setOf("COLUMN", "PAGE", "ALWAYS", "ALL", "LEFT", "RIGHT", "RECTO", "VERSO")

    private fun px(c: IRComponent, type: String): Float? = c.properties.lastOrNull { it.type == type }?.let { ValueExtractors.extractDp(it.data)?.value }

    /** The flow of [container] with the height of its columns, or null when it is left to the other paths. */
    fun flow(container: IRComponent): Flow? {
        // The columns behind the last one are not shown (css-overflow-4 §5.3): the older path leaves them out.
        if (word(container, "Continue") == "DISCARD") return null
        val heights = container.properties.filter { it.type in HEIGHTS }
        if (heights.isEmpty()) return boxes(container)?.let { Flow(it, null) }
        // A minimum or a maximum, a percentage and a height across the page stay where they were.
        if (heights.any { it.type != "ColumnWrap" && (it.type !in setOf("Height", "ColumnHeight") || px(container, it.type) == null) }) return null
        val row = px(container, "ColumnHeight")
        val height = row ?: px(container, "Height") ?: return boxes(container.copy(properties = container.properties - heights.toSet()))?.let { Flow(it, null) }
        val boxes = boxes(container.copy(properties = container.properties - heights.toSet())) ?: return null
        // Boxes without a text to cut are MulticolBoxFlow's.
        if (boxes.none { it.isText }) return null
        val wraps = word(container, "ColumnWrap").let { it == "WRAP" || it != "NOWRAP" && row != null }
        val gap = px(container, "RowGap") ?: px(container, "FontSize") ?: 16f // `normal` is 1em
        return Flow(boxes, Room(height, row != null || word(container, "ColumnFill") == "AUTO", if (wraps) gap else null),
            words = hasWords(container) || container.children.orEmpty().all(::hasWords))
    }

    /** The strip: where each box stands, and for each column the part of the strip it shows. */
    data class Plan(val tops: List<Int>, val columns: List<IntRange>, val height: Int)

    private val HEIGHTS = setOf("Height", "BlockSize", "MaxHeight", "MaxBlockSize", "MinHeight", "MinBlockSize", "ColumnHeight", "ColumnWrap")

    private fun word(c: IRComponent, type: String) =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** The boxes of [container]'s flow, or null when it is left to the other paths. */
    fun boxes(container: IRComponent): List<Box>? {
        if (container.properties.any { it.type in HEIGHTS } || (word(container, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return null
        val children = container.children.orEmpty()
        val hasText = !container._text.isNullOrBlank() || !container.runs.isNullOrEmpty()
        // One paragraph: the text, or a sentence with members.
        if (hasText) return if (children.all(InlineLevel::holds)) listOf(Box(isText = true, orphans = lines(container, "Orphans"), widows = lines(container, "Widows"))) else null
        if (children.isEmpty() || !children.all(::isPlainBlock)) return null
        return children.map { c ->
            fun px(vararg types: String) = types.sumOf { t -> (c.properties.lastOrNull { it.type == t }?.let { ValueExtractors.extractDp(it.data)?.value } ?: 0f).toDouble() }.toFloat()
            fun border(side: String) = if ((word(c, "Border${side}Style") ?: "NONE") in setOf("NONE", "HIDDEN")) 0f else px("Border${side}Width")
            Box(px("MarginTop"), px("MarginBottom"), px("PaddingTop") + border("Top"), px("PaddingBottom") + border("Bottom"),
                isText = c.children.orEmpty().all(InlineLevel::holds) && word(c, "BreakInside")?.startsWith("AVOID") != true &&
                    c.properties.none { it.type in HEIGHTS || it.type == "Display" && word(c, "Display") != "BLOCK" },
                breakBefore = word(c, "BreakBefore") in FORCED, breakAfter = word(c, "BreakAfter") in FORCED,
                orphans = lines(c, "Orphans", container), widows = lines(c, "Widows", container),
                whole = word(c, "BreakInside")?.startsWith("AVOID") == true)
        }
    }

    /** `orphans` and `widows` inherit; the initial value is 2. */
    private fun lines(c: IRComponent, type: String, parent: IRComponent? = null): Int =
        (c.properties.lastOrNull { it.type == type } ?: parent?.properties?.lastOrNull { it.type == type })
            ?.let { ValueExtractors.extractFloat(it.data)?.roundToInt() }?.coerceAtLeast(1) ?: 2

    private fun isPlainBlock(c: IRComponent): Boolean = TextAmongBlocks.isInFlowBlock(c) && AnonymousLine.display(c) != "NONE" &&
        !ComponentRenderer.isOutOfFlowChild(c.properties) && (word(c, "Float") ?: "NONE") == "NONE" &&
        c.properties.none { it.type in setOf("ColumnSpan", "PageBreakBefore", "PageBreakAfter", "ColumnCount", "ColumnWidth") } &&
        listOf("BreakBefore", "BreakAfter").none { word(c, it)?.startsWith("AVOID") == true }

    /**
     * A place where the strip may be cut: the column ends at [end], the next begins at [start]. Between the lines of the
     * text [text]: [line] of them stand before it, [short] says that fewer than `widows` stand behind it.
     */
    private class Cut(val end: Int, val start: Int, val forced: Boolean = false, val text: Int = -1, val line: Int = 0,
                      val short: Boolean = false, val orphans: Int = 0)

    fun plan(boxes: List<Box>, measured: List<Measured>, columns: Int, scale: Float = 1f, room: Room? = null): Plan {
        val tops = mutableListOf<Int>()
        val cuts = mutableListOf<Cut>()
        var y = 0
        boxes.forEachIndexed { i, box ->
            val m = measured[i]
            if (i > 0) {
                val before = boxes[i - 1]
                // Adjoining margins are one (CSS 2.1 §8.3.1); a margin beside a cut is dropped (css-break-3 §5.2).
                val both = (minOf(before.marginBottom, box.marginTop).coerceAtLeast(0f) * scale).roundToInt()
                val end = y - (before.marginBottom * scale).roundToInt()
                y -= both
                cuts += Cut(end, y + (box.marginTop * scale).roundToInt(), before.breakAfter || box.breakBefore)
            }
            tops += y
            lineCuts(box, m, scale).forEach { (line, at, short) -> cuts += Cut(y + at, y + at, text = i, line = line, short = short, orphans = box.orphans) }
            y += m.height
        }
        val end = y - (boxes.last().marginBottom * scale).roundToInt()
        val most = room?.let { (it.height * scale).roundToInt() }
        if (room != null && most != null && (room.fills || end > most * columns)) return Plan(tops, filled(cuts, end, most), most)
        // An equal share of all the content, the margin under the last box with it: no column is lower (css-multicol-1 §7.1).
        val share = ceil(maxOf(y, end).toFloat() / columns).toInt()
        val least = minOf(share, most ?: share)
        for (height in least..maxOf(least, minOf(end, most ?: end))) fill(cuts, end, height, columns)?.let {
            // A forced break makes runs of their own, each as high as it needs.
            return Plan(tops, it, if (cuts.any(Cut::forced)) it.maxOf { r -> r.last - r.first + 1 } else height)
        }
        return if (most != null) Plan(tops, filled(cuts, end, most), most) else Plan(tops, listOf(0 until end), end)
    }

    /** The edges between the lines of a text: how many stand above, how far from the top of its box, too few below? */
    private fun lineCuts(box: Box, m: Measured, scale: Float): List<Triple<Int, Int, Boolean>> {
        if (!box.isText || m.first == null || m.last == null || m.last <= m.first) return emptyList()
        val top = (box.marginTop + box.above) * scale
        val inner = m.height - top - (box.marginBottom + box.below) * scale
        val count = lineCount(inner, m.last - m.first)
        return (box.orphans until count).map { Triple(it, (top + it * inner / count).roundToInt(), count - it < box.widows) }
    }

    /**
     * How many lines are [inner] high with their first and last baseline [apart]? The baselines are one line less apart.
     * But Compose sets lines of 16.25px in steps of 17 whole ones, while the text is reported as high as the lines are
     * (ComposedLinePitch): there the steps are whole and less than one longer than the lines. The nearest count is it.
     */
    internal fun lineCount(inner: Float, apart: Int): Int {
        fun longer(n: Int) = apart / (n - 1) - inner / n
        (2..apart + 1).filter { apart % (it - 1) == 0 && longer(it) in -0.5f / it..<1f }.minByOrNull(::longer)?.let { return it }
        val line = inner - apart
        return if (line > 0f) (inner / line).roundToInt() else 0
    }

    /** The parts of the strip in columns of [height], or null when they are too many. */
    private fun fill(cuts: List<Cut>, end: Int, height: Int, columns: Int): List<IntRange>? {
        val out = mutableListOf<IntRange>()
        var from = 0
        while (true) {
            val cut = next(cuts, from, end, height)
            if (cut == null && end - from <= height) return (out + listOf(from until end)).takeIf { it.size <= columns }
            if (cut == null) return null
            out += from until cut.end
            if (out.size >= columns) return null
            from = cut.start
        }
    }

    /** Where a column that starts at [from] ends: at a forced break, else at the last cut that fits; null at the end of the strip. */
    private fun next(cuts: List<Cut>, from: Int, end: Int, height: Int): Cut? {
        val forced = cuts.firstOrNull { it.forced && it.end > from }
        if (forced != null && forced.end - from <= height) return forced
        if (end - from <= height) return null
        val last = cuts.lastOrNull { it.end > from && it.end - from <= height } ?: return null
        if (!last.short) return last
        // css-break-3 §3.3: lines are taken along until `widows` stand together, but not so many that fewer than `orphans`
        // stay here. Where both cannot be had, Chrome keeps the orphans: three lines are two and one.
        val stood = cuts.firstOrNull { it.text == last.text && it.start == from }?.line ?: 0
        return cuts.lastOrNull { it.text == last.text && !it.short && it.end > from && it.end < last.end && it.line - stood >= last.orphans } ?: last
    }

    /** The parts of the strip in columns of a known [height], as many as it takes; what cannot be cut is sliced (css-break-3 §4.4). */
    private fun filled(cuts: List<Cut>, end: Int, height: Int): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var from = 0
        while (from < end && height > 0) {
            val cut = next(cuts, from, end, height) ?: if (end - from <= height) Cut(end, end) else Cut(from + height, from + height)
            out += from until cut.end
            from = cut.start
        }
        return out.ifEmpty { listOf(0 until end) }
    }
}
