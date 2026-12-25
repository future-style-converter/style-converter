package com.styleconverter.runtime.effects.clip

// Independent corner radii of inset() / xywh() — the wire's `roundCorners`
// (wave 56, L9 U4): `{"h":[TL,TR,BR,BL], "v":[…]?}`, each an IRLength, written
// by the converter for `round 50% 50% 0 0` and `round 10px / 5px`. The
// one-value `round` keeps its older field and path. Twin of the SwiftUI
// runtime's ClipRoundCorners.swift.

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** One axis of one corner: a length, or a 0..1 fraction of the reference box. */
data class ClipRadiusAxis(val length: Dp = 0.dp, val fraction: Float? = null) {
    /** Used px before the overlap rule; [extent] is the box side on this axis. */
    fun toPx(extent: Float, density: Density): Float =
        maxOf(0f, fraction?.let { it * extent } ?: with(density) { length.toPx() })
}

/** Radii in CSS order: top-left, top-right, bottom-right, bottom-left. */
data class ClipCornerRadii(val horizontal: List<ClipRadiusAxis>, val vertical: List<ClipRadiusAxis>) {

    /**
     * [rect] with these corners. Percentages take the REFERENCE box's sides
     * (Blink's BasicShapeInset; WPT clip-path-inset-round-percent), then the
     * css-backgrounds-3 §5.5 overlap rule scales ALL radii by the smallest
     * `side / sum of its two radii` below 1, measured on [rect] itself.
     */
    fun roundRect(rect: Rect, reference: Size, density: Density): RoundRect {
        val h = horizontal.map { it.toPx(reference.width, density) }
        val v = vertical.map { it.toPx(reference.height, density) }
        // A side only constrains the radii when they do not fit on it.
        fun fit(side: Float, sum: Float) = if (sum > side && sum > 0f) maxOf(0f, side) / sum else 1f
        val f = minOf(
            minOf(fit(rect.width, h[0] + h[1]), fit(rect.width, h[3] + h[2])),
            minOf(fit(rect.height, v[0] + v[3]), fit(rect.height, v[1] + v[2])),
        )
        val c = List(4) { CornerRadius(h[it] * f, v[it] * f) }
        return RoundRect(rect, c[0], c[1], c[2], c[3])
    }

    companion object {
        /**
         * Reads the wire object, or null when it is absent or malformed. An
         * axis in a unit with no px here (em, vw) reads as 0, like `round`.
         */
        fun fromWire(node: JsonElement?): ClipCornerRadii? {
            val obj = node as? JsonObject ?: return null
            fun axes(key: String): List<ClipRadiusAxis>? = (obj[key] as? JsonArray)?.takeIf { it.size == 4 }?.map {
                ClipRadiusAxis(ValueExtractors.extractDp(it) ?: 0.dp, ClipPathExtractor.percentFraction(it))
            }
            val h = axes("h") ?: return null
            // No `v`: the vertical radii repeat the horizontal values.
            return ClipCornerRadii(h, axes("v") ?: h)
        }
    }
}
