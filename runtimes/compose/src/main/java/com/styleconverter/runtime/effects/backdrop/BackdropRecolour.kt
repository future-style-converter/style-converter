package com.styleconverter.runtime.effects.backdrop

import com.styleconverter.runtime.effects.filter.FilterApplier
import com.styleconverter.runtime.effects.filter.FilterConfig
import com.styleconverter.runtime.effects.filter.FilterFunction
import kotlin.math.roundToInt

/**
 * Wave 59 (L9) — the backdrop functions that are one colour matrix: brightness, contrast, grayscale, hue-rotate,
 * saturate and sepia (filter-effects-1 §6.1). `backdrop-filter: blur(20px) saturate(180%)` is the usual frosted bar of
 * a real page; its second half used to refuse the whole chain.
 *
 * The matrix is the one the element's own `filter` uses, so the two properties cannot drift apart.
 * Twin: BackdropRecolour.swift.
 */
object BackdropRecolour {

    /** The step for [function], or null when it is not a colour function. */
    fun step(function: FilterFunction): BackdropOp.Recolour? {
        // Invert keeps its own op: its pixels are pinned by the scored pages.
        if (function is FilterFunction.Invert) return null
        val matrix = FilterApplier.generateColorMatrix(FilterConfig(filters = listOf(function))) ?: return null
        return BackdropOp.Recolour(matrix.values.toList())
    }

    /**
     * [step] over an ARGB patch, in place. Each function clamps its result (§5), so the next one starts in range.
     * A chain that needs this between two functions is drawn here ([BackdropChain.clampsBetween]), a single one may
     * be a platform colour filter.
     */
    fun apply(pixels: IntArray, step: BackdropOp.Recolour) {
        val m = step.matrix
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = ((p ushr 16) and 0xFF).toFloat()
            val g = ((p ushr 8) and 0xFF).toFloat()
            val b = (p and 0xFF).toFloat()
            // Row-major 4 by 5; the fifth column is in 0..255. The colours are not premultiplied: alpha stays.
            fun channel(row: Int): Int {
                val sum = m[row] * r + m[row + 1] * g + m[row + 2] * b + m[row + 4]
                return sum.roundToInt().coerceIn(0, 255)
            }
            pixels[i] = (p and 0xFF000000.toInt()) or (channel(0) shl 16) or (channel(5) shl 8) or channel(10)
        }
    }
}
