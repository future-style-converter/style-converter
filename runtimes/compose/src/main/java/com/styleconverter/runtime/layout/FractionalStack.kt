package com.styleconverter.runtime.layout

// Wave 58 (lane L2, U4) — boxes with a fractional height that stand below each
// other. The browser keeps the exact heights and rounds each EDGE to a pixel
// (LayoutUnit positions, pixel-snapped rects); Compose measures in whole pixels
// and so adds rounded HEIGHTS. In css-display/display-contents-dynamic-fieldset-
// legend-001 fourteen fieldsets of 15.5, 16.5 or 19.5 px end 3 px too low, in
// css-counter-styles/arabic-indic/css3-counter-styles-102 the last of 24 items
// of 31.25 px stands 6 px too high.
//
// The exact heights are in the IR, so the place of every edge is known before
// any layout: a box from y to y + h gets round(y + h) - round(y) pixels. Only
// boxes with a fractional px height get such a slot. A fieldset with a legend
// has edges inside too: its top border and its content (FieldsetFrame). iOS
// lays out in fractions and needs no twin.

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.borders.FieldsetBox
import com.styleconverter.runtime.borders.FieldsetFrameMetrics
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.sizing.ContentHeightFloor.keyword
import com.styleconverter.runtime.sizing.ContentHeightFloor.px
import kotlin.math.abs
import kotlin.math.roundToInt

object FractionalStack {

    /** The whole px of a box: its height, and for a fieldset frame what is measured from its top. */
    data class Slot(val height: Int?, val borderTop: Int = 0, val legendTop: Int = 0, val contentTop: Int = 0)

    /** Component id → its slot. Empty wherever nobody plans (all but the composed capture). */
    val LocalSlots = compositionLocalOf<Map<String, Slot>> { emptyMap() }

    /** The slots of a page of [roots] stacked top to bottom, at [density] px per CSS px. */
    fun slots(roots: List<IRComponent>, density: Float): Map<String, Slot> =
        HashMap<String, Slot>().also { stack(roots, 0.0, density, it) }

    /** Walks [boxes] down from the exact edge [from]; returns the exact end. */
    private fun stack(boxes: List<IRComponent>, from: Double, density: Float, out: MutableMap<String, Slot>): Double =
        boxes.fold(from) { y, c -> below(c, y, density, out) }

    /**
     * The edge below [c], which starts at [y]. Only the fraction matters: a box
     * whose height is not known here counts as a whole number of pixels, which
     * is what Compose makes of it.
     */
    private fun below(raw: IRComponent, y: Double, density: Float, out: MutableMap<String, Slot>): Double {
        if (raw.role == FieldsetBox.FRAME_ROLE) return frame(raw, y, density, out)
        // The boxes the renderer will draw: no contents elements, fieldsets as frames.
        val unboxed = ContentsUnboxing.resolve(raw)
        val c = FieldsetBox.resolve(unboxed, hasBox = !ContentsUnboxing.isDisplayContents(raw.properties)) ?: unboxed
        val p = c.properties
        if (keyword(p, "Position") in setOf("ABSOLUTE", "FIXED") || keyword(p, "Display") == "NONE") return y
        // Only a block below the one before it; its margins must not move the fraction.
        if (keyword(p, "Float") !in setOf(null, "NONE") || keyword(p, "Display") !in BLOCKS) return y
        if (keyword(p, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return y
        val margins = listOf("MarginTop", "MarginBottom").map { offset(p, it, density) ?: return y }
        if (margins.any { !whole(it) }) return y
        val bands = bands(p, density) ?: return y
        if (listOf("MinHeight", "MaxHeight").any { (px(p, it) ?: 0.0) != 0.0 }) return y
        val declared = px(p, "Height")?.let { it * density }
        if (declared != null) {
            val height = declared + if (keyword(p, "BoxSizing") == "BORDER_BOX") 0.0 else bands
            // The margins are inside the modifier chain: a slot would cut them.
            if (margins.any { it != 0.0 }) return y
            if (!whole(height)) out[c.id] = Slot(pixels(y, height))
            if (stacks(c) && whole(bands)) stack(c.children.orEmpty(), y, density, out)
            return y + height
        }
        // An auto height is the sum of what is in it.
        if (p.any { it.type == "Height" && keyword(p, "Height") != "AUTO" } || !stacks(c) || !whole(bands)) return y
        return stack(c.children.orEmpty(), y, density, out)
    }

    /** The edges inside a fieldset with a legend; FieldsetFrame draws them. */
    private fun frame(c: IRComponent, y: Double, density: Float, out: MutableMap<String, Slot>): Double {
        val metrics = FieldsetFrameMetrics(c.properties)
        val (legend, content) = c.children.orEmpty().takeIf { it.size == 2 } ?: return y
        val label = px(legend.properties, "Height")
            ?.plus(if (keyword(legend.properties, "BoxSizing") == "BORDER_BOX") 0.0 else bands(legend.properties, 1f) ?: return y)
            ?: return y + (metrics.height ?: 0.0) * density
        val row = metrics.rowHeight(label) * density
        val end = below(content, y + row, density, out) + metrics.bottom * density
        val height = metrics.height?.times(density)
        // On whole px FieldsetFrame's own sums are right.
        if (!whole(y) || !whole(label * density)) out[c.id] = Slot(
            height?.let { pixels(y, it) },
            borderTop = pixels(y, maxOf(0.0, (label - metrics.top) / 2) * density),
            legendTop = pixels(y, metrics.legendTop(label) * density),
            contentTop = pixels(y, row),
        )
        return if (height != null) y + height else end
    }

    /** The whole px from the edge [y] to the edge [distance] below it. */
    private fun pixels(y: Double, distance: Double): Int = maxOf(0, (y + distance).roundToInt() - y.roundToInt())

    private val BLOCKS = setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM")

    /** Do the children of [c] simply stand below each other from its content edge? */
    private fun stacks(c: IRComponent): Boolean =
        // A fieldset still called so was refused by FieldsetBox; a row has its cells side by side.
        c._tag !in setOf("fieldset", "table", "tbody", "thead", "tfoot", "tr", "td", "th") &&
            c._text.isNullOrEmpty() && c.runs == null &&
            c.properties.none { it.type == "ColumnCount" || it.type == "ColumnWidth" } &&
            c.children.orEmpty().all { keyword(it.properties, "Display") in BLOCKS + "NONE" &&
                keyword(it.properties, "Float") in setOf(null, "NONE") }

    /** Border and padding above and below, or null for a unit this cannot add. */
    private fun bands(p: List<IRProperty>, density: Float): Double? = listOf("Top", "Bottom").sumOf { side ->
        val border = if (keyword(p, "Border${side}Style") in setOf(null, "NONE", "HIDDEN")) 0.0
            else offset(p, "Border${side}Width", density) ?: return null
        border + (offset(p, "Padding$side", density) ?: return null)
    }

    /** Device px of an offset: 0 when it is not declared, null when it is no px. */
    private fun offset(p: List<IRProperty>, type: String, density: Float): Double? =
        if (p.none { it.type == type }) 0.0 else px(p, type)?.let { it * density }

    private fun whole(v: Double): Boolean = abs(v - v.roundToInt()) < 1e-3

    /** The box measured and reported at [slot] px; no slot, no modifier. */
    fun modifier(slot: Int?): Modifier = if (slot == null) Modifier else Modifier.layout { measurable, constraints ->
        // A flex or grid parent may insist on more, a fixed parent on less.
        val height = slot.coerceIn(constraints.minHeight, constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, height) { placeable.placeRelative(0, 0) }
    }
}
