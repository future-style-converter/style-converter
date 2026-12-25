// Wave 57 lane L7 (U3-painted-extent) — positioned boxes inside a multicol
// child, and the overflow the columns are cut from.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlin.math.floor
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * An absolute box takes no room in the flow, but the columns are cut from what
 * is PAINTED: css-break-3 §4 breaks it like the box around it, and it counts
 * for the balanced height. css-multicol column-balancing-with-span-and-oof-001
 * holds a 200px absolute box in 100px of flow, and its reference shows two
 * columns of 100px.
 *
 * Admitted: a relative box with px or no `top`, and the absolute boxes directly
 * inside one, with a px height and px or no `top`. Every other inset ends the
 * proof. SwiftUI twin: MulticolPositioned.swift, same P rows in both suites.
 */
internal object MulticolPositioned {

    /**
     * What the extent proof may meet on such a box (`right` and `bottom` need
     * the size of the box around it: refused).
     */
    val PROPERTIES = setOf("Position", "Top", "Left")

    fun isAbsolute(box: IRComponent): Boolean = keyword(box, "Position") == "ABSOLUTE"

    /**
     * How far down a box paints from its place: `top` of a relative box, 0 for
     * any other. Null when that is not known, or for an absolute box that
     * nobody placed ([outOfFlow] says that the parent does).
     */
    fun shiftPx(box: IRComponent, outOfFlow: Boolean): Double? = when (keyword(box, "Position")) {
        // Insets do nothing on a static box (CSS 2.1 §9.3.2).
        null, "STATIC" -> 0.0
        "ABSOLUTE" -> if (outOfFlow) 0.0 else null
        // Moved sideways, it could leave its column.
        "RELATIVE" -> if (px(box, "Left", 0.0) != 0.0) null else px(box, "Top", 0.0)
        // `fixed` and `sticky` follow the viewport.
        else -> null
    }

    /**
     * Where an absolute [child] starts in the content box of [box], or null
     * when [box] does not place it, or only at its static place (see
     * [placingStatics], which runs first and declares that place).
     */
    fun startPx(child: IRComponent, box: IRComponent): Double? {
        if (keyword(box, "Position") != "RELATIVE" || px(child, "Height", null) == null ||
            px(child, "Left", 0.0) != 0.0) return null
        // `top` counts from the padding edge, above the content edge.
        val top = px(child, "Top", null) ?: return null
        return top - (px(box, "PaddingTop", 0.0) ?: return null)
    }

    /**
     * The container's children, each with a `top` on every absolute box that
     * sits at its static place: below the siblings before it (CSS 2.1
     * §10.6.4). Both natives put such a box at the top of its parent instead.
     * The same instance when there is none, or when the result is not proven.
     */
    fun placingStatics(container: IRComponent): IRComponent {
        val children = container.children ?: return container
        if (container.properties.none { it.type == "ColumnCount" }) return container
        val placed = children.map(::placed)
        return if (placed.indices.all { placed[it] === children[it] }) container
        else container.copy(children = placed)
    }

    private fun placed(box: IRComponent): IRComponent {
        val children = box.children.orEmpty()
        if (keyword(box, "Position") != "RELATIVE" ||
            children.none { isAbsolute(it) && it.properties.none { p -> p.type == "Top" } }) return box
        var stack = px(box, "PaddingTop", 0.0) ?: return box
        val result = box.copy(children = children.map { child ->
            if (!isAbsolute(child)) {
                stack += (MulticolInkExtent.extentOf(child, positioned = true) ?: return box).flowPx
                child
            } else if (child.properties.any { it.type == "Top" }) child
            // The wire shape of a px inset.
            else child.copy(properties = child.properties +
                IRProperty("Top", buildJsonObject { put("px", stack) }))
        })
        // The full proof refuses what the walk above did not look at.
        return if (MulticolInkExtent.extentOf(result, positioned = true) == null) box else result
    }

    /**
     * Does the strip show a box that starts at [y] the way the browser does?
     * Not when it paints above its first column, nor when a moved box spans a
     * column edge.
     */
    fun stripShows(e: MulticolInkExtent.Extent, y: Double, columnHeightPx: Double): Boolean {
        val first = floor(y / columnHeightPx)
        if (floor((y + minOf(0.0, e.topPx)) / columnHeightPx) != first) return false
        return !e.shifted || floor((y + maxOf(e.flowPx, e.inkPx) - 1) / columnHeightPx) <= first
    }

    /**
     * The boxes whose content runs past their own height where the columns of
     * [container] cut it ([LocalMulticolOverflowingBoxes]). Only for the two
     * shapes that read the painted extent: a sequential fill of a definite
     * height, and the segments around a spanner in an automatic one.
     */
    fun overflowingBoxes(container: IRComponent, specs: List<MulticolSpannerFlow.ChildSpec>?): Set<String> {
        if (specs.isNullOrEmpty() || specs.none { it.paint != null }) return emptySet()
        val definite = container.properties.any { it.type == "Height" }
        val spanner = specs.any { it.role == MulticolSpannerFlow.Role.SPANNER }
        val run = definite && !spanner && specs.size > 1 && keyword(container, "ColumnFill") == "AUTO"
        if (!run && (definite || !spanner)) return emptySet()
        val ids = HashSet<String>()
        fun walk(box: IRComponent) {
            val e = MulticolInkExtent.extentOf(box, positioned = true, outOfFlow = isAbsolute(box))
            if (e != null && e.inkPx > e.flowPx) ids += box.id
            box.children?.forEach(::walk)
        }
        container.children?.forEach(::walk)
        return ids
    }

    /** The px of the last declaration, [absent] without one, null for any other unit. */
    private fun px(box: IRComponent, type: String, absent: Double?): Double? =
        when (val property = box.properties.lastOrNull { it.type == type }) {
            null -> absent
            else -> MulticolInkExtent.absolutePx(property)
        }

    /** The upper-case keyword of the last declaration, or null. */
    private fun keyword(box: IRComponent, type: String): String? =
        (box.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}
