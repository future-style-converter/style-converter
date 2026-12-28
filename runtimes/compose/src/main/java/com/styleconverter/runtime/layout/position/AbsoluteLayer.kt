package com.styleconverter.runtime.layout.position

// ── Wave 60 (U13) — absolute children against the finished box ───────────
//
// css-position-3 §4: the insets of an absolute box count from the padding box of its
// containing block, as that box came out of the layout. The positioned branch put flow
// content and absolute children together in one Box that takes all the room:
//   android-relative-box-fills   a `position: relative` box became as large as the page;
//   android-bottom-inset         `bottom: 0` had no height to count from and stood on top;
//   android-absolute-badge-…     a badge in a flex card was one more item of the column.
// Here the flow content is laid out alone, as if the box were not positioned (§3.1: a
// relative box keeps its size), and each absolute child is then measured and placed
// against the result, outside of the padding.
//
// Which children it can place, AbsoluteMount says; one that it cannot keeps the whole
// host in the old branch.
//
// Twin: ComponentRenderer.outOfFlowChildren on SwiftUI (an overlay on the finished box).

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.IntrinsicChannel
import com.styleconverter.runtime.layout.position.AbsoluteMount.Extent
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.SpacingExtractor
import com.styleconverter.runtime.spacing.resolveToDp

internal object AbsoluteLayer {

    /** The id of the absolute child this layer mounts: its width is known to its content. */
    val LocalMounted = compositionLocalOf<String?> { null }

    /** [flow]: the box without them; [above]: the absolute children; [padding] in px, left, top, right, bottom. */
    class Split(val flow: IRComponent, val above: List<AbsoluteMount>, val padding: List<Float>)

