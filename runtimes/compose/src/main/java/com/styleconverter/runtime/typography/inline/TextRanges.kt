package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L47) — `meta.textStyles` and a ranged entry of `meta.decorations` count UTF-16 units of the
// component's text (schema/spec/04-metadata-fields.md). Code that changes the text, or gives it to another box, has to
// take the ranges along; every such place does it here. Twin: TextRanges.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDecoration

internal object TextRanges {

    /** [c], whose text got [by] characters in front of it. */
    fun moved(c: IRComponent, by: Int): IRComponent = if (by == 0) c else fitted(c, by, Int.MAX_VALUE)

    /** [c], whose text ends after [length] characters now; what stands behind them is no longer its own. */
    fun cut(c: IRComponent, length: Int): IRComponent = fitted(c, 0, length)

    /**
     * [box], whose text is what [source] has between [from] and [to]. A line under the WHOLE text stays with [source]:
     * its children receive that one anyway (DecorationPropagation), and never a ranged one.
     */
    fun taken(box: IRComponent, source: IRComponent, from: Int = 0, to: Int = source._text.orEmpty().length): IRComponent {
        val lines = source.decorations?.filter(::isRanged)?.takeIf { it.isNotEmpty() }
        if (source.textStyles == null && lines == null) return box
        return fitted(box.copy(textStyles = source.textStyles, decorations = lines), -from, to - from)
    }

    private fun isRanged(d: IRDecoration) = d.start != null || d.end != null

    /** Every range moved by [by] and cut to a text of [length] characters; one with nothing left goes. */
    private fun fitted(c: IRComponent, by: Int, length: Int): IRComponent {
        if (c.textStyles == null && c.decorations?.any(::isRanged) != true) return c
        // Long: a document may name an offset near the largest Int.
        fun at(offset: Int) = (offset.toLong() + by).coerceIn(0L, length.toLong()).toInt()
        return c.copy(
            textStyles = c.textStyles?.map { it.copy(start = at(it.start), end = at(it.end)) }
                ?.filter { it.start < it.end }?.ifEmpty { null },
            // An empty list stays: it says "no lines", an absent one hands over to `text-decoration-line`.
            decorations = c.decorations?.map { if (isRanged(it)) it.copy(start = at(it.start ?: 0), end = at(it.end ?: Int.MAX_VALUE)) else it }
                ?.filter { !isRanged(it) || it.start!! < it.end!! },
        )
    }
}
