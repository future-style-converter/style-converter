package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/**
 * `hanging-punctuation` (css-text-3 §8.3), wave 58 lane L27: one mark may stand
 * outside the line box at the start of the first line (`first`), at the end of
 * the last line (`last`), or at the end of any line (`allow-end`, `force-end`).
 * A hanging mark is not counted when the line is fitted; that is the whole
 * effect at a line end. At the start of the text the line moves by the mark's
 * advance. Swift twin: HangingPunctuation.swift, same rules and same names.
 *
 * `allow-end` hangs a stop or comma that does not fit; `force-end` hangs it
 * always, which only a `text-align` other than start can show.
 */
data class HangingPunctuation(
    val first: Boolean = false,
    val last: Boolean = false,
    val end: Boolean = false,
) {

    /** The part of a line that has to fit when it ends here (at most one mark hangs at each end). */
    fun fitting(line: String): String =
        if (end && line.length > 1 && line.last() in STOPS) line.dropLast(1) else line

    /** The mark in front of the text that hangs before the first line. */
    fun leading(text: String): String =
        if (first && text.length > 1 && isOpening(text.first())) text.take(1) else ""

    /**
     * The lines of [text] in a line box [width] wide, or null when nothing hangs
     * at a line end: Minikin, which knows the breaks but not the property, then
     * keeps the run. [keepAll]: `word-break: keep-all`, see [IdeographBreaks.offsets].
     */
    fun lines(text: String, width: Float, hyphenChar: String, measure: (String) -> Float, keepAll: Boolean = false): List<String>? {
        if ((!end && !last) || width <= 0f) return null
        // The last mark can never be the reason for another line.
        val mark = if (last && text.length > 1 && isClosing(text.last())) text.takeLast(1) else ""
        val fit = { line: String -> measure(fitting(line)) }
        val lines = IdeographBreaks.lines(text.dropLast(mark.length), width, hyphenChar, fit, keepAll).toMutableList()
        lines[lines.size - 1] += mark
        val hangs = lines.withIndex().any { (i, line) ->
            val inside = if (i == lines.size - 1) line.dropLast(mark.length) else line
            measure(line) > width && fit(inside) <= width
        }
        return lines.takeIf { hangs }
    }

    companion object {
        private const val TYPE = "HangingPunctuation"

        /** The declared keywords, or null for none. [properties] is the merged list: the property is inherited. */
        fun extract(properties: List<IRProperty>): HangingPunctuation? {
            val data = properties.lastOrNull { it.type == TYPE }?.data as? JsonArray ?: return null
            val words = data.mapNotNull { (it as? JsonPrimitive)?.content?.uppercase() }
            return HangingPunctuation(
                first = "FIRST" in words, last = "LAST" in words,
                end = "ALLOW_END" in words || "FORCE_END" in words,
            ).takeIf { it != HangingPunctuation() }
        }

        /**
         * [properties] of a folded paragraph, with `last` added when the inline
         * child that ends its text has it: the property acts on the text it is
         * declared for, not on the block.
         */
        fun withLastMember(properties: List<IRProperty>, host: IRComponent): List<IRProperty> {
            if (host.runs?.lastOrNull()?.child == null) return properties
            if (host.children?.lastOrNull()?.let { extract(it.properties) }?.last != true) return properties
            val own = properties.lastOrNull { it.type == TYPE }?.data as? JsonArray
            val words = own.orEmpty() + JsonPrimitive("LAST")
            return properties.filter { it.type != TYPE } + IRProperty(TYPE, JsonArray(words))
        }

        /** §8.3's "stops and commas": the ASCII, Arabic and CJK ones. */
        private const val STOPS = ",.\u060C\u06D4\u3001\u3002\uFF0C\uFF0E\uFE50\uFE51\uFE52\uFF61\uFF64"

        /** Ps, Pi, Pf, the two ASCII quotes, and U+3000. */
        private fun isOpening(c: Char) = when (c.category) {
            CharCategory.START_PUNCTUATION, CharCategory.INITIAL_QUOTE_PUNCTUATION,
            CharCategory.FINAL_QUOTE_PUNCTUATION -> true
            else -> c == '\u3000' || c == '"' || c == '\''
        }

        /** Pe, Pi, Pf and the two ASCII quotes. */
        private fun isClosing(c: Char) = when (c.category) {
            CharCategory.END_PUNCTUATION, CharCategory.INITIAL_QUOTE_PUNCTUATION,
            CharCategory.FINAL_QUOTE_PUNCTUATION -> true
            else -> c == '"' || c == '\''
        }
    }
}
