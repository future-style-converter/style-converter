package com.styleconverter.runtime.typography.inline

// Wave 58 (item 58.37) — the bold and the slanted words of a sentence whose <strong> / <em> the
// producer folded into it (`meta.textStyles`). They become the spans the label already draws for a
// folded member (InlineSpanContent.overlay), so one mechanism paints both. Twin: PhraseStyles.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRTextStyle
import com.styleconverter.runtime.core.types.ValueExtractors

internal object PhraseStyles {

    /**
     * The spans of [styles], or null when there are none to draw.
     *
     * @param text the component's text; a range past its end is dropped, and that is logged.
     * @param properties the component's declarations, for the weight `bolder` counts from.
     * @param shifted true when the label puts a list marker before the text: the offsets would
     *   then name other letters, so the words stay plain and that is logged.
     */
    fun spans(
        styles: List<IRTextStyle>?,
        text: String?,
        properties: List<IRProperty>,
        shifted: Boolean = false,
    ): List<InlineRunFold.Span>? {
        if (styles.isNullOrEmpty() || text.isNullOrEmpty()) return null
        if (shifted) {
            PropertyTracker.markUnhandled("TextStyles::behind-list-marker")
            return null
        }
        val weight = ValueExtractors.extractFontWeight(
            properties.lastOrNull { it.type == "FontWeight" }?.data) ?: 400
        return styles.mapIndexedNotNull { index, s ->
            if (s.end > text.length) {
                PropertyTracker.markUnhandled("TextStyles::range-past-text")
                return@mapIndexedNotNull null
            }
            val style = InlineSpanRing.Style(
                fontWeight = if (s.bolder) bolder(weight) else null,
                italic = s.italic,
            )
            InlineRunFold.Span(memberIndex = index, start = s.start, end = s.end, style = style)
        }.takeIf { it.isNotEmpty() }
    }

    /** css-fonts-4 §2.2.1, the `bolder` column of the relative-weight table. */
    fun bolder(inherited: Int): Int = when {
        inherited < 350 -> 400
        inherited < 550 -> 700
        else -> maxOf(inherited, 900)
    }
}
