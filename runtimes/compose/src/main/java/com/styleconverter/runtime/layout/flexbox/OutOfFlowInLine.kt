package com.styleconverter.runtime.layout.flexbox

// Wave 57 (lane L15, U1) — an absolutely positioned child of a flex box that
// also has ordinary items. css-flexbox-1 §4.1: it does not take part in flex
// layout. Compose's Row and Column know only children, so the box used up room
// on the line and counted as an item for justify-content
// (flex-align-baseline-column-rtl-direction lost its ordinary item,
// flexbox_absolute-atomic spread two items as if there were three).
//
// Two halves, always used together: the box REPORTS 0 on the main axis
// (absposStaticMeasure's `outOfLine`), and the arrangement below places the
// ordinary items as if it were not there. The box itself is placed as the sole
// item of the line (§4.1), or at the content start where an inset takes over.

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

internal object OutOfFlowInLine {

    /** Where the line puts a box that is not one of its items. */
    enum class Place { ITEM, SOLE_ITEM, CONTENT_START }

    /**
     * One place per child of [sorted] (flex order), or null when the line needs
     * no help: only items, or only out-of-flow boxes (the mount for those is
     * pinned as it is, see OutOfFlowOnlyBox). Wave 58 (L24 U1): except ONE such
     * box that justify-content places. The arrangement knows only the reported
     * size, cut to the line, so a box longer than the line never moved out over
     * the start edge (flex-abspos-staticpos-margin-002, -fallback-justify-
     * content-001).
     */
    fun places(container: List<IRProperty>, sorted: List<IRComponent>, rowAxis: Boolean): List<Place>? {
        val out = sorted.map { isOutOfFlow(it.properties) }
        if (out.none { it }) return null
        if (out.all { it }) return listOf(Place.SOLE_ITEM).takeIf {
            sorted.size == 1 && AbsposStaticPosition.typedJustifyDeclared(container) &&
                arrangementPlaces(container, sorted[0].properties, rowAxis)
        }
        return sorted.mapIndexed { i, child ->
            when {
                !out[i] -> Place.ITEM
                arrangementPlaces(container, child.properties, rowAxis) -> Place.SOLE_ITEM
                else -> Place.CONTENT_START
            }
        }
    }

    /**
     * Does the Row / Column arrangement carry this box's static position on the
     * main axis? Yes when justify-content reached the arrangement, and when the
     * box size of the line is unknown to the static-position resolver. No when
     * an inset owns the axis, or the resolver places the box itself.
     */
    fun arrangementPlaces(container: List<IRProperty>, child: List<IRProperty>, rowAxis: Boolean): Boolean {
        val static = AbsposStaticPosition.resolveStatic(container, child)
        (if (rowAxis) static.x else static.y) ?: return false
        return static.justifyTyped ||
            AbsposStaticPosition.definiteExtentPx(container, vertical = !rowAxis) == null
    }

    /** [inner] with the out-of-flow boxes taken off the line ([places] null = [inner]). */
    fun horizontal(inner: Arrangement.Horizontal, places: List<Place>?): Arrangement.Horizontal =
        if (places == null) inner else object : Arrangement.Horizontal {
            // Between items only; css-align-3 §8 gives an out-of-flow box no gap.
            override val spacing: Dp = inner.spacing
            override fun Density.arrange(
                totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray,
            ) = split(places, sizes, outPositions) { s, o ->
                with(inner) { arrange(totalSize, s, layoutDirection, o) }
            }
        }

    /** The Column twin of [horizontal]. */
    fun vertical(inner: Arrangement.Vertical, places: List<Place>?): Arrangement.Vertical =
        if (places == null) inner else object : Arrangement.Vertical {
            override val spacing: Dp = inner.spacing
            override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) =
                split(places, sizes, outPositions) { s, o -> with(inner) { arrange(totalSize, s, o) } }
        }

    /** Run [arrange] over the items alone, then over each lone box. */
    private fun split(
        places: List<Place>, sizes: IntArray, outPositions: IntArray, arrange: (IntArray, IntArray) -> Unit,
    ) {
        // The intrinsic flex path mounts ONE child, a line of its own: not ours.
        if (sizes.size != places.size) return arrange(sizes, outPositions)
        val items = places.indices.filter { places[it] == Place.ITEM }
        val positions = IntArray(items.size)
        arrange(IntArray(items.size) { sizes[items[it]] }, positions)
        items.forEachIndexed { i, at -> outPositions[at] = positions[i] }
        places.forEachIndexed { at, place ->
            when (place) {
                Place.ITEM -> Unit
                // The box reports 0, so this is the point its own spec shifts from.
                Place.SOLE_ITEM -> IntArray(1).also { arrange(intArrayOf(sizes[at]), it); outPositions[at] = it[0] }
                // Physical start: every inset and definite extent counts from here.
                Place.CONTENT_START -> outPositions[at] = 0
            }
        }
    }

    /** css-position-3 §2.1: absolute and fixed leave the flow. */
    private fun isOutOfFlow(properties: List<IRProperty>): Boolean =
        properties.lastOrNull { it.type == "Position" }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() } in setOf("ABSOLUTE", "FIXED")
}
