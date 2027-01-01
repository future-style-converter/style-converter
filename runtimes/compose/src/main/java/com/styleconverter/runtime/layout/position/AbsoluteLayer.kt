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
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.layout.IntrinsicChannel
import com.styleconverter.runtime.layout.position.AbsoluteMount.Extent
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.SpacingExtractor
import com.styleconverter.runtime.spacing.resolveToDp

internal object AbsoluteLayer {

    /** The id of the absolute child this layer mounts: its width is known to its content. */
    val LocalMounted = compositionLocalOf<String?> { null }

    /** [flow]: the box without them; [above]: the absolute children; [padding] in px, left, top, right, bottom. */
    class Split(val flow: IRComponent, val above: List<AbsoluteMount>, val padding: List<Float>, order: List<PaintedItem> = emptyList(), val rtl: Boolean = false) {
        /** Wave 62: these and the boxes of the flow that come after one of them, in paint order; null: the flow lies under them all. */
        private val sequence = PaintedItem.above(order, above.filter { !it.under && it.level >= 0f }.mapTo(HashSet()) { it.child.id })
        val later: List<String> = sequence.orEmpty().filter { it.flow }.map { it.id }
        val recordings: PaintedLater? = later.takeIf { it.isNotEmpty() }?.let { PaintedLater(it.toHashSet()) }

        /** Where the flow stands, which begins at the corner of the layer (StaticPlace.found). */
        var ground: androidx.compose.ui.layout.LayoutCoordinates? = null

        /** The turn of a box or of a flow box [id]: every node its own level, so equal `z-index` keep their order. */
        fun turn(id: String, otherwise: Float): Float = sequence?.indexOfFirst { it.id == id }?.takeIf { it >= 0 }?.toFloat() ?: otherwise

        /** Wave 62: a percentage of an absolute child counts from the padding box (CSS 2.1 §10.1); [content] is this box without it. */
        fun paddingBox(content: ContainingBlock): ContainingBlock {
            val (l, t, r, b) = padding
            return if (padding.all { it == 0f }) content else content.copy(
                widthPx = content.widthPx?.plus(l + r), absWidthPx = content.absWidthPx?.plus(l + r),
                heightPx = content.heightPx?.plus(t + b), absHeightPx = content.absHeightPx?.plus(t + b))
        }
    }

