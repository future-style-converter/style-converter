package com.styleconverter.runtime.borders.radius

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.min

/** What two CONCAVE corners do to each other: they can meet, which rounded ones never do. */
internal object CornerShapeOverlap {

    /**
     * css-borders-4 §"Constraining opposite radii": the largest factor (at most 1) at which the
     * cuts of two diagonally opposite corners do not overlap.
     */
    fun oppositeScale(w: Float, h: Float, r: List<CornerRadius>, shapes: List<Float>): Float =
        min(pairScale(w, h, r[0], shapes[0], r[2], shapes[2]), pairScale(w, h, r[1], shapes[1], r[3], shapes[3]))

    private fun pairScale(w: Float, h: Float, a: CornerRadius, ka: Float, b: CornerRadius, kb: Float): Float {
        // Two half-planes at most: radii that fit side by side only collide when one cut is concave.
        if (ka >= 0f && kb >= 0f) return 1f
        // A corner without a radius cuts nothing, and its hull has no edge to take a normal from.
        if (a.x <= 0f || a.y <= 0f || b.x <= 0f || b.y <= 0f) return 1f
        val first = hull(a, ka)
        val second = hull(b, kb)
        // The hulls stay apart as long as ONE direction separates them: the best of all edge normals.
        val normals = normals(first) + normals(second)
        val scale = normals.maxOf { n ->
            val reach = first.maxOf { it.x * n.x + it.y * n.y } + second.maxOf { it.x * n.x + it.y * n.y }
            if (reach > 1e-4f) (w * n.x + h * n.y) / reach else 0f
        }
        return min(1f, scale)
    }

    /** "Normalized inner corner hull": the cut, from its own box corner towards the middle. */
    private fun hull(r: CornerRadius, k: Float): List<Offset> {
        val outer = Offset(0f, 0f)
        val ends = listOf(Offset(r.x, 0f), Offset(0f, r.y))
        if (k >= 0f) return listOf(outer, ends[0], ends[1])
        // The tangent in the middle of the curve cuts the two inner sides here.
        val along = min(1f, 2 * CornerShapeCurve.halfCorner(k.toDouble()).toFloat())
        return listOf(outer, ends[0], Offset(r.x, r.y * (1 - along)), Offset(r.x * (1 - along), r.y), ends[1])
    }

    /** Outward edge normals that point into the box (both parts >= 0): only those can separate. */
    private fun normals(hull: List<Offset>): List<Offset> = hull.indices.mapNotNull { i ->
        val e = hull[(i + 1) % hull.size] - hull[i]
        Offset(e.y, -e.x).takeIf { it.x >= 0f && it.y >= 0f && (it.x > 0f || it.y > 0f) }
    }

    /**
     * Two neighbouring curves along one edge. When the second starts before the first has ended
     * (two scoops at 50% with a border), both stop where they cross.
     */
    fun join(first: List<Offset>, second: List<Offset>, edge: Offset): Pair<List<Offset>, List<Offset>> {
        val gap = second.first() - first.last()
        if (gap.x * edge.x + gap.y * edge.y >= 0f) return first to second
        for (i in first.size - 1 downTo 1) for (j in 1 until second.size) {
            val p = crossing(first[i - 1], first[i], second[j - 1], second[j]) ?: continue
            return (first.subList(0, i) + p) to (listOf(p) + second.subList(j, second.size))
        }
        return first to second
    }

    /** Where two segments cross, or null. */
    private fun crossing(a: Offset, b: Offset, c: Offset, d: Offset): Offset? {
        val r = b - a
        val s = d - c
        val den = r.x * s.y - r.y * s.x
        if (abs(den) < 1e-9f) return null
        val q = c - a
        val t = (q.x * s.y - q.y * s.x) / den
        val u = (q.x * r.y - q.y * r.x) / den
        return if (t in 0f..1f && u in 0f..1f) a + r * t else null
    }
}
