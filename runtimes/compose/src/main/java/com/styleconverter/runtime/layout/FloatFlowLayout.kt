package com.styleconverter.runtime.layout

// ── Wave 60 (floats, step S4) — a float host, laid out ───────────────────
//
// Every child is one node of a plain Layout, so a parent may still ask for its widest line
// (a SubcomposeLayout refuses that). FloatFlowWalk places them, with the sizes they really
// have: a child is measured when the walk reaches it, and by then the floats beside it are
// known. They reach the child through its [FloatBandSlot], written just before it is
// measured and read where its lines are placed. When a float changes its height later (a
// picture arrives), the slot changes, and only the lines beside it are laid out again.
//
// Twin: layout/FloatFlowLayout.swift on SwiftUI, which has to probe the sizes first.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.spacing.CollapsedMargin
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The floats beside one block. [id]: a slot that reaches another box means nothing there. */
internal class FloatBandSlot(
    val id: String, beside: Boolean,
    /** The block does not hold its floats: it hands them out ([given]) and is as high as its flow (CSS 2.1 §10.6.3). */
    val handsOut: Boolean = false,
    /** A line with a float among its words is always drawn piece by piece. */
    private val always: Boolean = false,
) {
    private var band by mutableStateOf<FloatBand?>(null)
    /** Set only while a parent asks for a height without laying out; such an answer must not start a new layout. */
    private var asked: FloatBand? = null
    private var asking = false
    private var out: List<FloatBand.Rect> = emptyList()
    private var outAsked: List<FloatBand.Rect> = emptyList()

    /** Where the first line begins beside the floats, from the content corner: a marker outside hangs before it. */
    var firstLeft = 0f

    /** Does the block draw its lines one by one? True from the start behind a float, so the first picture is right. */
    var beside by mutableStateOf(beside || always)
        private set

    /** The floats, in px from the block's content corner. */
    fun read(): FloatBand? = if (asking) asked else band

    /** The floats of the block itself, from its content corner, and what was given last. */
    fun give(floats: List<FloatBand.Rect>) { if (asking) outAsked = floats else out = floats }
    fun given(): List<FloatBand.Rect> = if (!handsOut) emptyList() else if (asking) outAsked else out

    fun set(value: FloatBand?) {
        band = value
        beside = value != null || always
    }

    fun <T> asking(value: FloatBand?, height: () -> T): T {
        asked = value
        asking = true
        outAsked = emptyList()
        return try { height() } finally { asked = null; asking = false }
    }
}

internal val LocalFloatBand = compositionLocalOf<FloatBandSlot?> { null }

