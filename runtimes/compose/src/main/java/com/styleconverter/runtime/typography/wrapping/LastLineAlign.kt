package com.styleconverter.runtime.typography.wrapping

// Wave 60, round 8 — `text-align-last` (css-text-3 §7.2) and the methods of `text-justify` (§7.3), which Compose does
// not know. A run that declares one is broken by GreedyLineBreaker, so its lines are known: each last line gets its
// own side (a paragraph of its own), and the free room of a justified line goes between its letters
// (`inter-character`), nowhere (`none`) or, for any other method, between its words (BrokenRunJustify).
// Twin: LastLineAlign.swift on SwiftUI.

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

internal class LastLineAlign private constructor(
    /** The side of the last line, or null when `text-align` says it. */
    val last: TextAlign?,
    /** Is the last line filled like the lines above it? */
    val fillsLast: Boolean,
    private val method: String,
) {
    /** The lines of a text, and which of them end the text or stand before a forced break: `text-align-last` is theirs. */
    class Lines(val all: List<String>, val last: Set<Int>)

    /**
     * How much each letter (or, with [words], each space) of a line grows, in css px.
     * @param justified `text-align: justify`: the lines above a last one are filled as well.
     */
    fun growth(lines: Lines, width: Float, justified: Boolean, measure: (String) -> Float): List<Float> = lines.all.mapIndexed { index, line ->
        val gaps = if (words) line.count { it == ' ' || it == '\u00A0' } else line.length - 1
        if (method == "NONE" || gaps <= 0 || !(if (index in lines.last) fillsLast else justified)) 0f
        else ((width - measure(line)) / gaps).coerceAtLeast(0f)
    }

    val words: Boolean get() = method != "INTER_CHARACTER" && method != "DISTRIBUTE"

    /** Each letter of a line but its last one followed by the growth of the line; [spacingSp] makes a letter spacing of it. */
    fun lettersApart(text: AnnotatedString, growth: List<Float>, spacingSp: (Float) -> Float): AnnotatedString {
        val out = AnnotatedString.Builder(text)
        var from = 0
        text.text.split('\n').forEachIndexed { index, line ->
            val extra = growth.getOrElse(index) { 0f }
            if (extra > 0f && line.length > 1) out.addStyle(SpanStyle(letterSpacing = spacingSp(extra).sp), from, from + line.length - 1)
            from += line.length + 1
        }
        return out.toAnnotatedString()
    }

    /** [text] with its [lasts] on their own side: each is a paragraph of its own, which ends the line above without a `\n`. */
    fun sided(text: AnnotatedString, lasts: Set<Int>): AnnotatedString {
        val side = last ?: return text
        val out = AnnotatedString.Builder()
        var from = 0                    // of the line
        var open = 0                    // of the lines that are not out yet
        text.text.split('\n').forEachIndexed { index, line ->
            val end = from + line.length
            if (index in lasts) {
                if (open < from) out.append(text.subSequence(open, from - 1))
                val at = out.length
                out.append(text.subSequence(from, end))
                out.addStyle(ParagraphStyle(textAlign = side), at, out.length)
                open = end + 1
            }
            from = end + 1
        }
        if (open < text.length) out.append(text.subSequence(open, text.length))
        return out.toAnnotatedString()
    }

    companion object {
        /**
         * [text] cut into lines of [width], or null when a line is empty: an empty paragraph has no height of its own.
         * A `\n` in [text] is a forced break (css-text-3 §7.2: the line before it is a last one too).
         */
        fun lines(text: String, width: Float, measure: (String) -> Float): Lines? {
            val all = mutableListOf<String>()
            val last = mutableSetOf<Int>()
            for (part in text.split('\n')) {
                if (part.isBlank()) return null
                all += GreedyLineBreaker.lines(part.trim(), width, measure)
                last += all.lastIndex
            }
            return Lines(all, last)
        }

        fun of(properties: List<IRProperty>): LastLineAlign? {
            fun word(type: String) = properties.lastOrNull { it.type == type }
                ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase()?.replace('-', '_') }
            val justified = word("TextAlign") == "JUSTIFY"
            val said = word("TextAlignLast")?.takeIf { it != "AUTO" }
            val method = word("TextJustify")?.takeIf { justified && it != "AUTO" && it != "INTER_WORD" }
            if (said == null && method == null) return null
            val side = when (said) {
                "CENTER" -> TextAlign.Center
                "RIGHT" -> TextAlign.Right
                "LEFT" -> TextAlign.Left
                "END" -> TextAlign.End
                "START" -> TextAlign.Start
                else -> null
            }
            return LastLineAlign(side, said == "JUSTIFY", method ?: "AUTO")
        }
    }
}
