package com.styleconverter.runtime.borders.radius

import com.styleconverter.runtime.PropertyRegistry
import com.styleconverter.runtime.PropertyTracker
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/**
 * The css-borders-4 `corner-*-shape` of each corner, as its superellipse parameter: 1 is `round`
 * (the initial value), 0 `bevel`, -1 `scoop`, 2 `squircle`, ±infinity `square` / `notch`.
 * The corners are named like the radii of [BorderRadiusConfig], which they bend.
 */
data class CornerShapes(
    val topStart: Float = ROUND,
    val topEnd: Float = ROUND,
    val bottomEnd: Float = ROUND,
    val bottomStart: Float = ROUND,
) {
    /** Every corner is the plain quarter ellipse: the painters keep their rounded-rectangle route. */
    val isRound: Boolean
        get() = topStart == ROUND && topEnd == ROUND && bottomEnd == ROUND && bottomStart == ROUND

    companion object {
        const val ROUND = 1f
    }
}

/** Reads the corner shapes of one element; [BorderRadiusExtractor] stores them beside the radii. */
internal object CornerShapesExtractor {
    // Wire keywords (CornerShapeValue.kt); every other value is the bare parameter.
    private val KEYWORDS = mapOf(
        "ROUND" to CornerShapes.ROUND, "BEVEL" to 0f, "SCOOP" to -1f, "SQUIRCLE" to 2f,
        "SQUARE" to Float.POSITIVE_INFINITY, "NOTCH" to Float.NEGATIVE_INFINITY,
    )

    private val NAMES = setOf(
        "CornerTopLeftShape", "CornerTopRightShape", "CornerBottomRightShape", "CornerBottomLeftShape",
        "CornerStartStartShape", "CornerStartEndShape", "CornerEndEndShape", "CornerEndStartShape",
    )

    init {
        PropertyRegistry.migrated(*NAMES.toTypedArray(), owner = "borders/radius")
    }

    /** The physical and flow-relative names share a slot, as the radii do; the last declaration wins. */
    fun extract(properties: List<Pair<String, JsonElement?>>): CornerShapes {
        var shapes = CornerShapes()
        for ((type, data) in properties) {
            if (!isCornerShape(type)) continue
            val k = parameter(data)
            if (k == null) {
                runCatching { PropertyTracker.logUnhandled(type, "unknown corner shape $data") }   // Log.w is a stub on the JVM
                continue
            }
            shapes = when (type) {
                "CornerTopLeftShape", "CornerStartStartShape" -> shapes.copy(topStart = k)
                "CornerTopRightShape", "CornerStartEndShape" -> shapes.copy(topEnd = k)
                "CornerBottomRightShape", "CornerEndEndShape" -> shapes.copy(bottomEnd = k)
                "CornerBottomLeftShape", "CornerEndStartShape" -> shapes.copy(bottomStart = k)
                else -> shapes   // unreachable: isCornerShape
            }
        }
        return shapes
    }

    /** One of the eight names above. */
    fun isCornerShape(type: String): Boolean = type in NAMES

    /** A keyword or a number; null for anything else (the corner stays as it was). */
    private fun parameter(data: JsonElement?): Float? {
        val p = data as? JsonPrimitive ?: return null
        return if (p.isString) KEYWORDS[p.content.uppercase()] else p.doubleOrNull?.toFloat()
    }
}
