package com.styleconverter.runtime.typography.wrapping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 60, round 5: lines that end inside a word. Every letter is 10 wide here. */
class AnywhereLinesTest {

    private fun lines(text: String, width: Float, all: Boolean = false) = AnywhereLines.lines(text, width, all) { it.length * 10f }

    /** css-text-3 §5.5: the word goes to a line of its own and fills it to the last letter. */
    @Test fun aLongWordIsCutWhereTheLineEnds() {
        assertEquals(listOf("See", "abc/def/gh", "i/jk now"), lines("See abc/def/ghi/jk now", 100f))
        assertNull(lines("no word is long here", 100f))
    }

    /** css-text-3 §5.2: `break-all` fills the line that has begun. */
    @Test fun breakAllFillsEveryLine() {
        assertEquals(listOf("See abcdef", "ghi"), lines("See abcdefghi", 100f, all = true))
        assertNull(lines("fits", 100f, all = true))
    }

    /** The first letter always stays. */
    @Test fun aLetterWiderThanTheLineStands() {
        assertEquals(listOf("a", "b"), lines("ab", 5f))
    }
}
