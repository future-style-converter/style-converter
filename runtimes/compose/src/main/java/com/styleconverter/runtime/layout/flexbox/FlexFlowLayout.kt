package com.styleconverter.runtime.layout.flexbox

// ── Wave 60 — a flex container whose size the layout gives ───────────────
//
// android-flex-row-needs-declared-width, android-wrap-percent-items,
// android-flex-column-not-stretched: the older paths solve a line while composing,
// from the container's declared px size, and leave every other container to a plain
// Row or Column. A container of a page nearly never declares its width: it is a
// block that fills, or an item (KnownWidth). Here the line is solved while
// measuring, with the width that comes in.
//
// css-flexbox-1 §9, for horizontal writing modes. Pure half: FlexFlowPlan.
// The content sizes come through IntrinsicChannel; a subtree that refuses them is
// measured first, as large as it likes, and then stays that large.

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.layout.IntrinsicChannel
import com.styleconverter.runtime.layout.RememberedSizes
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem.Align
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The container's own values; the gaps in px of the layout. */
internal data class FlexFlowBox(
    val row: Boolean,
    val reversed: Boolean,
    val wraps: Boolean,
    val wrapsBackwards: Boolean,
    val justify: FlexFlowPlan.Spread,
    val alignContent: FlexFlowPlan.Spread,
    val mainGap: Float,
    val crossGap: Float,
)

/** [content] emits one node per item, in order. */
@Composable
internal fun FlexFlowLayout(box: FlexFlowBox, items: List<FlexFlowItem>, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier, measurePolicy = RememberedSizes(FlexFlowPolicy(box, items)))
}

private class FlexFlowPolicy(private val box: FlexFlowBox, private val items: List<FlexFlowItem>) : MeasurePolicy {

    private fun query(ask: () -> Int): Float? = IntrinsicChannel.probe(
        "FlexFlowLayout", "css-flexbox-1 §9.2: a flex item has no intrinsic size and keeps its measured one.", ask)?.toFloat()

