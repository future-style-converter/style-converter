package com.styleconverter.runtime.borders.radius

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One corner of a shaped box: its radii (px), its superellipse parameter, and how far the drawn
 * edge lies inside the border box at its two sides (negative: outside, a shadow's spread).
 *
 * Coordinates are the corner's own: `x` runs from the box corner towards the point where the curve
 * STARTS on a clockwise walk, `y` towards the point where it ENDS. The start edge is therefore
 * `y = startInset` and the end edge `x = endInset`.
 */
internal class CornerShapeCurve(
    private val startRadius: Double, private val endRadius: Double,
    private val startInset: Double, private val endInset: Double,
    private val k: Double,
) {
    private class P(val x: Double, val y: Double)

    /**
     * The clockwise curve of css-borders-4 §"border-aligned corner clip-out path", kept to the part
     * inside the two edges. A single point, the corner of the drawn edge, when nothing is cut.
     */
    fun points(): List<Pair<Double, Double>> {
        val square = listOf(endInset to startInset)
        val a = startRadius
        val b = endRadius
        if (k == Double.POSITIVE_INFINITY || a < MIN_RADIUS || b < MIN_RADIUS) return square
        // Where the quadratic that stands for the curve has its control point (0 scoop … 1 round).
        val control = (halfCorner(k) / (sqrt(2.0) - 1) - sqrt(0.5)).coerceIn(0.0, 1.0)
        var startControl = control
        var endControl = control
        // Unequal insets turn the curve: a bevel between two different borders is not parallel.
        val diff = (endInset - startInset).coerceIn(-b, a)
        if (k <= 0 && (diff == -b || diff == a)) return square
        if (diff != 0.0) {
            val root = sqrt(a * a + b * b - diff * diff)
            val nx = a * diff + b * root
            val ny = -b * diff + a * root
            val bevel = b * ny / (b * ny + a * nx)
            startControl = if (k < 0) bevel * 2 * control else 1 - (1 - bevel) * 2 * (1 - control)
            endControl = 2 * control - startControl
        }
        // The two ends move along their normals by the inset of their own side.
        val startNormal = unit((1 - startControl) * b, startControl * a)
        val endNormal = unit(endControl * b, (1 - endControl) * a)
        var start = P(a + startNormal.x * startInset, startNormal.y * startInset)
        var end = P(endNormal.x * endInset, b + endNormal.y * endInset)
        val startTangent = P(-startNormal.y, startNormal.x)
        val endTangent = P(-endNormal.y, endNormal.x)
        // Outside the border box each end runs on along its tangent to the drawn edge.
        val edge = P(endInset, startInset)
        val miterStart = if (startInset < 0) meet(start, startTangent, edge, P(1.0, 0.0)) ?: start else start
        val miterEnd = if (endInset < 0) meet(end, endTangent, edge, P(0.0, 1.0)) ?: end else end
        if (k >= 0) { start = miterStart; end = miterEnd }
        val fold = fold(miterStart, start, startTangent, miterEnd, end, endTangent)
        val middle = if (fold != null) listOf(fold) else curve(start, startTangent, end, endTangent)
        return insideEdges(listOf(miterStart) + middle + miterEnd).ifEmpty { return square }
    }

    /** A concave curve pushed out past its own radius folds; the two tangents then meet instead. */
    private fun fold(ms: P, s: P, st: P, me: P, e: P, et: P): P? {
        if (k >= 0 || startInset >= 0 || endInset >= 0) return null
        if (-endInset >= endRadius) meet(ms, st, me, et)?.takeIf { between(ms, s, it) }?.let { return it }
        if (-startInset >= startRadius) return meet(me, et, ms, st)?.takeIf { between(me, e, it) }
        return null
    }

    private fun curve(start: P, startTangent: P, end: P, endTangent: P): List<P> {
        val inner = P(start.x, end.y)
        if (k == Double.NEGATIVE_INFINITY) return listOf(inner)
        // Between bevel and scoop the curve is the quadratic itself, else the superellipse.
        val soft = k > -1 && k < 0
        val c = when {
            soft -> meet(start, startTangent, end, endTangent) ?: start
            k < 0 -> P(end.x, start.y)
            else -> inner
        }
        val power = 1 / 2.0.pow(abs(k))
        return (0..SEGMENTS).map { i ->
            // sin² spreads the samples evenly over both ends, where the curve bends most.
            val t = if (i == SEGMENTS) 1.0 else sin(i * PI / 2 / SEGMENTS).pow(2)
            val toEnd = if (soft) 1 - sqrt(1 - t) else t.pow(power)
            val toStart = if (soft) 1 - sqrt(t) else (1 - t).pow(power)
            P(c.x + (end.x - c.x) * toEnd + (start.x - c.x) * toStart,
                c.y + (end.y - c.y) * toEnd + (start.y - c.y) * toStart)
        }
    }

    /** The part of a line with `x >= endInset` and `y >= startInset`, cut exactly at both edges. */
    private fun insideEdges(line: List<P>): List<Pair<Double, Double>> {
        fun inside(p: P) = p.x >= endInset - EPS && p.y >= startInset - EPS
        val out = ArrayList<Pair<Double, Double>>(line.size + 2)
        line.forEachIndexed { i, p ->
            val q = if (i == 0) p else line[i - 1]
            if (inside(p) != inside(q)) {
                // The crossing is the last edge met going in, the first going out.
                val cuts = listOfNotNull(cut(q.x, p.x, endInset), cut(q.y, p.y, startInset))
                val t = if (inside(p)) cuts.maxOrNull() else cuts.minOrNull()
                if (t != null) out += (q.x + (p.x - q.x) * t) to (q.y + (p.y - q.y) * t)
            }
            if (inside(p)) out += p.x to p.y
        }
        return out
    }

    companion object {
        private const val SEGMENTS = 48
        private const val EPS = 1e-4
        /** Under a hundredth of a pixel there is no corner to bend. */
        private const val MIN_RADIUS = 0.01

        /** css-borders-4 "normalized superellipse half corner": where the curve crosses its diagonal. */
        fun halfCorner(k: Double): Double {
            if (k.isInfinite()) return if (k > 0) 1.0 else 0.0
            val convex = 0.5.pow(1 / 2.0.pow(abs(k)))
            return if (k < 0) 1 - convex else convex
        }

        private fun cut(from: Double, to: Double, at: Double): Double? =
            if ((from < at) != (to < at)) (at - from) / (to - from) else null

        private fun unit(x: Double, y: Double) = hypot(x, y).let { P(x / it, y / it) }

        private fun between(a: P, b: P, p: P) =
            p.x in min(a.x, b.x) - EPS..max(a.x, b.x) + EPS && p.y in min(a.y, b.y) - EPS..max(a.y, b.y) + EPS

        /** Where two lines (point + direction) meet; null when parallel. */
        private fun meet(a: P, u: P, b: P, v: P): P? {
            val den = u.x * v.y - u.y * v.x
            if (abs(den) < 1e-6) return null
            val t = ((b.x - a.x) * v.y - (b.y - a.y) * v.x) / den
            return P(a.x + u.x * t, a.y + u.y * t)
        }
    }
}
