package com.styleconverter.runtime.core.variables

// ── Wave 61 — a share and a length together (repair R2) ──────────────────
//
// `calc(50% - 8px)`, `min(5ch, 30%)`, `clamp(16px, 40%, 48px)`: css-values-4 §10.9 gives
// such an expression a type "length with percentages", and its pixels are known where the
// size is known that the property's percentage counts from. This is the one evaluator for
// that: the place that knows its basis asks [LengthShare.px], a place that needs the share
// and the pixels apart asks [LengthShare.split].
//
// em, rem and the font units have their pixels by now (ComputedLengths). Page units have
// them when the caller names the page. Whatever is not known makes null: the caller takes
// the property's initial value and logs. Never NaN, never infinite.
//
// Twin: StyleEngine/core/variables/LengthShare.swift on SwiftUI.

import com.styleconverter.runtime.core.expressions.TypedCalc
import kotlin.math.abs

internal object LengthShare {

    /** The page, for `vw` and its kind. */
    data class Page(val width: Float, val height: Float)

    /** @param share 0.5 for 50%. */
    data class Parts(val share: Float, val px: Float)

    /** Pixels of [text] (`calc(…)`, `min(…)`, `50%`, `12px`, `0`) where 100% is [basis]; null is not readable. */
    fun px(text: String, basis: Float, page: Page? = null): Float? = value(text, basis.toDouble(), page)?.toFloat()?.takeIf { it.isFinite() }

    /** The share and the pixels [text] is the sum of. Null when it is no such sum
     *  (`min(50%, 40px)`): then only [px] with the basis tells. */
    fun split(text: String, page: Page? = null): Parts? {
        val none = value(text, 0.0, page) ?: return null
        val share = ((value(text, 1000.0, page) ?: return null) - none) / 1000
        for (basis in PROBES) {
            val found = value(text, basis, page) ?: return null
            if (abs(found - none - share * basis) > 1e-6 * maxOf(1.0, basis)) return null
        }
        return Parts(share.toFloat(), none.toFloat())
    }

    /** Whether [split] can take [text] apart. */
    fun isLinear(text: String, page: Page? = null): Boolean = split(text, page) != null

    /** Sizes that are no multiple of a rounding step, and one that every bound in px lies below. */
    private val PROBES = doubleArrayOf(1.3, 517.7, 1_000_003.9)

    private fun value(text: String, basis: Double, page: Page?): Double? {
        if (!basis.isFinite()) return null
        // 0 is a length without a unit (css-values-4 §6).
        text.trim().toDoubleOrNull()?.let { return if (it == 0.0) 0.0 else null }
        return TypedCalc.px(text, TypedCalc.Bases(
            percent = basis, viewportWidth = page?.width?.toDouble(), viewportHeight = page?.height?.toDouble()))
    }
}