/** One child of a host. [margins]: what it brings into the collapse (BlockMarginRun); null: it draws its own. */
internal data class FloatFlowChild(val component: IRComponent, val kind: FloatItem.Kind, val margins: CollapsedMargin?,
    /** A list item with its marker outside: the list code draws both. */
    val hangsMarker: Boolean = false,
    /** The lines of the host start at the right: the sides here count from there (FloatMirror). */
    val rtl: Boolean = false) {
    /** A list with markers and no ground that would hide a float. */
    val marks = kind == FloatItem.Kind.Block && (hangsMarker || FloatFlowItems.isBareList(component))

    /** Words without any ground: they stand over a float whose shape lets them in (css-shapes-1 §1.1, CSS 2.1 Appendix E). */
    val wordsOnly = kind !is FloatItem.Kind.Float && FloatFlowItems.isWordsOnly(component)

    /** The view counts no negative side margin of a float (NegativeSideMargin). */
    val pulled: Double = if (kind is FloatItem.Kind.Float) FloatFlowItems.pulled(component) ?: 0.0 else 0.0

    /** The view is as wide as the width it is measured with, unless this is true. */
    val hugs = kind !is FloatItem.Kind.Float && FloatFlowItems.hugs(component)

    /** A block of the document, not the anonymous one around a line of the host. */
    val standsAlone = kind == FloatItem.Kind.Block && !FloatFlowHost.isLine(component)

    fun item(width: Double, density: Float, own: Double?): FloatItem {
        val clear = FloatMirror.turned(FloatClear.extract(component.properties), rtl)
        // A float's margins never collapse: its view is its whole margin box.
        if (kind is FloatItem.Kind.Float) return FloatItem(component.id, kind, clear = clear, shape = FloatFlowItems.shape(component, width / density, density, rtl))
        val (sides, insets) = FloatFlowItems.edges(component, width / density, rtl).let { (m, i) -> FloatMirror.turned(m, rtl) to FloatMirror.turned(i, rtl) }
        fun px(e: FloatFlowEdges) = FloatFlowEdges(e.top * density, e.right * density, e.bottom * density, e.left * density)
        val margins = px(sides.copy(top = margins?.topPx?.toDouble() ?: 0.0, bottom = margins?.bottomPx?.toDouble() ?: 0.0))
        val share = FloatFlowItems.share(component)
        val across = share?.let { it * width + if (FloatFlowItems.isBorderBox(component)) 0.0 else px(insets).across }
            ?: own?.minus(margins.across)?.coerceAtLeast(0.0)
        // A width in per cent counts from the line, and its view places itself there.
        return FloatItem(component.id, kind, margins, px(insets), clear, across,
            side = if (own == null || share != null) 0.0 else KnownWidth.autoSide(component.properties).toDouble().let { if (rtl && it == 1.0) 0.0 else it })
    }
}

/** @param child draws one child; exactly one node each. [own] is the slot of the host itself, inside another host. */
@Composable
internal fun FloatFlowLayout(
    hostID: String, children: List<FloatFlowChild>, slots: List<FloatBandSlot>, own: FloatBandSlot?, fills: Boolean,
    /** Nobody asks for its floats, and it does not hold them (HungFloats). */
    hangs: Boolean = false,
    child: @Composable (Int) -> Unit,
) {
    val belowPositioned = com.styleconverter.runtime.layout.position.StickyPage.Local.current != null
    val policy = remember(hostID, children, slots, own, fills, belowPositioned, hangs) { FloatFlowPolicy(hostID, children, slots, own, fills, belowPositioned, hangs) }
    Layout(measurePolicy = policy, content = { children.indices.forEach { child(it) } })
}