    private fun word(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** Alignment gives the static position in these (css-flexbox-1 §4.1, css-grid-2 §9), and a grid may name an area. */
    private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val AREAS = setOf("GridArea", "GridRowStart", "GridRowEnd", "GridColumnStart", "GridColumnEnd")

    /** Read inside a box: [isItem] says whether it is a flex or grid item, [hasItems] whether its children are. */
    class Items(val isItem: Boolean = false, private val hasItems: Boolean = false) {
        fun below(box: IRComponent) = Items(hasItems, AncestorLift.hasItems(box))
    }

    val LocalItems = compositionLocalOf { Items() }

    /** The margins of the children of an out-of-flow [host] and of an item stay in it (CSS 2.1 §8.3.1, css-flexbox-1 §4,
     *  css-grid-2 §6); its flow says nothing of either. */
    fun keepsMargins(host: IRComponent, isItem: Boolean = false): Boolean = isItem || word(host, "Position") in setOf("ABSOLUTE", "FIXED")

    /**
     * May [host] use the layer? [known]: layout knows its width (KnownWidth). Wave 62: a host that took boxes out of its
     * wrappers needs it in any case, and so does one that the older branch does not take for positioned; the flow is
     * measured with what comes in and the boxes against the result, so no width has to be known.
     * [horizontal]: not in a vertical flow and not in columns that may cut the box.
     */
    fun serves(host: IRComponent, composed: Boolean, known: Boolean, horizontal: Boolean): Boolean = composed &&
        (known || horizontal && (host.paintOrder != null || word(host, "Position") in setOf("ABSOLUTE", "FIXED", "STICKY")))

    /** @param pageTakesFixed the page draws the fixed boxes in [host] (CanvasRootHoist.takesFixed): they are none of its layer.
     *  One of them made the host lose the layer, and `top: 100%` then counted from below its text. */
    fun split(host: IRComponent, pageTakesFixed: Boolean = false): Split? {
        // A transform, `will-change: transform`, `contain: paint` … contains its absolute boxes too (css-transforms-1 §3).
        val placed = word(host, "Position") in setOf("RELATIVE", "ABSOLUTE", "FIXED", "STICKY")
        if (!placed && !TransformContainingBlock.establishes(host.properties) && !OutOfFlowContainingBlock.establishes(host.properties)) return null
        if ((word(host, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return null
        val (out, flow) = host.children.orEmpty().partition { word(it, "Position") in setOf("ABSOLUTE", "FIXED") }
        // It would be the host's own where that is a containing block for fixed boxes too, or cuts them.
        val isPages = pageTakesFixed && !CanvasRootHoist.establishesTransformContainingBlock(host.properties) && !CanvasRootHoist.establishesUnescapableClip(host.properties)
        val above = if (isPages) out.filterNot { CanvasRootHoist.shouldHoistToCanvasRoot(it.properties, hasPositionedAncestor = true) } else out
        // The box without them is drawn by the same path: `position` is taken from it, a transform stays.
        // Without `position` an absolute one would let the margins of its children out, and nobody takes them.
        if (above.isEmpty() && (!placed || keepsMargins(host))) return null
        if (flow.any { (ItemPlacementExtractor.zIndex(it.properties) ?: 0) < 0 }) return null
        if (above.any { child -> child.properties.any { it.type in AREAS } }) return null
        val textFirst = !host._text.isNullOrBlank() || host.runs.orEmpty().any { !it.text.isNullOrBlank() }
        val isolated = StackingContext.isRoot(host.properties)
        val mounts = above.map { child ->
            val first = !textFirst && word(host, "Display") !in ITEMS && host.children.orEmpty().takeWhile { it !== child }.none { it in flow }
            (AbsoluteMount.of(child, first, isolated) ?: return null).also {
                it.under = !textFirst && standsUnder(child, host.children.orEmpty(), flow)
                it.unbroken = isUnbroken(child, word(host, "WhiteSpace")) }
        }
        val gone = out.mapTo(HashSet()) { it.name }
        val rest = host.copy(properties = host.properties.filterNot { it.type == "Position" },
            children = flow.takeIf { it.isNotEmpty() },
            runs = host.runs?.filterNot { it.child != null && it.child in gone })
        val pad = SpacingExtractor.extractPaddingConfig(host.properties.map { it.type to it.data }).resolve(isRtl = false)
        val ctx = SpacingContext(percentIndefiniteAsZero = true)
        return Split(rest, mounts, listOf(pad.left, pad.top, pad.right, pad.bottom).map { resolveToDp(it, ctx).value },
            host.paintOrder ?: PaintedItem.inOrder(host), rtl = word(host, "Direction") == "RTL")
    }

    /** Does every line in [box] stay whole (`white-space: nowrap`, css-text-3 §3), its own or [inherited]? Then the least width is that of the longest one. */
    private fun isUnbroken(box: IRComponent, inherited: String?): Boolean {
        val own = word(box, "WhiteSpace").takeIf { it != "INHERIT" } ?: inherited
        return own in setOf("NOWRAP", "PRE") && word(box, "FlexWrap") in setOf(null, "NOWRAP") && box.children.orEmpty().all { isUnbroken(it, own) }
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

    /** The first node of [content] is the flow content, then one node per mount, then one per box that is painted later. */
    @Composable
    fun Render(split: Split, modifier: Modifier, content: @Composable () -> Unit) =
        Layout(content = content, modifier = modifier) { measurables, constraints ->
            val box = measurables[0].measure(constraints)
            val (l, t, r, b) = split.padding.map { it.dp.roundToPx() }
            val width = box.width + l + r
            val height = box.height + t + b
            val density: Density = this
            val placed = split.above.mapIndexed { i, m -> measured(m, measurables[i + 1], width, height) }
            val replays = split.later.indices.map { measurables[1 + split.above.size + it].measure(Constraints.fixed(0, 0)) }
            // §10.8.1: the box stands on the line by its own text, not by that of a hint or a badge laid over it.
            val lines = listOf<AlignmentLine>(FirstBaseline, LastBaseline).associateWith { box[it] }.filterValues { it != AlignmentLine.Unspecified }
            layout(box.width, box.height, lines) {
                box.place(0, 0)
                val corners = split.above.map { it.child.staticPlace?.found(split.ground, l) }
                placed.forEachIndexed { i, p ->
                    val m = split.above[i]
                    val (pullL, pullR) = m.pullX.first.dp.roundToPx() to m.pullX.second.dp.roundToPx()
                    // A box that fills its room has nothing left, also where the insets alone are more than the host.
                    fun free(room: Int, start: AbsoluteMount.Side?, end: AbsoluteMount.Side?, size: Int, said: Extent, pull: Int = 0): Int {
                        val between = room - (start?.of(room, density) ?: 0) - (end?.of(room, density) ?: 0) - pull
                        return if (said == Extent.AUTO && size == between.coerceAtLeast(0)) 0 else between - size
                    }
                    val x = m.left?.let { it.of(width, density) - l + pullL + AbsoluteMount.startMargin(m.autoX, free(width, m.left, m.right, p.width, m.width, pullL + pullR), across = true, rtl = split.rtl) } ?: m.right?.let { width - p.width - it.of(width, density) - l - pullR }
                    val y = m.top?.let { it.of(height, density) - t + AbsoluteMount.startMargin(m.autoY, free(height, m.top, m.bottom, p.height, m.height), across = false) } ?: m.bottom?.let { height - p.height - it.of(height, density) - t }
                    // Without an inset: its static place, or the start of the content box, where the flow box stands.
                    val own = m.child.staticPlace
                    p.place(x ?: own?.takeIf { it.x }?.run { begin(corners[i]!!.x, share.x, p.width + pullL + pullR) + pullL } ?: pullL,
                        y ?: own?.takeIf { it.y }?.run { begin(corners[i]!!.y, share.y, p.height) } ?: 0, split.turn(m.child.id, m.level))
                }
                split.later.forEachIndexed { i, id -> replays[i].place(0, 0, split.turn(id, 0f)) }
            }
        }

    /** CSS 2.1 §10.3.7: from the longest unbreakable piece to all the [words] on one line, as the [room] allows; §10.4: never more than `max-width`. */
    internal fun shrinkToFit(least: Int, words: Int, room: Int, most: Int?): Int =
        // Never below 0: Compose stops the app on a negative constraint.
        minOf(maxOf(least, minOf(words, room)), most ?: Int.MAX_VALUE).coerceAtLeast(0)

    /** §4: `auto` between two insets fills them; `auto` with one shrinks to fit (CSS 2.1 §10.3.7).
     *  A size in px is not bounded by the host, which may be 0 high; a percentage is a share of it. */
    private fun Density.measured(m: AbsoluteMount, box: Measurable, width: Int, height: Int): Placeable {
        val free = m.child.staticPlace?.room(width) ?: width
        val roomX = (free - (m.left?.of(width, this) ?: 0) - (m.right?.of(width, this) ?: 0) - m.pullX.first.dp.roundToPx() - m.pullX.second.dp.roundToPx()).coerceAtLeast(0)
        val roomY = (height - (m.top?.of(height, this) ?: 0) - (m.bottom?.of(height, this) ?: 0)).coerceAtLeast(0)
        val wide = when {
            // A `max-width` in percent counts from the containing block (CSS 2.1 §10.4).
            m.width == Extent.PX -> if (m.shareOfMost) width else Constraints.Infinity
            m.width == Extent.SHARE -> width
            m.width == Extent.AUTO && m.left != null && m.right != null -> m.limitsX.of(roomX, width, this)
            else -> null
        } ?: IntrinsicChannel.probe("AbsoluteLayer", "CSS 2.1 §10.3.7: no shrink-to-fit width, the box keeps its plain measure.") {
            val words = box.maxIntrinsicWidth(Constraints.Infinity)
            // Compose breaks a line that may not break when asked for the least width.
            val least = if (m.unbroken) words else box.minIntrinsicWidth(Constraints.Infinity)
            shrinkToFit(least, words, roomX, m.most(width, this)) }
        val high = if (m.height == Extent.AUTO && m.top != null && m.bottom != null) m.limitsY.of(roomY, height, this) else null
        return box.measure(Constraints(
            minWidth = if (m.width == Extent.AUTO) wide ?: 0 else 0, maxWidth = wide ?: roomX,
            minHeight = high ?: 0, maxHeight = high ?: if (m.height == Extent.SHARE) height else Constraints.Infinity))
    }
}
