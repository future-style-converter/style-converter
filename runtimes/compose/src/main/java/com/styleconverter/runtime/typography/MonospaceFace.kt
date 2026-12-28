package com.styleconverter.runtime.typography

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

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

    /**
     * css-fonts-4 §2.8, `font-synthesis-weight | -style: none`: [style] without a weight or a slant the face lacks. The
     * platform's monospace has one face and thickens it itself, below Compose: it is asked for the weight it has.
     */
    fun plain(style: TextStyle, allowed: FontSynthesisConfig): TextStyle =
        if (allowed.weight && allowed.style) style else style.copy(fontSynthesis = allowed.allowed,
            fontWeight = if (!allowed.weight && isFirst(style.fontFamily)) FontWeight.Normal else style.fontWeight)

    /** Ascent and descent at [fontSizePx], each in whole px as Blink rounds them. */
    fun contentArea(fontSizePx: Float): Pair<Float, Float> =
        HalfLeadingBaseline.blinkRound(ASCENT_EM * fontSizePx).toFloat() to
            HalfLeadingBaseline.blinkRound(DESCENT_EM * fontSizePx).toFloat()
}
