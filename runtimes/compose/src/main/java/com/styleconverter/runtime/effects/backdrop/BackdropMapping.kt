package com.styleconverter.runtime.effects.backdrop

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// Wave 59 (L4) — where a box with a backdrop filter really stands on the page.
//
// The filtered backdrop is a picture of the PAGE: Chrome inverts or blurs what
// is behind a turned box and turns nothing (filter-effects/backdrop-filter-
// transform). So the page is read under the upright bounds of the turned box,
// filtered, and drawn back through the INVERSE of the box's own mapping, which
// the transform above then cancels.
//
// THIS FILE IS A TWIN of StyleEngine/effects/backdrop/BackdropMapping.swift.

/** A plane projection, row-major 3x3, acting on (x, y, 1). Pure numbers. */
internal class BackdropMapping(val m: DoubleArray) {

    /** The image of one point, or null when it lies on or behind the camera. */
    fun map(x: Double, y: Double): DoubleArray? {
        val w = m[6] * x + m[7] * y + m[8]
        if (w <= 1e-6) return null
        return doubleArrayOf((m[0] * x + m[1] * y + m[2]) / w, (m[3] * x + m[4] * y + m[5]) / w)
    }

    /** `this` after [first]: the matrix product this * first. */
    fun after(first: BackdropMapping): BackdropMapping {
        val out = DoubleArray(9)
        for (r in 0 until 3) for (c in 0 until 3) {
            out[r * 3 + c] = (0 until 3).sumOf { m[r * 3 + it] * first.m[it * 3 + c] }
        }
        return BackdropMapping(out)
    }

    /** Null for a box seen edge-on: it shows no backdrop at all. */
    fun inverse(): BackdropMapping? {
        val (a, b, c) = Triple(m[0], m[1], m[2])
        val (d, e, f) = Triple(m[3], m[4], m[5])
        val (g, h, i) = Triple(m[6], m[7], m[8])
        val det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
        if (abs(det) < 1e-9) return null
        return BackdropMapping(doubleArrayOf(
            (e * i - f * h) / det, (c * h - b * i) / det, (b * f - c * e) / det,
            (f * g - d * i) / det, (a * i - c * g) / det, (c * d - a * f) / det,
            (d * h - e * g) / det, (b * g - a * h) / det, (a * e - b * d) / det,
        ))
    }

    /**
     * True when a [width] x [height] box is only MOVED: its page pixels are then
     * copied one to one, without a second drawing through a matrix.
     */
    fun onlyMoves(width: Double, height: Double): Boolean {
        val o = map(0.0, 0.0) ?: return false
        val r = map(width, 0.0) ?: return false
        val b = map(0.0, height) ?: return false
        val e = map(width, height) ?: return false
        fun near(p: DoubleArray, x: Double, y: Double) =
            abs(p[0] - o[0] - x) < MOVE_TOLERANCE && abs(p[1] - o[1] - y) < MOVE_TOLERANCE
        return near(r, width, 0.0) && near(b, 0.0, height) && near(e, width, height)
    }

    /** Upright bounds {left, top, right, bottom} of a box, or null behind the camera. */
    fun bounds(left: Double, top: Double, right: Double, bottom: Double): DoubleArray? {
        val pts = listOf(map(left, top), map(right, top), map(left, bottom), map(right, bottom))
        if (pts.any { it == null }) return null
        val xs = pts.map { it!![0] }
        val ys = pts.map { it!![1] }
        return doubleArrayOf(xs.min(), ys.min(), xs.max(), ys.max())
    }

    /** How much larger a length of the box is on the page (square root of the area factor). */
    fun lengthScale(left: Double, top: Double, right: Double, bottom: Double): Double {
        val area = (right - left) * (bottom - top)
        val p = listOf(map(left, top), map(right, top), map(right, bottom), map(left, bottom))
        if (area <= 0 || p.any { it == null }) return 1.0
        var twice = 0.0
        for (k in 0 until 4) {
            val a = p[k]!!
            val b = p[(k + 1) % 4]!!
            twice += a[0] * b[1] - b[0] * a[1]
        }
        return min(MAX_SCALE, max(0.0, sqrt(abs(twice) / 2 / area)))
    }

    companion object {
        /** Layout works in floats: a hundredth of a pixel is rounding, not a turn. */
        private const val MOVE_TOLERANCE = 0.01
        private const val MAX_SCALE = 100.0

        fun translate(x: Double, y: Double) =
            BackdropMapping(doubleArrayOf(1.0, 0.0, x, 0.0, 1.0, y, 0.0, 0.0, 1.0))

        /**
         * The projection that sends the corners of a [width] x [height] box to
         * [q] = {x,y} of top-left, top-right, bottom-left, bottom-right. Null
         * for a box without area or a collapsed corner set.
         */
        fun fromCorners(width: Double, height: Double, q: DoubleArray): BackdropMapping? {
            if (width <= 0 || height <= 0 || q.any { !it.isFinite() }) return null
            val (dx1, dy1) = q[2] - q[6] to q[3] - q[7]
            val (dx2, dy2) = q[4] - q[6] to q[5] - q[7]
            val (sx, sy) = q[0] - q[2] + q[6] - q[4] to q[1] - q[3] + q[7] - q[5]
            val den = dx1 * dy2 - dx2 * dy1
            if (abs(den) < 1e-9) return null
            val g = (sx * dy2 - dx2 * sy) / den
            val h = (dx1 * sy - sx * dy1) / den
            return BackdropMapping(doubleArrayOf(
                (q[2] - q[0] + g * q[2]) / width, (q[4] - q[0] + h * q[4]) / height, q[0],
                (q[3] - q[1] + g * q[3]) / width, (q[5] - q[1] + h * q[5]) / height, q[1],
                g / width, h / height, 1.0,
            ))
        }
    }
}
