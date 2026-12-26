package com.styleconverter.runtime.layout

// FloatClearedStack — wave 58, lane L33.
//
// Floats that also clear (CSS 2.1 §9.5.1 + §9.5.2), then ONE auto-width
// formatting context beside them (§9.5): CSS2/floats-clear/floats-bfc-003.
// Twin: SwiftUI layout/FloatClearedStack.swift, same names, same numbers.
//
// A cleared float starts below the earlier floats of its side, so such floats
// stand in a stack of different widths. The context beside it takes the width
// the stack leaves over the WHOLE height the context has, and that height can
// depend on the width (its own floats wrap). Everything is proven px, so the
// answer is found here once and FloatAvoidLayout only applies it.
//
// FloatClearance.resolve asks for this plan when its own model refuses the
// scope, as it does for a box that both floats and clears. Null keeps the frozen rendering.

import com.styleconverter.runtime.core.ir.IRComponent

/** The solved geometry in CSS px: floats in order, then the context. */
data class FloatStackSolution(val x: List<Double>, val y: List<Double>, val bfcWidthPx: Double)

internal object FloatClearedStack {

    /**
     * A plan for the scope [root] opens, or null. The container may be [root]
     * or stand below it through only children: no outside float reaches it.
     */
    fun plan(root: IRComponent): FloatClearancePlan? {
        var box = root
        var bfcRoot = root.slot?.parent == null || establishesBfc(root)
        while (box.children.orEmpty().size == 1) {
            if (!plainBlock(box)) return null
            box = box.children.orEmpty().single()
            bfcRoot = bfcRoot || establishesBfc(box)
        }
        if (!bfcRoot) return null
        val shape = shape(box) ?: return null
        // No scope ids: the §8.3.1 margins around the container stay as they are.
        return FloatClearancePlan(emptySet(), emptyMap(), mapOf(box.id to shape), box.children.orEmpty().last().id)
    }

    /** The container's shape: px floats with at least one that clears, then the context. */
    private fun shape(box: IRComponent): FloatAvoidShape? {
        val kids = box.children.orEmpty()
        val w = FloatAvoidPlan.lengthPx(box, "Width") ?: return null
        if (!plainBlock(box) || kids.size < 2) return null
        val floats = kids.dropLast(1); val bfc = kids.last()
        if (!floats.all(::pxFloat) || floats.none { clearOf(it) != null }) return null
        if (FloatAvoidPlan.sideOf(bfc) != null || clearOf(bfc) != null || !plainBlock(bfc) ||
            FloatAvoidPlan.boxBails(bfc) || !establishesBfc(bfc) || bfc.properties.any { it.type == "Width" }
        ) return null
        val solution = solve(w, floats, bfc) ?: return null
        return FloatAvoidShape(
            sides = floats.mapNotNull { FloatAvoidPlan.sideOf(it) },
            floatWidthsPx = floats.mapNotNull { FloatAvoidPlan.lengthPx(it, "Width") },
            floatHeightsPx = floats.mapNotNull { FloatAvoidPlan.lengthPx(it, "Height") },
            bfcInlineSizePx = solution.bfcWidthPx, containerWidthPx = w,
            containerIsBfc = establishesBfc(box), bfcFillsGap = true, solved = solution)
    }

    private class Rect(val l: Double, val t: Double, val r: Double, val b: Double, val left: Boolean)

