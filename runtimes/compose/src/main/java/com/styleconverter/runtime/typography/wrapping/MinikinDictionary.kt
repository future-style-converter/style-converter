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
        // replaces, and the walk would step over that point. (It still steps
        // over a syllable of ONE letter.) Large, so one pixel is far under a letter.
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
        val found = ArrayDeque<Int>()
        var end = chars.size
        while (end > 0) {
            // One pixel less than the head up to `end`: that head cannot fit again.
            val room = LineBreaker.ParagraphConstraints().apply {
                width = paint.measureText(word, 0, end) - 1f
            }
            val lines = breaker.computeLineBreaks(measured, room, 0)
            val at = lines.getLineBreakOffset(0)
            // No hyphen drawn: a break between letters, so no point is left.
            // `at >= end` cannot happen; it would loop for ever if it did.
            if (lines.getEndLineHyphenEdit(0) == 0 || at <= 0 || at >= end) break
            found.addFirst(at)
            end = at
        }
        return found.toList()
    }
}
