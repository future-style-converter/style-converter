package com.styleconverter.runtime.core.variables

// ── Wave 61 — a share of a side, kept until the side is known (repair R2) ─
//
// Radii, a tile's size and place and a translation count their percentages from the box
// itself, which only the painter knows. A plain percentage is a fraction; a share beside
// a length (`calc(50% - 8px)`, `min(50%, 1em)`) stays its text, and LengthShare reads it
// when the side comes.

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** @param fraction 0.5 for 50%, read when there is no [text]. */
data class SideShare(val fraction: Float, val text: String? = null) {

    /** Device pixels where the whole side is [side] device pixels. */
    fun px(side: Float, density: Float): Float {
        val text = text ?: return side * fraction
        return LengthShare.px(text, side / density)?.times(density) ?: 0f
    }

    /** As [px] for what is a size: math below zero counts as zero (css-values-4 §10.12). */
    fun size(side: Float, density: Float): Float = px(side, density).coerceAtLeast(0f)

    companion object {
        /** The text of `{"expr":…}` or `{"type":"raw","value":…}` when it can be read once the side is known. */
        fun readable(value: JsonElement?): String? {
            val obj = value as? JsonObject
            val text = (obj?.get("expr") ?: obj?.get("value") ?: value) as? JsonPrimitive
            return text?.takeIf { it.isString }?.contentOrNull?.takeIf { LengthShare.px(it, 100f) != null }
        }

        /** That text as a share, or null. */
        fun ofText(value: JsonElement?): SideShare? = readable(value)?.let { SideShare(0f, it) }
    }
}