    /** §9.5.1 with `clear`, then the first top where the context fits. */
    private fun solve(w: Double, floats: List<IRComponent>, bfc: IRComponent): FloatStackSolution? {
        val rects = ArrayList<Rect>()
        var floor = 0.0                                                // rule 5: not above an earlier float
        for (f in floats) {
            val isLeft = (FloatAvoidPlan.sideOf(f) ?: return null) == FloatValue.LEFT
            val fw = FloatAvoidPlan.lengthPx(f, "Width") ?: return null
            val fh = FloatAvoidPlan.lengthPx(f, "Height") ?: return null
            val clear = clearOf(f)
            val passed = rects.filter {
                clear == ClearValue.BOTH || (clear != null && (clear == ClearValue.LEFT) == it.left)
            }
            var y = maxOf(floor, passed.maxOfOrNull { it.b } ?: 0.0)   // §9.5.2: below the floats it clears
            while (true) {
                val (l, r) = gap(rects, y, fh, w)
                val next = rects.map { it.b }.filter { it > y }.minOrNull()
                if (r - l >= fw || next == null) {
                    val x = if (isLeft) l else r - fw
                    rects.add(Rect(x, y, x + fw, y + fh, isLeft))
                    break
                }
                y = next                                               // rule 7: too narrow, go down
            }
            floor = y
        }
        for (top in (listOf(0.0) + rects.map { it.b }).distinct().sorted()) {
            // A narrower context can only get taller and so meet more floats:
            // the width never grows again and the loop ends after k steps.
            var height = 0.0
            for (step in 0..rects.size) {
                val (l, r) = gap(rects, top, height, w)
                val h = height(bfc, r - l) ?: break
                if (h == height) return FloatStackSolution(rects.map { it.l } + l, rects.map { it.t } + top, r - l)
                height = h
            }
        }
        return null
    }

    /**
     * The context's height at a used width, or null when it does not fit or is
     * not provable: its own px left floats packed in rows.
     */
    private fun height(bfc: IRComponent, width: Double): Double? {
        val kids = bfc.children.orEmpty()
        if (width <= 0.0 || kids.isEmpty() || bfc.properties.any { it.type == "Height" }) return null
        if (!kids.all { pxFloat(it) && FloatAvoidPlan.sideOf(it) == FloatValue.LEFT && clearOf(it) == null }) return null
        val widths = kids.mapNotNull { FloatAvoidPlan.lengthPx(it, "Width") }
        if (widths.max() > width) return null                          // a float would stick out
        return FloatRowPacking.layout(widths, kids.mapNotNull { FloatAvoidPlan.lengthPx(it, "Height") }, width, 0.0).height
    }

    /** The float-free span over [y, y+h); a zero height is the line y itself. */
    private fun gap(rects: List<Rect>, y: Double, h: Double, w: Double): Pair<Double, Double> {
        val hit = rects.filter { it.b > y && (it.t < y + h || it.t <= y) }
        return (hit.filter { it.left }.maxOfOrNull { it.r } ?: 0.0) to (hit.filter { !it.left }.minOfOrNull { it.l } ?: w)
    }

    /** A childless px float without bands, in normal block display. */
    private fun pxFloat(c: IRComponent): Boolean =
        FloatAvoidPlan.sideOf(c) != null && plainBlock(c) && c.children.isNullOrEmpty() && !FloatAvoidPlan.boxBails(c) &&
            FloatAvoidPlan.lengthPx(c, "Width") != null && FloatAvoidPlan.lengthPx(c, "Height") != null

    /** Static block box without own text, block-axis bands or an axis remap. */
    private fun plainBlock(c: IRComponent): Boolean {
        val p = FloatAvoidPlan.pairs(c)
        return FloatAvoidPlan.plainBox(c) &&
            FloatAvoidPlan.keyword(p, "Display") in setOf(null, "BLOCK", "FLOW_ROOT") &&
            FloatAvoidPlan.keyword(p, "Position") in setOf(null, "STATIC") &&
            p.none { it.first != "Float" && it.first in FloatAvoidPlan.CONTAINER_BAILS } &&
            p.none { it.first.startsWith("Padding") || it.first.startsWith("Border") }
    }

    private fun establishesBfc(c: IRComponent): Boolean = FloatAvoidPlan.establishesBfc(FloatAvoidPlan.pairs(c))

    /** The used physical `clear` value under the LTR pin, or null. */
    private fun clearOf(c: IRComponent): ClearValue? =
        when (FloatExtractor.extractFloatConfig(FloatAvoidPlan.pairs(c)).clear) {
            ClearValue.LEFT, ClearValue.INLINE_START -> ClearValue.LEFT
            ClearValue.RIGHT, ClearValue.INLINE_END -> ClearValue.RIGHT
            ClearValue.BOTH -> ClearValue.BOTH
            else -> null
        }
}