    /** §9.9.1: the box's own widest and least width, from its items' contributions. */
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int {
        val wants = measurables.mapIndexed { i, m -> contribution(items[i]) { m.maxIntrinsicWidth(Constraints.Infinity).toFloat() } }
        return ceil(if (box.row) wants.sum() + box.mainGap * (wants.size - 1) else wants.maxOrNull() ?: 0f).toInt().coerceAtLeast(0)
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int {
        val wants = measurables.mapIndexed { i, m -> contribution(items[i]) { m.minIntrinsicWidth(Constraints.Infinity).toFloat() } }
        val line = box.row && !box.wraps
        return ceil(if (line) wants.sum() + box.mainGap * (wants.size - 1) else wants.maxOrNull() ?: 0f).toInt().coerceAtLeast(0)
    }

    private fun contribution(item: FlexFlowItem, content: () -> Float): Float {
        // In a column the item draws its own width, which its answer holds already.
        if (!box.row) return content()
        val own = item.main?.used(null) ?: asked(item, content())
        return maxOf(item.minMain?.used(null) ?: 0f, minOf(item.maxMain?.used(null) ?: Float.POSITIVE_INFINITY, own))
    }

    /** The width an item asks for, less what its negative margins take of it (css-flexbox-1 §9.2: the line counts margin boxes). */
    private fun asked(item: FlexFlowItem, width: Float): Float = (width + item.pulled).coerceAtLeast(0f)

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult =
        if (box.row) rows(measurables, constraints) else column(measurables, constraints)

    private fun MeasureScope.rows(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val room = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else null
        val n = measurables.size
        val placed = arrayOfNulls<Placeable>(n)
        val bases = List(n) { i ->
            items[i].basis?.used(room) ?: query { measurables[i].maxIntrinsicWidth(Constraints.Infinity) }?.let { asked(items[i], it) }
                ?: measurables[i].measure(Constraints(maxWidth = constraints.maxWidth)).also { placed[i] = it }.width.toFloat()
        }
        val maxes = List(n) { i -> items[i].maxMain?.used(room) ?: Float.POSITIVE_INFINITY }
        // §4.5: `min-width: auto` is the least content width, no more than the declared one. Only a
        // line that shrinks asks for it.
        fun least(i: Int): Float {
            val content = items[i].content ?: query { measurables[i].let { if (items[i].unbroken) it.maxIntrinsicWidth(Constraints.Infinity) else it.minIntrinsicWidth(Constraints.Infinity) } }?.let { asked(items[i], it) } ?: 0f
            return minOf(content, items[i].main?.used(room) ?: Float.POSITIVE_INFINITY, maxes[i])
        }
        val known = List(n) { i -> items[i].minMain?.used(room) }
        // §9.3 step 5 breaks the lines by sizes that are no less than the least one: two `flex: 1` do not go beside a full row.
        val hypothetical = List(n) { i -> maxOf(known[i] ?: if (box.wraps && items[i].declaresBasis) least(i) else 0f, minOf(maxes[i], bases[i])) }
        val lines = FlexFlowPlan.lines(hypothetical, room, box.mainGap, box.wraps)
        val widths = FloatArray(n)
        val lefts = FloatArray(n)
        for (line in lines) {
            val at = line.toList()
            val tight = room != null && at.sumOf { bases[it].toDouble() } + box.mainGap * (at.size - 1) > room + 0.01f
            val grows = at.any { items[it].grow > 0f }
            val mins = at.map { known[it] ?: if (tight || grows) least(it) else 0f }
            val used = FlexFlowPlan.flexed(at.map(bases::get), mins, at.map(maxes::get), at.map { items[it].grow },
                at.map { items[it].shrink }, room, box.mainGap)
            at.forEachIndexed { k, i -> widths[i] = placed[i]?.width?.toFloat() ?: used[k] }
            val total = room ?: (used.sum() + box.mainGap * (at.size - 1))
            FlexFlowPlan.starts(at.map { widths[it] }, total, box.mainGap, box.justify, at.map { items[it].mainAuto })
                .forEachIndexed { k, x -> lefts[at[k]] = x }
        }
        // Whole pixels: every edge is rounded once, so neighbours never overlap or part.
        val pixels = IntArray(n) { i -> ((lefts[i] + widths[i]).roundToInt() - lefts[i].roundToInt()).coerceAtLeast(0) }
        // A content width is whole already; rounding it down would break its last word off.
        for (i in 0 until n) if (widths[i] == ceil(widths[i])) pixels[i] = widths[i].toInt().coerceAtLeast(0)

        // §9.4: how tall is each line. Items that stretch are asked first and measured after.
        val single = !box.wraps
        val inner = if (constraints.hasFixedHeight) constraints.maxHeight.toFloat() else null
        val stretches = BooleanArray(n) { i -> items[i].align == Align.STRETCH && items[i].crossAuto && placed[i] == null }
        val asked = FloatArray(n)
        for (i in 0 until n) if (placed[i] == null) {
            val alone = stretches[i] && single && (inner != null || lines[0].count() == 1)
            if (stretches[i] && !alone) {
                val height = query { measurables[i].minIntrinsicHeight(pixels[i]) }
                if (height != null) { asked[i] = height; continue }
                stretches[i] = false
            }
            if (alone) continue
            // The bars of a chart: without the container's height a percentage would find none.
            val whole = if (items[i].crossShare && inner != null) inner.roundToInt() else Constraints.Infinity
            placed[i] = measurables[i].measure(Constraints(minWidth = pixels[i], maxWidth = pixels[i], maxHeight = whole))
        }
        fun fixed(i: Int, line: Float): Placeable {
            val tall = minOf(line, items[i].maxCross?.used(null) ?: line).roundToInt().coerceAtLeast(0)
            return measurables[i].measure(Constraints.fixed(pixels[i], tall))
        }
        val natural = lines.map { line -> line.maxOf { i -> placed[i]?.height?.toFloat() ?: asked[i] } }.toMutableList()
        val baselines = lines.map { line -> baselineOf(line, placed) }
        lines.forEachIndexed { l, line -> natural[l] = maxOf(natural[l], baselines[l] + underBaseline(line, placed)) }
        if (single && lines[0].count() == 1 && placed[lines[0].first] == null && inner == null && lines[0].count() > 0) {
            // One item on one line: as tall as it is, or as the container has to be.
            val i = lines[0].first
            placed[i] = measurables[i].measure(Constraints(minWidth = pixels[i], maxWidth = pixels[i], minHeight = constraints.minHeight))
            natural[0] = placed[i]!!.height.toFloat()
        }
        if (single) natural[0] = inner ?: maxOf(natural[0], constraints.minHeight.toFloat())
        val content = natural.sum() + box.crossGap * (natural.size - 1)
        val total = inner ?: maxOf(content, constraints.minHeight.toFloat())
        val heights = if (single) natural.toList() else FlexFlowPlan.stretchedLines(natural, total, box.crossGap, box.alignContent)
        val tops = FlexFlowPlan.starts(heights, total, box.crossGap, box.alignContent)
        val width = room?.roundToInt() ?: ceil(lines.maxOf { l -> l.maxOf { lefts[it] + widths[it] } }).toInt()
        val height = total.roundToInt()
        val y = IntArray(n)
        lines.forEachIndexed { l, line ->
            val top = if (box.wrapsBackwards) total - tops[l] - heights[l] else tops[l]
            for (i in line) {
                val p = placed[i] ?: fixed(i, heights[l]).also { placed[i] = it }
                y[i] = (top + across(items[i], p.height.toFloat(), heights[l], baselines[l], p)).roundToInt()
            }
        }
        return layout(width.coerceIn(constraints.minWidth, constraints.maxWidth), height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placed.forEachIndexed { i, p ->
                val x = lefts[i].roundToInt()
                p!!.placeRelative(if (box.reversed) width - x - p.width else x, y[i])
            }
        }
    }

    /** The common baseline of a line's `baseline` items, from the line's top. */
    private fun baselineOf(line: IntRange, placed: Array<Placeable?>): Float =
        line.filter { items[it].align == Align.BASELINE }.maxOfOrNull { i -> placed[i]?.let(::baseline) ?: 0f } ?: 0f

    private fun underBaseline(line: IntRange, placed: Array<Placeable?>): Float =
        line.filter { items[it].align == Align.BASELINE }.maxOfOrNull { i -> placed[i]?.let { it.height - baseline(it) } ?: 0f } ?: 0f

    private fun baseline(p: Placeable): Float =
        p[FirstBaseline].let { if (it == AlignmentLine.Unspecified) p.height else it }.toFloat()

    /** An item's place in the cross axis of its line. */
    private fun across(item: FlexFlowItem, size: Float, line: Float, baseline: Float, p: Placeable): Float {
        val free = line - size
        val auto = item.crossAutoMargins
        if (auto.count > 0 && free > 0f) return if (auto.count == 2) free / 2f else if (auto.start) free else 0f
        val align = if (!box.wrapsBackwards) item.align
            else when (item.align) { Align.START, Align.STRETCH -> Align.END; Align.END -> Align.START; else -> item.align }
        return when (align) {
            Align.STRETCH, Align.START -> 0f
            Align.END -> free
            Align.CENTER -> free / 2f
            Align.BASELINE -> baseline - baseline(p)
        }
    }

    private fun MeasureScope.column(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val n = measurables.size
        val room = if (constraints.hasBoundedWidth) constraints.maxWidth else null
        val definite = if (constraints.hasFixedHeight) constraints.maxHeight.toFloat() else null
        fun wide(i: Int, minHeight: Int = 0, maxHeight: Int = Constraints.Infinity): Constraints {
            val item = items[i]
            // §9.4 step 11: `stretch` gives the item the line's width, up to its `max-width`.
            val fills = room != null && item.align == Align.STRETCH && item.crossAuto
            val width = if (fills) minOf(room!!.toFloat(), item.maxCross?.used(room.toFloat()) ?: Float.POSITIVE_INFINITY).roundToInt() else 0
            return Constraints(minWidth = width, maxWidth = if (fills) width else room ?: Constraints.Infinity,
                minHeight = minHeight, maxHeight = maxHeight)
        }
        val placed = arrayOfNulls<Placeable>(n)
        // Only a height that is more than the content's leaves something to grow into.
        val growing = items.any { it.grow > 0f } && (definite != null || constraints.minHeight > 0)
        val sizes = FloatArray(n)
        for (i in 0 until n) {
            val asked = if (growing && items[i].grow > 0f)
                items[i].basis?.used(definite) ?: query { measurables[i].minIntrinsicHeight(room ?: Constraints.Infinity) } else null
            if (asked != null) { sizes[i] = maxOf(asked, items[i].minMain?.used(definite) ?: 0f); continue }
            placed[i] = measurables[i].measure(wide(i)).also { sizes[i] = it.height.toFloat() }
        }
        val gaps = box.mainGap * (n - 1)
        val total = definite ?: maxOf(sizes.sum() + gaps, constraints.minHeight.toFloat())
        if (placed.any { it == null }) {
            // A basis of 0 still holds the content (§4.5).
            val mins = List(n) { i -> if (placed[i] != null) sizes[i] else items[i].minMain?.used(definite)
                ?: (query { measurables[i].minIntrinsicHeight(room ?: Constraints.Infinity) } ?: 0f) }
            FlexFlowPlan.flexed(sizes.toList(), mins, List(n) { i -> if (placed[i] != null) sizes[i] else items[i].maxMain?.used(definite) ?: Float.POSITIVE_INFINITY },
                List(n) { i -> if (placed[i] != null) 0f else items[i].grow }, List(n) { 0f }, total, box.mainGap)
                .forEachIndexed { i, size -> if (placed[i] == null) {
                    val tall = size.roundToInt().coerceAtLeast(0)
                    placed[i] = measurables[i].measure(wide(i, tall, tall))
                    sizes[i] = tall.toFloat()
                } }
        }
        val used = maxOf(total, if (definite != null) 0f else sizes.sum() + gaps)
        val tops = FlexFlowPlan.starts(sizes.toList(), used, box.mainGap, box.justify, items.map { it.mainAuto })
        val width = room ?: (placed.maxOfOrNull { it!!.width } ?: 0)
        return layout(width.coerceIn(constraints.minWidth, constraints.maxWidth), used.roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placed.forEachIndexed { i, p ->
                val y = if (box.reversed) used - tops[i] - sizes[i] else tops[i]
                p!!.placeRelative(across(items[i], p.width.toFloat(), width.toFloat(), 0f, p).roundToInt(), y.roundToInt())
            }
        }
    }
}
