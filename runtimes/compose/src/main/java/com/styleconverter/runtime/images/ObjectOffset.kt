package com.styleconverter.runtime.images

// Wave 60, round 3. `object-position: 10px 5px`, `20% 50%`, `right 10px top 0` (css-images-3
// §4.6, a css-backgrounds-3 <position>): the picture stands at a share of the free room plus a
// distance. Only keywords were read, and every other value was the centre.

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlin.math.roundToInt

/** @param density screen pixels in a css px; the drawing side sets it. */
internal data class ObjectOffset(val x: Axis, val y: Axis, val density: Float = 1f) : Alignment {

    data class Axis(val share: Float, val px: Float = 0f) {
        fun at(free: Int, density: Float) = (free * share + px * density).roundToInt()
    }

    override fun align(size: IntSize, space: IntSize, layoutDirection: LayoutDirection) =
        IntOffset(x.at(space.width - size.width, density), y.at(space.height - size.height, density))

    companion object {
        private val SHARES = mapOf("left" to 0f, "top" to 0f, "center" to 0.5f, "right" to 1f, "bottom" to 1f)
        private val OFFSETS = setOf("percentage", "length", "keyword-offset")

        /** Null when both axes are plain keywords (the caller's) or one cannot be read. */
        fun of(position: JsonObject): ObjectOffset? {
            val axes = listOf(position["x"], position["y"])
            if (axes.none { it is JsonObject && (word(it, "type") in OFFSETS || "px" in it) }) return null
            return ObjectOffset(axis(axes[0]) ?: return null, axis(axes[1]) ?: return null)
        }

        private fun word(o: JsonObject, key: String) = (o[key] as? JsonPrimitive)?.contentOrNull?.lowercase()

        private fun axis(e: JsonElement?): Axis? {
            if (e is JsonPrimitive) return SHARES[e.content.lowercase()]?.let { Axis(it) }
            val o = e as? JsonObject ?: return Axis(0.5f)                 // one value: the other is the centre
            val type = word(o, "type")
            return when (type) {
                "percentage" -> ((o["percentage"] ?: o["value"]) as? JsonPrimitive)?.floatOrNull?.let { Axis(it / 100f) }
                "keyword-offset" -> {
                    val share = SHARES[word(o, "keyword")] ?: return null
                    // `right 10px` counts from the right side.
                    val px = o["offset"]?.let { ValueExtractors.extractDp(it)?.value } ?: return null
                    Axis(share, if (share == 1f) -px else px)
                }
                "keyword" -> SHARES[word(o, "value")]?.let { Axis(it) }
                in SHARES -> Axis(SHARES.getValue(type!!))
                else -> ValueExtractors.extractDp(o)?.let { Axis(0f, it.value) }
            }
        }
    }
}
