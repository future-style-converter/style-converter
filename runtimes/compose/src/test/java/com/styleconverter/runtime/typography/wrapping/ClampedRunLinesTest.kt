package com.styleconverter.runtime.typography.wrapping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// Wave 58 (lane L31, U1) — the marker of a clamped run is placed by the CSS
// rule (css-overflow-4 §4.2) for EVERY run with more lines than its clamp,
// not only for one the pre-break fired on for another reason.
//
// The runs are the wave57-final wire texts of css-overflow/line-clamp/
// block-ellipsis-001, -013, -016, -026, -029, -030 and line-clamp-001, in
// their own boxes (`63.1ch`, `20.1ch`, `5.1ch`, `5ch` of a monospace font:
// one cell per character, 8 px here).
//
// Seen failing by the lane's checker with the fix removed (the
// ClampedRunLines call taken out of PreBreakPipeline.preBreak): every test
// below except "a run that fits its clamp" and "a kept line that needs a
// break inside a word".
class ClampedRunLinesTest {

    private val cell = 8f
    private val mono: (String) -> Float = { s -> s.codePoints().filter { it != 0xAD }.count() * cell }
    private val marker = GreedyLineBreaker.BLOCK_ELLIPSIS_MARKER

    private fun run(
        text: String, ch: Float, clamp: Int?, wraps: Boolean = true, midWord: Boolean = false, measure: (String) -> Float = mono
    ) = PreBreakPipeline.preBreak(
        text, ch * cell, enabled = true, softWrapAllowed = wraps, allowMidWordBreak = midWord,
        preservesSpaces = false, clampLines = clamp, measure = measure)

    private val e001 = "This time, Mark, who had always been the center of attention in any social gathering, walked into " +
        "the room uncharacteristically quietly, barely speaking as he settled into a chair."
    private val e013 = "This time, Mark, who had always been the center of attention in\nany social gathering, walked into " +
        "the room uncharacteristically quietly, barely speaking as he settled into a chair.\n\nWhen asked, he said that he " +
        "was fine, when he wasn't really fine."
    private val e026 = "This time, Mark, who had always been the center of attention in\nany social gathering, walked\ninto " +
        "the room uncharacteristically quietly, barely speaking as he settled into a chair.\nWhen asked, he said that he " +
        "was fine, when he wasn't really fine."

    @Test fun `001 - a wrapping run hides the word the marker has no room behind`() {
        val r = run(e001, 63.1f, 2)
        assertTrue(r.fired)
        // `uncharacteristically` ends line 2 at 63 cells: with the marker it is 64.
        assertEquals(
            "This time, Mark, who had always been the center of attention in\n" +
                "any social gathering, walked into the room$marker", r.text)
    }

    @Test fun `013 - a pre line too long for the marker leaves the marker alone`() {
        val r = run(e013, 63.1f, 2, wraps = false)
        assertTrue(r.fired)
        assertEquals("This time, Mark, who had always been the center of attention in\n$marker", r.text)
    }

    @Test fun `026 - a pre line with room keeps its text and gets the marker`() {
        val r = run(e026, 63.1f, 2, wraps = false)
        assertTrue(r.fired)
        assertEquals(
            "This time, Mark, who had always been the center of attention in\nany social gathering, walked$marker", r.text)
    }

    @Test fun `line-clamp-001 - four of five pre lines, the marker behind the fourth`() {
        val r = run("Line 1\nLine 2\nLine 3\nLine 4\nLine 5", 40f, 4, wraps = false)
        assertEquals("Line 1\nLine 2\nLine 3\nLine 4$marker", r.text)
    }

    @Test fun `016 - overflow-wrap anywhere, no kept line needs a break inside a word`() {
        val r = run("This time, Mark walked in uncharacteristically quietly.", 20.1f, 3, midWord = true)
        assertTrue(r.fired)
        // The 20-cell word fills line 3; nothing of it fits beside the marker.
        assertEquals("This time, Mark\nwalked in\n$marker", r.text)
    }

    @Test fun `029 and 030 - the marker follows the last word that leaves it room`() {
        assertEquals("123$marker", run("123 5 789", 5.1f, 1).text)
        // U+1680 OGHAM SPACE MARK is a break opportunity too (UAX 14 class BA).
        assertEquals("123$marker", run("123\u16805 789", 5f, 1).text)
    }

    @Test fun `stays - a run that fits its clamp is not touched`() {
        val pre = "Line 1\nLine 2"
        assertSame(pre, run(pre, 40f, 2, wraps = false).text)
        // A newline that ends the text opens no line.
        val ended = "Line 1\nLine 2\n"
        assertSame(ended, run(ended, 40f, 2, wraps = false).text)
        val r = run("123 5", 5.1f, 1)
        assertFalse(r.fired)
        assertSame("123 5", r.text)
    }

    @Test fun `stays - a kept line that needs a break inside a word is the platform's`() {
        // 30 cells of one word in a 20.1-cell box: only Minikin breaks it.
        val text = "abcdefghijklmnopqrstuvwxyzabcd tail of the run"
        assertSame(text, run(text, 20.1f, 1, midWord = true).text)
        // No clamp at all: nothing fires for a run whose words fit.
        assertSame(e001, run(e001, 63.1f, null).text)
    }

    @Test fun `a right aligned wrapping run is cut too, the caller lets it fill its box`() {
        // 032's second box. A cut run hugs its lines; PreBreakPipeline.alignsAwayFromStart
        // makes the caller widen it, so `right` still has room to act.
        val text = "This text is right-aligned        Clamped"
        val r = PreBreakPipeline.preBreak(
            text, 29 * cell, enabled = true, softWrapAllowed = true, allowMidWordBreak = false,
            preservesSpaces = false, clampLines = 1, measure = mono)
        assertTrue(r.fired)
        assertEquals("This text is right-aligned…", r.text)
        // A line that does not wrap is drawn at its own width already: it is cut all the same.
        assertTrue(PreBreakPipeline.preBreak(
            e026, 63.1f * cell, enabled = true, softWrapAllowed = false, allowMidWordBreak = false,
            preservesSpaces = false, clampLines = 2, measure = mono).fired)
    }
}