    private fun word(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** Alignment gives the static position in these (css-flexbox-1 §4.1, css-grid-2 §9), and a grid may name an area. */
    private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val AREAS = setOf("GridArea", "GridRowStart", "GridRowEnd", "GridColumnStart", "GridColumnEnd")

    fun split(host: IRComponent): Split? {
        // A transform, `will-change: transform`, `contain: paint` … contains its absolute boxes too (css-transforms-1 §3).
        val placed = word(host, "Position") in setOf("RELATIVE", "ABSOLUTE")
        if (!placed && !TransformContainingBlock.establishes(host.properties) && !OutOfFlowContainingBlock.establishes(host.properties)) return null
        if ((word(host, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return null
        val (above, flow) = host.children.orEmpty().partition { word(it, "Position") in setOf("ABSOLUTE", "FIXED") }
        // The box without them is drawn by the same path: `position` is taken from it, a transform stays.
        if (!placed && above.isEmpty()) return null
        if (flow.any { (ItemPlacementExtractor.zIndex(it.properties) ?: 0) < 0 }) return null
        if (above.any { child -> child.properties.any { it.type in AREAS } }) return null
        val textFirst = !host._text.isNullOrBlank() || host.runs.orEmpty().any { !it.text.isNullOrBlank() }
        val isolated = StackingContext.isRoot(host.properties)
        val mounts = above.map { child ->
            val first = !textFirst && word(host, "Display") !in ITEMS && host.children.orEmpty().takeWhile { it !== child }.none { it in flow }
            (AbsoluteMount.of(child, first, isolated) ?: return null).also { it.under = !textFirst && standsUnder(child, host.children.orEmpty(), flow) }
        }
        val gone = above.mapTo(HashSet()) { it.name }
        val rest = host.copy(properties = host.properties.filterNot { it.type == "Position" },
            children = flow.takeIf { it.isNotEmpty() },
            runs = host.runs?.filterNot { it.child != null && it.child in gone })
        val pad = SpacingExtractor.extractPaddingConfig(host.properties.map { it.type to it.data }).resolve(isRtl = false)
        val ctx = SpacingContext(percentIndefiniteAsZero = true)
        return Split(rest, mounts, listOf(pad.left, pad.top, pad.right, pad.bottom).map { resolveToDp(it, ctx).value })
    }

    /**
     * CSS 2.2 appendix E, step 8: positioned boxes are painted in document order. A shade (`::before` over the whole
     * hero) lies under the text behind it when that is `position: relative`. The flow is one node here, so only
     * where nothing in the flow stands before [box] and everything behind it is positioned.
     */
    private fun standsUnder(box: IRComponent, all: List<IRComponent>, flow: List<IRComponent>): Boolean {
        val z = ItemPlacementExtractor.zIndex(box.properties) ?: 0
        return flow.isNotEmpty() && all.takeWhile { it !== box }.none { it in flow } && flow.all { c ->
            val own = ItemPlacementExtractor.zIndex(c.properties)
            (own != null || word(c, "Position") in setOf("RELATIVE", "STICKY")) && (own ?: 0) >= z }
    }

    /** The first node of [content] is the flow content, then one node per mount. */
    @Composable
    fun Render(split: Split, modifier: Modifier, content: @Composable () -> Unit) =
        Layout(content = content, modifier = modifier) { measurables, constraints ->
            val box = measurables[0].measure(constraints)
            val (l, t, r, b) = split.padding.map { it.dp.roundToPx() }
            val width = box.width + l + r
            val height = box.height + t + b
            val density: Density = this
            val placed = split.above.mapIndexed { i, m -> measured(m, measurables[i + 1], width, height) }
            // §10.8.1: the box stands on the line by its own text, not by that of a hint or a badge laid over it.
            val lines = listOf<AlignmentLine>(FirstBaseline, LastBaseline).associateWith { box[it] }.filterValues { it != AlignmentLine.Unspecified }
            layout(box.width, box.height, lines) {
                box.place(0, 0)
                placed.forEachIndexed { i, p ->
                    val m = split.above[i]
                    val x = m.left?.let { it.of(width, density) - l } ?: m.right?.let { width - p.width - it.of(width, density) - l }
                    val y = m.top?.let { it.of(height, density) - t } ?: m.bottom?.let { height - p.height - it.of(height, density) - t }
                    // Without an inset: the start of the content box, where the flow box stands.
                    p.place(x ?: 0, y ?: 0, m.level)
                }
            }
        }

    /** §4: `auto` between two insets fills them; `auto` with one shrinks to fit (CSS 2.1 §10.3.7).
     *  A size in px is not bounded by the host, which may be 0 high; a percentage is a share of it. */
    private fun Density.measured(m: AbsoluteMount, box: Measurable, width: Int, height: Int): Placeable {
        val roomX = (width - (m.left?.of(width, this) ?: 0) - (m.right?.of(width, this) ?: 0)).coerceAtLeast(0)
        val roomY = (height - (m.top?.of(height, this) ?: 0) - (m.bottom?.of(height, this) ?: 0)).coerceAtLeast(0)
        val wide = when {
            // A `max-width` in percent counts from the containing block (CSS 2.1 §10.4).
            m.width == Extent.PX -> if (m.shareOfMost) width else Constraints.Infinity
            m.width == Extent.SHARE -> width
            m.left != null && m.right != null -> roomX
            else -> null
        } ?: IntrinsicChannel.probe("AbsoluteLayer", "CSS 2.1 §10.3.7: no shrink-to-fit width, the box keeps its plain measure.") {
            maxOf(box.minIntrinsicWidth(Constraints.Infinity), minOf(box.maxIntrinsicWidth(Constraints.Infinity), roomX)) }
        val high = if (m.height == Extent.AUTO && m.top != null && m.bottom != null) roomY else null
        return box.measure(Constraints(
            minWidth = if (m.width == Extent.AUTO) wide ?: 0 else 0, maxWidth = wide ?: roomX,
            minHeight = high ?: 0, maxHeight = high ?: if (m.height == Extent.SHARE) height else Constraints.Infinity))
    }
}
