package com.styleconverter.runtime.transforms

import androidx.compose.ui.geometry.Offset
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.effects.EffectsFacade
import com.styleconverter.runtime.effects.backdrop.BackdropMapping
import com.styleconverter.runtime.effects.backdrop.BackdropRoot
import kotlinx.serialization.json.JsonElement
import kotlin.math.abs

// Wave 59 (L4) — the shared 3D space of `transform-style: preserve-3d`
// (css-transforms-2 §4.1.2). Its boxes are not drawn over each other in
// document order: at every point the one nearest to the viewer is seen, and
// two boxes that pass through each other are cut along the line where they
// meet (css-transforms/3dtransform-and-position-sticky-001, css-transform-3d-
// transform-style).
//
// The boxes stay where the tree draws them. A box instead LEAVES OUT the part
// that an earlier box of the space hides ([PlaneCut.hidden]): the difference in
// depth of two planes is a linear function of the place, so that part is a
// polygon in the box's own coordinates. Order and cut are then one rule.
//
// LIMITS, named: only a box with an opaque background and square corners hides
// others ([Space3D.isOpaque]); a box that is itself preserve-3d is not cut,
// because its children would be cut with it; what overflows a box hides nothing.
//
// THIS FILE IS A TWIN of StyleEngine/transforms/Space3D.swift.

/** One opaque box: where its plane lies in the space, and its rectangle on that plane. */
internal class Plane3D(val matrix: Mat4, val left: Double, val top: Double, val right: Double, val bottom: Double)

/** The boxes of one shared space, in the order they are painted. */
internal class Space3D {
    private val planes = LinkedHashMap<Any, Plane3D>()

    /** Noted while drawing. A box drawn again keeps its place in the order. */
    fun note(owner: Any, plane: Plane3D?) {
        if (plane == null) planes.remove(owner) else planes[owner] = plane
    }

    /** The boxes painted before [owner]. */
    fun before(owner: Any): List<Plane3D> = planes.entries.takeWhile { it.key !== owner }.map { it.value }

    companion object {
        /** Properties that leave holes in the box or hide it: such a box hides nothing here. */
        private val SEE_THROUGH = setOf("ClipPath", "MaskImage", "Filter", "MixBlendMode", "BackgroundClip", "Visibility")

        /** Does the element's background cover its border box completely? */
        fun isOpaque(properties: List<IRProperty>): Boolean {
            val last = properties.associateBy { it.type }
            if (last.keys.any { it in SEE_THROUGH || (it.startsWith("Border") && it.endsWith("Radius")) }) return false
            if ("Opacity" in last) return false
            val color = last["BackgroundColor"]?.let { ValueExtractors.extractColor(it.data) } ?: return false
            return color.alpha >= 1f
        }

        /**
         * The USED transform-style (§4.1.1): preserve-3d, unless a property that
         * needs the content in one flat picture forces `flat`.
         */
        fun preserves3d(properties: List<IRProperty>): Boolean {
            fun keyword(type: String) = properties.lastOrNull { it.type == type }
                ?.let { ValueExtractors.extractKeyword(it.data) }?.uppercase()?.replace('-', '_')
            if (keyword("TransformStyle") != "PRESERVE_3D") return false
            val clips = listOf("OverflowX", "OverflowY").any { (keyword(it) ?: "VISIBLE") !in setOf("VISIBLE", "CLIP") }
            if (clips) return false
            val pairs: List<Pair<String, JsonElement?>> = properties.map { it.type to it.data }
            return !BackdropRoot.establishes(pairs, EffectsFacade.extractConfig(pairs))
        }
    }
}

/** Pure geometry of one box hidden by another. */
internal object PlaneCut {
    /** Two planes nearer to each other than this many px are one plane: document order decides. */
    private const val SAME_PLANE = 0.05

    /**
     * The part of the plane [behind] that [front] covers, as a polygon in the
     * coordinates of [behind]; empty when it is nowhere nearer to the viewer.
     */
    fun hidden(front: Plane3D, behind: Mat4): List<Offset> {
        val toScreen = homography(behind)
        val fromFront = homography(front.matrix)
        // Edge-on boxes have no area on the screen.
        val back = back(toScreen) ?: return emptyList()
        val frontBack = back(fromFront) ?: return emptyList()
        // Depth of the front plane as a row over screen points, times the
        // mapping of the other plane; minus that plane's own depth row.
        val nearer = times(times(depth(front.matrix), frontBack.m), toScreen.m)
        depth(behind).forEachIndexed { i, own -> nearer[i] -= own }
        fun gap(p: DoubleArray) = nearer[0] * p[0] + nearer[1] * p[1] + nearer[2]

        val corners = listOf(
            front.left to front.top, front.right to front.top, front.right to front.bottom, front.left to front.bottom,
        ).map { (x, y) ->
            // Behind the camera: no cut rather than a wrong one.
            val s = fromFront.map(x, y) ?: return emptyList()
            back.map(s[0], s[1]) ?: return emptyList()
        }
        if (corners.none { gap(it) > SAME_PLANE }) return emptyList()
        // Cut the box along the line where the two planes meet.
        val out = ArrayList<Offset>()
        for (k in corners.indices) {
            val a = corners[k]
            val b = corners[(k + 1) % corners.size]
            val ga = gap(a)
            val gb = gap(b)
            if (ga >= 0) out += Offset(a[0].toFloat(), a[1].toFloat())
            if ((ga >= 0) != (gb >= 0)) {
                val t = ga / (ga - gb)
                out += Offset((a[0] + t * (b[0] - a[0])).toFloat(), (a[1] + t * (b[1] - a[1])).toFloat())
            }
        }
        return out
    }

    /** Does the plane show its front? (§5: a hidden back face covers nothing.) */
    fun facesViewer(m: Mat4): Boolean {
        val h = m.planeHomography()
        val a = h[0] * (h[4] * h[8] - h[5] * h[7])
        val b = h[1] * (h[3] * h[8] - h[5] * h[6])
        val c = h[2] * (h[3] * h[7] - h[4] * h[6])
        return a - b + c > 0f
    }

    /** From the screen back to a plane; null for one seen edge-on (cos 90° is 4e-8 in floats, not 0). */
    fun back(h: BackdropMapping): BackdropMapping? = h.inverse()?.takeIf { inv -> inv.m.all { abs(it) < 1e6 } }

    fun homography(m: Mat4): BackdropMapping {
        val h = m.planeHomography()
        return BackdropMapping(DoubleArray(9) { h[it].toDouble() })
    }

    private fun depth(m: Mat4) = doubleArrayOf(m.at(2, 0).toDouble(), m.at(2, 1).toDouble(), m.at(2, 3).toDouble())

    private fun times(row: DoubleArray, m: DoubleArray) =
        DoubleArray(3) { c -> row[0] * m[c] + row[1] * m[3 + c] + row[2] * m[6 + c] }
}
