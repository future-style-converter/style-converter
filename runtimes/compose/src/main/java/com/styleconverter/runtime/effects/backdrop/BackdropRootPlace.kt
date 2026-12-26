package com.styleconverter.runtime.effects.backdrop

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

// Wave 59 (L4) — where the picture of a backdrop root lies in the root's OWN,
// untransformed space. The elements below measure themselves in that space, so
// a scaled or turned root keeps an upright picture; what has to be right is
// that the picture holds everything of the root that is seen on the page.
//
// THIS FILE IS A TWIN of StyleEngine/effects/backdrop/BackdropRootPlace.swift.

/** A point p of the root's box lies at `(p + ([left], [top])) * [scale]` on its picture. */
internal class BackdropRootPlace(
    val left: Double,
    val top: Double,
    /** Picture pixels per px of the box: about what the page itself shows. */
    val scale: Double,
    val width: Int,
    val height: Int,
    /** The picture lies on the canvas as the page does, frame around the page included. */
    val onPage: Boolean,
) {
    companion object {
        /** No picture grows larger than this many canvases along one axis. */
        private const val MOST = 4.0

        /**
         * [mapping]: the plane of the root's [boxWidth] x [boxHeight] box on the
         * canvas, null for a box without area. [atX]/[atY]: its corner there.
         * [frame]: the band around the page; nothing lies left of or above the page.
         */
        fun of(
            mapping: BackdropMapping?, boxWidth: Double, boxHeight: Double, atX: Double, atY: Double,
            canvasWidth: Int, canvasHeight: Int, frame: Double,
        ): BackdropRootPlace {
            val page = BackdropRootPlace(atX, atY, 1.0, canvasWidth, canvasHeight, onPage = true)
            if (mapping == null || mapping.onlyMoves(boxWidth, boxHeight)) return page
            // Edge-on, or a page corner behind the camera: such a root shows next to nothing.
            val seen = mapping.inverse()
                ?.bounds(frame, frame, canvasWidth.toDouble(), canvasHeight.toDouble()) ?: return page
            val (l, t, r, b) = seen
            val scale = minOf(
                mapping.lengthScale(0.0, 0.0, boxWidth, boxHeight),
                MOST * canvasWidth / (r - l), MOST * canvasHeight / (b - t),
            )
            if (!(scale > 0)) return page
            // Whole pixels, so that an upright edge of the root stays sharp.
            val x = floor(l * scale)
            val y = floor(t * scale)
            return BackdropRootPlace(
                left = -x / scale, top = -y / scale, scale = scale,
                width = min(ceil(r * scale) - x, MOST * canvasWidth).toInt().coerceAtLeast(1),
                height = min(ceil(b * scale) - y, MOST * canvasHeight).toInt().coerceAtLeast(1),
                onPage = false,
            )
        }
    }
}
