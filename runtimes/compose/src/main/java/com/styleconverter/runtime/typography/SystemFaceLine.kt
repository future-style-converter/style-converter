package com.styleconverter.runtime.typography

// Wave 58 (lane L40, U3) — the baseline of a line whose glyphs Inter lacks.
//
// CSS 2.1 §10.8.1: with a set `line-height` the leading is split around the
// ascent and descent of the element's FIRST font, whichever face draws the
// glyphs. Android splits it around the face it fell back to. The CJK face has an
// ascent of 1.16em against Inter's 0.97em, so such a line stood 3 px too low at
// 25 px (WPT css-counter-styles/cjk-earthly-branch/css3-counter-styles-201).
//
// HalfLeadingBaseline knows the right baseline but refuses a step of 2 px or
// more, because it cannot tell where such a step comes from. This says when it
// comes from the fallback face. That line is also taller than the CSS line box,
// and the line box snap centres it there, which moves its baseline up by half of
// what is too much. The bundled script faces carry Inter's vertical metrics
// (ScriptFallbackFonts) and never need any of it.

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import com.styleconverter.runtime.typography.font.DocumentFontRegistry
import com.styleconverter.runtime.typography.font.ScriptRunSegmenter
import com.styleconverter.runtime.typography.font.ScriptRunSegmenter.TextScript
import kotlin.math.abs

internal object SystemFaceLine {

    /**
     * The step down, in px, that brings the first baseline of [layout] where
     * Chromium has it (HalfLeadingBaseline.deltaY, wider for a system face).
     * [centred]: the caller centres the text in its CSS line boxes.
     */
    fun deltaY(layout: TextLayoutResult, fontSizePx: Float, lineHeightPx: Float, centred: Boolean = true): Float {
        val first = firstFont(layout.layoutInput.style.fontFamily)
        return deltaY(
            // The metrics of any other first font are not known here.
            if (first != null) layout.layoutInput.text.text else "",
            fontSizePx, lineHeightPx, List(layout.lineCount) { layout.getLineBaseline(it) - layout.getLineTop(it) },
            if (centred) layout.size.height else null, first ?: INTER)
    }

    /** Ascent and descent of a font, in em. */
    internal data class Metrics(val ascentEm: Float, val descentEm: Float)

    private val INTER = Metrics(HalfLeadingBaseline.ASCENT_EM, HalfLeadingBaseline.DESCENT_EM)

    /** DejaVu Sans Mono, which Chrome draws `monospace` with, and the Droid Sans Mono of a device. */
    private val MONOSPACE = Metrics(MonospaceFace.ASCENT_EM, MonospaceFace.DESCENT_EM)

    /** The metrics of an element's first font, null when they are not known here. */
    internal fun firstFont(family: FontFamily?): Metrics? = when (family) {
        null, InterFontFamily -> INTER
        // Under its own name, or as the font a document gives that name to.
        FontFamily.Monospace, DocumentFontRegistry.resolve("monospace") -> MONOSPACE
        else -> null
    }

    /**
     * [baselines]: of every line, from the top of that line. [heightPx]: of the
     * text that is centred in its line boxes, null when it starts at their top.
     * [font]: the metrics of the first font.
     */
    fun deltaY(text: String, fontSizePx: Float, lineHeightPx: Float, baselines: List<Float>, heightPx: Int?,
               font: Metrics = INTER): Float {
        val first = baselines.firstOrNull() ?: return 0f
        val plain = HalfLeadingBaseline.deltaY(fontSizePx, lineHeightPx, first)
        if (first <= 0f || !needsSystemFace(text)) return plain
        val up = heightPx?.let { (Math.round(baselines.size * lineHeightPx) - it) / 2 } ?: 0
        // One translation moves all lines. It fits none but the first when the others
        // have another baseline, or are further apart than their CSS boxes.
        if (baselines.any { abs(it - first) >= 1f } || (baselines.size > 1 && up != 0)) return plain
        val wanted = HalfLeadingBaseline.refBaselineFromLineTopPx(
            fontSizePx, lineHeightPx, font.ascentEm, font.descentEm) ?: return 0f
        val step = wanted - (first + up)
        // No face differs from the first font by half the font size.
        return if (abs(step) < fontSizePx / 2f) step else 0f
    }

    /** Does [text] hold a character that neither Inter nor a bundled face draws? */
    fun needsSystemFace(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            if (cp >= FIRST_BEYOND_INTER && NOT_A_SCRIPT.none { cp in it } &&
                ScriptRunSegmenter.scriptOf(cp) == TextScript.DEFAULT) return true
            i += Character.charCount(cp)
        }
        return false
    }

    /** Devanagari; below it only Latin, Greek, Cyrillic and bundled scripts matter here. */
    private const val FIRST_BEYOND_INTER = 0x0900

    /** Latin and Greek extensions, punctuation, symbols; private use to selectors;
     *  half-width forms' specials; everything from the maths letters and emoji on. */
    private val NOT_A_SCRIPT = listOf(0x1D00..0x2DFF, 0xE000..0xF8FF, 0xFB00..0xFB06,
        0xFE00..0xFE0F, 0xFEFF..0xFEFF, 0xFFF0..0xFFFF, 0x1D400..0x1FFFF, 0xE0000..0x10FFFF)
}