private class FloatFlowPolicy(
    val hostID: String, val children: List<FloatFlowChild>, val slots: List<FloatBandSlot>, val own: FloatBandSlot?, val fills: Boolean, val belowPositioned: Boolean,
    val hangs: Boolean,
) : MeasurePolicy {

    private fun widest(m: IntrinsicMeasurable, width: Int): Double? =
        IntrinsicChannel.probe("FloatFlow", "CSS 2.1 §9.5: the width of a box beside a float is not known, it takes the room.") {
            m.maxIntrinsicWidth(Constraints.Infinity)
        }?.coerceAtMost(width)?.toDouble()

    /** [size]: the border box down, the margin box across, of child i in this much width with these floats. */
    private fun walk(measurables: List<IntrinsicMeasurable>, width: Int, density: Float, size: (Int, Int, FloatBand?) -> FloatFlowWalk.Size): Pair<FloatFlowPlan, FloatFlowWalk.Result> {
        val items = children.mapIndexed { i, c -> c.item(width.toDouble(), density, if (c.hugs) widest(measurables[i], width) else null) }
        val plan = FloatFlowPlan(hostID, items)
        val at = items.withIndex().associate { (i, item) -> item.id to i }
        val start = own?.read()?.copy(width = width.toDouble()) ?: FloatBand(width.toDouble())
        return plan to FloatFlowWalk.walk(plan, start) { item, offered, band ->
            val i = at.getValue(item.id)
            // A float or a box with a width of its own counts it from the host; the others take what is offered.
            val whole = if (item.width != null || offered == null) width else (offered + item.margins.across).roundToInt()
            // Between `auto` margins the view gets its own width: the walk knows where it stands.
            val room = if (item.side > 0) ceil(item.width!! + item.margins.across).toInt().coerceAtMost(width) else whole
            size(i, room, band.takeIf { item.kind == FloatItem.Kind.Block }).let { it.copy(width = (it.width - item.margins.across).coerceAtLeast(0.0)) }
        }
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = if (fills && constraints.hasBoundedWidth) constraints.maxWidth
            else maxIntrinsicWidth(measurables, Constraints.Infinity).coerceIn(constraints.minWidth, constraints.maxWidth)
        val placeables = arrayOfNulls<Placeable>(measurables.size)
        val (plan, result) = walk(measurables, width, density) { i, room, band ->
            slots[i].set(band)
            val placeable = measurables[i].measure(Constraints(maxWidth = room))
            placeables[i] = placeable
            FloatFlowWalk.Size(placeable.width + children[i].pulled * density, placeable.height.toDouble(), slots[i].given())
        }
        // Only the floats around the block: a marker stands in front of those in it.
        own?.firstLeft = (own?.read()?.lineRoom(0.0, 1.0)?.left ?: 0.0).toFloat()
        // Wave 63: on a page with sticky boxes all of that is below a positioned box (0.5, StickyPaint).
        val unit = if (belowPositioned) 0.125f else 1f
        val shaped = children.any { it.kind is FloatItem.Kind.Float && it.component.properties.any { p -> p.type == "ShapeOutside" } }
        val height = (if (hangs) result.flowHeight else handed(result)).roundToInt()
        val lines = if (hangs) mapOf<androidx.compose.ui.layout.AlignmentLine, Int>(HungFloats.End to result.height.roundToInt()) else emptyMap()
        return layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight), lines) {
            result.placed.forEachIndexed { i, placed ->
                val item = plan.items[i]
                // Appendix E: a float is painted above the backgrounds of the blocks behind it, and below their
                // letters, which matters for the markers of a list: they stand over the float.
                placeables[i]?.placeRelative((placed.x - item.margins.left).roundToInt(), placed.y.roundToInt(), when { item.isFloat -> 1f; children[i].marks || shaped && children[i].wordsOnly -> 2f; else -> 0f } * unit)
            }
        }
    }

    /** The height for the block, whose floats go up to the parent when it does not hold them. */
    private fun handed(result: FloatFlowWalk.Result): Double {
        if (own?.handsOut != true) return result.height
        own.give(result.band.rects.drop(own.read()?.rects?.size ?: 0))
        return result.flowHeight
    }

    /** §10.3.5: floats stand side by side, and a line of the host or a formatting context stands beside them. A block with
     *  lines of its own counts alone, as in Blink: a box that hugs `<img float><p>text</p>` is as wide as the text. */
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int {
        var floats = 0
        var widest = 0
        children.forEachIndexed { i, c ->
            if (FloatClear.extract(c.component.properties) != FloatClear.NONE) floats = 0
            val own = measurables[i].maxIntrinsicWidth(height)
            widest = maxOf(widest, if (c.standsAlone) own else floats + own)
            if (c.kind is FloatItem.Kind.Float) floats += own
        }
        return widest
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = tall(measurables, width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = tall(measurables, width)

    private fun IntrinsicMeasureScope.tall(measurables: List<IntrinsicMeasurable>, width: Int): Int {
        val room = if (width == Constraints.Infinity) maxIntrinsicWidth(measurables, Constraints.Infinity) else width
        return ceil(walk(measurables, room, density) { i, w, band ->
            slots[i].asking(band) {
                val across = if (children[i].kind is FloatItem.Kind.Float) FloatFlowItems.askedWidth(children[i].component, measurables[i].maxIntrinsicWidth(Constraints.Infinity), w, density)
                    else if (children[i].hugs) minOf(w, measurables[i].maxIntrinsicWidth(Constraints.Infinity)) else w
                FloatFlowWalk.Size(across.toDouble(), measurables[i].minIntrinsicHeight(across).toDouble(), slots[i].given())
            }
        }.second.let(::handed)).toInt()
    }
}
