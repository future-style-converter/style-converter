package com.styleconverter.runtime.typography.wrapping

import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.graphics.text.MeasuredText
import android.os.Build
import android.text.TextPaint
import androidx.annotation.RequiresApi
import com.styleconverter.runtime.PropertyTracker
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * MinikinDictionary.kt
 * typography/wrapping — wave 57 (lane L4, unit U6-hyphenate-limits).
 *
 * Where the platform's hyphenation dictionary would break a word. Android has
 * no call that answers this, but its line breaker says where it ended a line
 * and whether it drew a hyphen there: laid out a little narrower than itself, a
 * word ends its first line at its LAST dictionary point; narrower than that
 * head, at the one before. The mirror of AutoHyphenation.swift's walk with
 * CFStringGetHyphenationLocationBeforeIndex.
 */
object MinikinDictionary {

    /** Answers by language and word: a word is asked again on every composition. */
    private val known = ConcurrentHashMap<Pair<String, String>, List<Int>>()

    /** The break offsets inside [word] for BCP-47 [language], ascending; empty for none. */
    fun points(word: String, language: String): List<Int> {
        // LineBreaker reports the hyphen since Android 10; older hosts keep Minikin's own breaks.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            runCatching {
                PropertyTracker.logUnhandled("HyphenateLimitChars", "needs Android 10; Minikin's own breaks stay")
            }
            return emptyList()
        }
        return known.getOrPut(language to word) { ask(word, Locale.forLanguageTag(language)) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun ask(word: String, locale: Locale): List<Int> {
        // The points do not depend on the face or the size. One width for every
        // glyph: in another face the hyphen can be wider than the syllable it
        // replaces, and the walk would step over that point. Large, so one pixel
        // is far under a letter.
        val paint = TextPaint().apply {
            typeface = Typeface.MONOSPACE
            textSize = 100f
            textLocale = locale
        }
        val chars = word.toCharArray()
        val measured = MeasuredText.Builder(chars)
            .appendStyleRun(paint, chars.size, false)
            .setComputeHyphenation(true)
            .build()
        // SIMPLE is the greedy breaker: it takes the last point that fits.
        val breaker = LineBreaker.Builder()
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(LineBreaker.HYPHENATION_FREQUENCY_FULL)
            .build()
        return walk(chars.size, { end -> paint.measureText(word, 0, end) }) { width ->
            val room = LineBreaker.ParagraphConstraints().apply { this.width = width }
            val lines = breaker.computeLineBreaks(measured, room, 0)
            // A hyphen edit of 0 is a break between letters, or the whole word.
            lines.getLineBreakOffset(0) to (lines.getEndLineHyphenEdit(0) != 0)
        }
    }

    /**
     * The walk itself, without the platform (wave 58, L41: unit-tested).
     *
     * @param length the word's length in chars.
     * @param head the advance of the first n chars.
     * @param firstLine where the greedy breaker ends the first line in a box of
     *   that width, and whether it drew a hyphen there.
     */
    internal fun walk(length: Int, head: (Int) -> Float, firstLine: (Float) -> Pair<Int, Boolean>): List<Int> {
        val found = ArrayDeque<Int>()
        var end = length
        while (end > 0) {
            // A syllable of ONE letter first: the point right before `end`.
            val at = if (oneLetterBefore(end, length, head, firstLine)) end - 1 else {
                // One pixel less than the head up to `end`: that head cannot fit again.
                val (offset, hyphen) = firstLine(head(end) - 1f)
                // No hyphen drawn: a break between letters, so no point is left.
                // `offset >= end` cannot happen; it would loop for ever if it did.
                if (!hyphen || offset <= 0 || offset >= end) break
                offset
            }
            found.addFirst(at)
            end = at
        }
        return found.toList()
    }

    /**
     * Whether `end - 1` is a point too. "hy-phen-a-tion": in a box one pixel
     * under "hyphena", "hyphen" plus its hyphen is as wide as the box's limit and
     * does not fit, so the walk above went from 7 straight to 2 and the fold then
     * kept "phena" on one line. The head up to `end - 1` with its hyphen fits
     * exactly one letter before the head up to `end` with its hyphen does, so of
     * widths half a letter apart one lies between the two, whatever the hyphen's
     * advance (up to two letters).
     */
    private fun oneLetterBefore(end: Int, length: Int, head: (Int) -> Float, firstLine: (Float) -> Pair<Int, Boolean>): Boolean {
        if (end < 2) return false
        val letter = head(end) - head(end - 1)
        for (step in 1..PROBES) {
            val width = head(end) - 1f + step * letter / 2f
            // The whole word on the line says nothing about its points.
            if (width >= head(length)) return false
            val (offset, hyphen) = firstLine(width)
            // The point at `end` fits again: every wider box holds it too. (A line
            // filled with letters, without a hyphen, says nothing.)
            if (hyphen && offset >= end) return false
            if (hyphen && offset == end - 1) return true
        }
        return false
    }

    /** Half-letter steps: reaches a hyphen up to two letters wide. */
    private const val PROBES = 4
}
