package com.styleconverter.runtime.typography.inline

// ── Wave 60 — small capitals of a folded member ──────────────────────────
// css-fonts-4 §6.6: where a face has no small capitals the browser draws them
// from the capitals, smaller (Chrome: 0.7 of the size). A member's face is not
// asked whether it has them, so a member with `font-variant-caps: small-caps`
// is always written that way: every stretch of lower case becomes the
// capitals in a span of its own (all of the text for `all-small-caps`).
// Wave 61: and the line's own, where a member of it is without them or of another size.
//
// Twin: Models/DrawnSmallCaps.swift + MemberFace.smallCaps on SwiftUI, which can
// ask the face for the feature first.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.DrawnSmallCaps
import com.styleconverter.runtime.typography.DrawnSmallCaps.FACTOR

internal object MemberSmallCaps {

    /** The letters `font-variant-caps` makes small in [properties]; null for none. */
    fun letters(properties: List<IRProperty>): DrawnSmallCaps.Letters? =
        when (ValueExtractors.extractKeyword(properties.lastOrNull { it.type == "FontVariantCaps" }?.data)?.uppercase()?.replace('-', '_')) {
            "SMALL_CAPS", "PETITE_CAPS" -> DrawnSmallCaps.Letters.LOWER
            "ALL_SMALL_CAPS", "ALL_PETITE_CAPS" -> DrawnSmallCaps.Letters.ALL
            else -> null
        }

    /**
     * Must the fold write the small capitals of the line itself? The label takes 0.7 of the LINE's size for every
     * lower-case letter, so not where a member has `normal` or a size of its own.
     */
    fun writesLine(host: List<IRProperty>, spans: List<InlineRunFold.Span>): Boolean = letters(host) != null &&
        spans.any { it.style.own.smallCaps == DrawnSmallCaps.Letters.NONE || it.style.fontSizePx != null || it.style.fontSizeEm != null }

    /** `font-synthesis` may forbid drawn capitals, and only the label knows whether the face has its own. */
    fun canWriteLine(host: List<IRProperty>): Boolean = host.none { it.type.startsWith("FontSynthesis") }

    /** [spans] and one for every stretch of [text] between them, each with the [letters] of the line it inherits. */
    fun withLine(text: CharSequence, spans: List<InlineRunFold.Span>, letters: DrawnSmallCaps.Letters): List<InlineRunFold.Span> {
        fun small(style: InlineSpanRing.Style) =
            if (style.own.smallCaps != null) style else style.copy(own = style.own.copy(smallCaps = letters))
        val out = spans.mapTo(mutableListOf()) { it.copy(style = small(it.style)) }
        val covered = BooleanArray(text.length) { at -> text[at] == '\n' || text[at] == InlineAtomRing.MARKER }
        for (span in spans) covered.fill(true, span.start, minOf(span.end, text.length))
        var at = 0
        while (at < text.length) {
            var end = at
            while (end < text.length && !covered[end]) end++
            if (end > at) out += InlineRunFold.Span(LINE, at, end, small(InlineSpanRing.Style()))
            at = end + 1
        }
        return out.sortedBy { it.start }
    }

    /** The `memberIndex` of a span that belongs to the line. */
    private const val LINE = -1

    /** [spans] with their small capitals cut out, and [text] with the letters written. */
    fun drawn(text: StringBuilder, spans: List<InlineRunFold.Span>): List<InlineRunFold.Span> =
        spans.flatMap { span -> 
            span.style.own.smallCaps?.takeIf { it != DrawnSmallCaps.Letters.NONE }?.let { cut(text, span, it) } ?: listOf(span) }

    private fun cut(text: StringBuilder, span: InlineRunFold.Span, letters: DrawnSmallCaps.Letters): List<InlineRunFold.Span> {
        val style = span.style
        // The part of the size a px or an em size keeps.
        val small = if (style.fontSizePx != null) style.copy(fontSizePx = style.fontSizePx * FACTOR)
            else style.copy(fontSizeEm = (style.fontSizeEm ?: 1f) * FACTOR)
        val out = mutableListOf<InlineRunFold.Span>()
        var at = span.start
        while (at < span.end) {
            fun isSmall(i: Int) = letters == DrawnSmallCaps.Letters.ALL || text[i].isLowerCase()
            val lower = isSmall(at)
            var end = at + 1
            while (end < span.end && isSmall(end) == lower) end++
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
