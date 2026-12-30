package com.styleconverter.runtime.core.renderer

// Wave 61 — the x-height and the height of the capitals of a face, for `ex` and `cap` (css-values-4 §6.1.1), as shares
// of the font size. Android has no call for them: the outlines of a flat "x" and "H" are measured once per face, at a
// size where a pixel is a thousandth. The bundled Inter needs a Context to be read, which nobody has when a document is
// composed; its numbers are the font file's own (GlyphHeightsTest reads the file).
//
// SwiftUI asks CoreText (FontUnits.swift).

import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.text.font.FontFamily
import com.styleconverter.runtime.spacing.ChUnitMetrics

internal object GlyphHeights {

    private const val PROBE = 1000f
    private val cache = HashMap<Pair<String, String>, Double?>()

    /** Null where nothing can be measured (JVM tests, a face without the letter). */
    fun xHeight(family: FontFamily?): Double? = of(family, "x", ChUnitMetrics.Inter.X_HEIGHT)
    fun capHeight(family: FontFamily?): Double? = of(family, "H", ChUnitMetrics.Inter.CAP_HEIGHT)

    private fun of(family: FontFamily?, letter: String, inter: Double): Double? {
        if (ChUnitMetrics.paintsInter(family)) return inter
        val key = ChUnitMetrics.cacheName(family) to letter
        synchronized(cache) { if (key in cache) return cache[key] }
        val height = runCatching {
            val bounds = Rect()
            Paint().apply { typeface = ChUnitMetrics.typefaceOf(family); textSize = PROBE }.getTextBounds(letter, 0, 1, bounds)
            (bounds.height() / PROBE).toDouble().takeIf { it > 0 }
        }.getOrNull()
        synchronized(cache) { cache[key] = height }
        return height
    }
}
