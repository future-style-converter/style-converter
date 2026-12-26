package com.styleconverter.runtime.typography

import androidx.compose.ui.text.font.FontFamily

/**
 * The vertical metrics of the monospaced face. Droid Sans Mono, which is
 * Android's `monospace`, DejaVu Sans Mono and Menlo all have these.
 * Inter's are in [HalfLeadingBaseline].
 */
internal object MonospaceFace {
    const val ASCENT_EM = 1901f / 2048f
    const val DESCENT_EM = 483f / 2048f

    /** Is [family] what CSS `monospace` gives? A host may have registered a file under that name. */
    fun isFirst(family: FontFamily?): Boolean = family != null && family == CssFontFamilyResolver.resolveEntry("monospace")

    /** Ascent and descent at [fontSizePx], each in whole px as Blink rounds them. */
    fun contentArea(fontSizePx: Float): Pair<Float, Float> =
        HalfLeadingBaseline.blinkRound(ASCENT_EM * fontSizePx).toFloat() to
            HalfLeadingBaseline.blinkRound(DESCENT_EM * fontSizePx).toFloat()
}
