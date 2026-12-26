package com.styleconverter.runtime.typography.wrapping

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Wave 58 (lane L41) — the walk that reads the platform's hyphenation points
 * off its line breaker ([MinikinDictionary.walk]), against a stand-in for the
 * greedy breaker. css-text/hyphens/hyphenate-character-002 drew "hy / phena /
 * tion" in a 4.5ch box: the point before a syllable of one letter was stepped
 * over, so the fold had no break inside "phena".
 */
class MinikinDictionaryWalkTest {

    /** Every letter ten pixels wide. */
    private val head: (Int) -> Float = { it * 10f }

    /**
     * The greedy breaker on one word: the whole word when it fits, else the
     * last point whose head and hyphen fit, else as many letters as fit.
     */
    private fun breaker(length: Int, points: List<Int>, hyphen: Float): (Float) -> Pair<Int, Boolean> = { width ->
        val point = points.lastOrNull { head(it) + hyphen <= width }
        when {
            head(length) <= width -> length to false
            point != null -> point to true
            else -> (width / 10f).toInt().coerceAtLeast(1) to false
        }
    }

    private fun walked(word: String, points: List<Int>, hyphen: Float = 10f) =
        MinikinDictionary.walk(word.length, head, breaker(word.length, points, hyphen))

    @Test
    fun `the point before a syllable of one letter is found`() {
        // hy-phen-a-tion, the word of hyphenate-character-002's last box.
        assertEquals(listOf(2, 6, 7), walked("hyphenation", listOf(2, 6, 7)))
        // Two such syllables in a row, and one at the word's start.
        assertEquals(listOf(1, 2, 5), walked("abcdefgh", listOf(1, 2, 5)))
    }

    @Test
    fun `no point is invented where the list has none`() {
        assertEquals(listOf(2, 7), walked("hyphenation", listOf(2, 7)))
        assertEquals(listOf(2, 4), walked("example", listOf(2, 4)))
        assertEquals(emptyList<Int>(), walked("through", emptyList()))
    }

    @Test
    fun `the hyphen's own advance does not matter`() {
        // A face whose hyphen is narrower or wider than its letters.
        for (hyphen in listOf(3f, 6f, 10f, 14f, 19f)) {
            assertEquals("hyphen $hyphen", listOf(2, 6, 7), walked("hyphenation", listOf(2, 6, 7), hyphen))
            // No point fits before the first one: the line fills with letters.
            assertEquals("hyphen $hyphen", listOf(1, 2, 5), walked("abcdefgh", listOf(1, 2, 5), hyphen))
        }
    }
}
