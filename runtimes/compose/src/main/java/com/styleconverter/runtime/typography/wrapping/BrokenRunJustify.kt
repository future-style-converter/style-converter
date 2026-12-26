package com.styleconverter.runtime.typography.wrapping

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.sp

/**
 * Wave 58 (lane L15, U5) — `text-align: justify` for a run that carries its own breaks.
 *
 * Android justifies the lines it wraps itself. A run cut by [PreBreakPipeline] ends each
 * line with a line feed, which Android treats as the end of a paragraph, so every line
 * stayed short. css-text-3 §6.1 leaves only the last line of the block start-aligned; the
 * line a clamp ends with "…" is not that line, because text follows it (reference of WPT
 * css-overflow/line-clamp/block-ellipsis-032, third box).
 */
internal object BrokenRunJustify {

    /**
     * How much wider each space of each line must be, in the units of [width]; 0 for a
     * line that stays as it is: the block's last one, a full one, one without a space.
     */
    fun spaceGrowth(lines: List<String>, width: Float, clamped: Boolean, measure: (String) -> Float): List<Float> =
        lines.mapIndexed { index, line ->
            val spaces = line.count(::isSpace)
            if (spaces == 0 || (index == lines.lastIndex && !clamped)) 0f
            else ((width - measure(line)) / spaces).coerceAtLeast(0f)
        }

    /** [text] with the spaces of its lines widened; [spacingSp] makes a letter spacing of a growth. */
    fun apply(text: AnnotatedString, growth: List<Float>, spacingSp: (Float) -> Float): AnnotatedString {
        if (growth.none { it > 0f }) return text
        val out = AnnotatedString.Builder(text)
        var line = 0
        text.text.forEachIndexed { index, char ->
            if (char == '\n') line++
            val extra = growth.getOrElse(line) { 0f }
            // Letter spacing is added after the glyph, so it widens this space alone.
            if (isSpace(char) && extra > 0f) {
                out.addStyle(SpanStyle(letterSpacing = spacingSp(extra).sp), index, index + 1)
            }
        }
        return out.toAnnotatedString()
    }

    private fun isSpace(char: Char) = char == ' ' || char == '\u00A0'
}
