package com.styleconverter.runtime.layout

// Wave 59 (lane L5, U2) — where a left float goes that does not fit beside the
// floats before it.
//
// CSS 2.1 §9.5.1, rules 3, 7 and 8: it goes DOWN, only as far as it must, and
// then to the left as far as the floats still standing there allow. A new line
// under the whole row is right only when all floats of the row are as high as
// each other. In css-writing-modes/direction-upright-001 two tall boxes and a
// low one fill the first line, and the fourth box stands under the low one,
// beside the tall ones.
//
// Pure; FloatRowPacking.layout asks it when a run wraps between floats of
// different heights. SwiftUI twin: StyleEngine/layout/FloatDrop.swift.

// [cleared]: the box under the row. It clears the floats, so its border edge
// stands at their lower edge and its own top margin goes into the clearance
// (§9.5.2: the clearance is what is missing, the margin is not added to it).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object FloatDrop {

    /** Room for the rounding of measured widths. */
    private const val SLACK = 0.01

    /** The origins of the margin boxes, in the order of the floats, and the
     *  extent of them all. */
    fun layout(widths: List<Double>, heights: List<Double>, availableWidth: Double, strutPx: Double): FloatRowPacking.RunLayout {
        val x = ArrayList<Double>()
        val y = ArrayList<Double>()
        for (i in widths.indices) {
            // Rule 5: no higher than the float before it.
            var top = y.lastOrNull() ?: 0.0
            while (true) {
                // The floats that reach into this line, and the edge they leave free.
                val beside = (0 until i).filter { y[it] <= top + SLACK && y[it] + heights[it] > top + SLACK }
                val left = beside.maxOfOrNull { x[it] + widths[it] } ?: 0.0
                // Alone on its line it may be too wide (rule 7).
                if (beside.isEmpty() || left + widths[i] <= availableWidth + SLACK) {
                    x += left
                    y += top
                    break
                }
                // Else down to where the first of them ends.
                top = beside.minOf { y[it] + heights[it] }
            }
        }
        return FloatRowPacking.RunLayout(
            x = x, y = y,
            width = widths.indices.maxOfOrNull { x[it] + widths[it] } ?: 0.0,
            height = maxOf(heights.indices.maxOfOrNull { y[it] + heights[it] } ?: 0.0, strutPx))
    }

    /** [next] without its top margin when it clears [floats] and one of them is
     *  surely higher than that margin; else [next] itself. */
    fun cleared(next: IRComponent, floats: List<IRComponent>): IRComponent {
        val clear = ValueExtractors.extractKeyword(next.properties.lastOrNull { it.type == "Clear" }?.data)
        if (clear?.uppercase() !in setOf("LEFT", "BOTH")) return next
        val at = next.properties.indexOfLast { it.type == "MarginTop" }
        val margin = next.properties.getOrNull(at)?.let(::px) ?: return next
        if (margin <= 0f || floats.none { higher(it, margin) }) return next
        return next.copy(properties = next.properties.toMutableList().also {
            it[at] = IRProperty("MarginTop", JsonObject(mapOf("px" to JsonPrimitive(0)))) })
    }

    /** A declared height or font size (one line of text) above [margin]. */
    private fun higher(float: IRComponent, margin: Float): Boolean {
        val height = float.properties.lastOrNull { it.type == "Height" }?.let(::px)
        val line = float.properties.lastOrNull { it.type == "FontSize" }?.let(::px)
        return (height ?: line?.takeIf { !float._text.isNullOrBlank() } ?: 0f) > margin
    }

    private fun px(p: IRProperty): Float? = ValueExtractors.extractDp(p.data)?.value
}
