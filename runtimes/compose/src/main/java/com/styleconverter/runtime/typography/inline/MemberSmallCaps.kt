package com.styleconverter.runtime.typography.inline

// ── Wave 60 — small capitals of a folded member ──────────────────────────
// css-fonts-4 §6.6: where a face has no small capitals the browser draws them
// from the capitals, smaller (Chrome: 0.7 of the size). No bundled or platform
// face here has them in every weight, so a member with `font-variant-caps:
// small-caps` is written that way: every stretch of lower case becomes the
// capitals in a span of its own.
//
// Twin: Models/DrawnSmallCaps.swift + MemberFace.smallCaps on SwiftUI, which can
// ask the face for the feature first.

internal object MemberSmallCaps {

    /** Chrome's factor (`kSmallCapsFontSizeMultiplier`). */
    const val FACTOR = 0.7f

    /** [spans] with their small capitals cut out, and [text] with the letters written. */
    fun drawn(text: StringBuilder, spans: List<InlineRunFold.Span>): List<InlineRunFold.Span> =
        spans.flatMap { span -> if (span.style.own.smallCaps) cut(text, span) else listOf(span) }

    private fun cut(text: StringBuilder, span: InlineRunFold.Span): List<InlineRunFold.Span> {
        val style = span.style
        // The part of the size a px or an em size keeps.
        val small = if (style.fontSizePx != null) style.copy(fontSizePx = style.fontSizePx * FACTOR)
            else style.copy(fontSizeEm = (style.fontSizeEm ?: 1f) * FACTOR)
        val out = mutableListOf<InlineRunFold.Span>()
        var at = span.start
        while (at < span.end) {
            val lower = text[at].isLowerCase()
            var end = at + 1
            while (end < span.end && text[end].isLowerCase() == lower) end++
            // One letter stays one letter, so no range behind it moves.
            if (lower) for (i in at until end) text.setCharAt(i, text[i].uppercaseChar())
            out += span.copy(start = at, end = end, style = if (lower) small else style,
                // A stated loss is said once.
                statedLossTypes = if (at == span.start) span.statedLossTypes else emptyList())
            at = end
        }
        return out
    }
}
