package com.styleconverter.runtime.typography

// ── Wave 60, 61 — small capitals of a face without them ──────────────────
//
// css-fonts-4 §6.6: where a face has no small capitals the browser draws them from the
// capitals, smaller (Chrome: 0.7 of the size). `small-caps` changes the lower case only;
// `all-small-caps` makes the whole text smaller, digits and signs with it. No face has
// petite capitals here, so `petite-caps` and `all-petite-caps` are the small ones, as §6.6
// has it.
//
// Inter has its own (`smcp`, `c2sc`) and draws them through the font features.
//
// Twin: Models/DrawnSmallCaps.swift on SwiftUI.

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

object DrawnSmallCaps {

    /** Chrome's factor (`kSmallCapsFontSizeMultiplier`). */
    const val FACTOR = 0.7f

    /** Which letters become small; NONE is `normal` in a line that has small capitals. */
    enum class Letters { NONE, LOWER, ALL }

    fun of(caps: FontVariantCaps?): Letters? = when (caps) {
        FontVariantCaps.SMALL_CAPS, FontVariantCaps.PETITE_CAPS -> Letters.LOWER
        FontVariantCaps.ALL_SMALL_CAPS, FontVariantCaps.ALL_PETITE_CAPS -> Letters.ALL
        else -> null
    }

    /** Has the face of [family] small capitals of its own? */
    fun hasThem(family: FontFamily?): Boolean = family == null || family == InterFontFamily

    /** [text] with its small capitals as capitals of [FACTOR] of the size. */
    fun drawn(text: String, fontSizeSp: Float, letters: Letters): AnnotatedString = buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            fun isSmall(at: Int) = letters == Letters.ALL || text[at].isLowerCase()
            val small = isSmall(i)
            var j = i
            while (j < text.length && isSmall(j) == small) j++
            val run = text.substring(i, j)
            if (small) {
                pushStyle(SpanStyle(fontSize = (fontSizeSp * FACTOR).sp))
                append(run.uppercase())
                pop()
            } else append(run)
            i = j
        }
    }
}
