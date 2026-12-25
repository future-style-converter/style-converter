package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.InlineSpanRing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// HardHyphenCuts pins — wave 56, lane L17, unit U2-hyphen-break.
//
// Every text is VERBATIM off tools/titan/runs/wave56-open per-test IR, and the
// expected lines are the frozen Chrome reference's lines. Widths are the real
// advances of the bundled Inter Regular (font units, 2048 per em) at 16px, so
// the 358px break positions are arithmetic on the font the device draws.
//
// MUTATION PROOF: with `tookHardHyphen` forced to false in PreBreakPipeline the
// four firing pins fail (the input comes back); see the lane note.
class HardHyphenCutsTest {

    /** Inter Regular advances for the characters of the texts below. */
    private val inter: Map<Char, Int> = ("(747 )747 ,590 -942 .590 01292 1833 51245 :590 A1413 E1231 T1322 a1150 " +
        "b1254 c1170 d1254 e1194 f758 g1256 h1211 i496 j496 k1124 l496 m1794 n1210 o1228 p1254 q1254 r771 s1081 " +
        "t670 u1211 w1676 x1118 y1151").split(' ').associate { it[0] to it.drop(1).toInt() } + (' ' to 576)

    /** One line's advance at 16px; an unlisted character is a test bug, so it throws. */
    private val at16: (String) -> Float = { s -> s.sumOf { inter.getValue(it) } / 128f }

    /** The pipeline as a composed capture calls it, on the 358px page column. */
    private fun run(text: String, width: Float = 358f, allowed: Boolean = true, dictionary: Boolean = false,
                    measure: (String) -> Float = at16) =
        PreBreakPipeline.preBreak(
            text = text, wrapWidthPx = width, enabled = true, softWrapAllowed = true,
            allowMidWordBreak = false, preservesSpaces = false, dictionaryHyphenation = dictionary,
            hardHyphenBreaks = allowed, measure = measure)

    /** css-break/borders-006 and -007, the paragraph above the boxes. */
    private val borders006 = "There should be a yellow box that starts in the first column and ends in the third. " +
        "The block-start border should be in the first column, and the block-end border should be in the third."

    @Test
    fun borders006BreaksAfterTheHyphenLikeTheReference() {
        val r = run(borders006)
        assertTrue(r.fired)
        // Four lines; Android drew five, which pushed the multicol 20px down.
        assertEquals(
            "There should be a yellow box that starts in the\n" +
                "first column and ends in the third. The block-\n" +
                "start border should be in the first column, and\n" +
                "the block-end border should be in the third.", r.text)
    }

    @Test
    fun theOtherTwoCorpusParagraphsMatchTheirReferencesToo() {
        // css-images/cross-fade-cross-origin-orientation.sub
        assertEquals(
            "The image below should be rotated (50x100)\nbecause it is cross-origin, despite image-\norientation: none.",
            run("The image below should be rotated (50x100) because it is cross-origin, despite image-orientation: none.").text)
        // css-text-decor/text-decoration-line
        assertEquals(
            "Each line of this test should match its style\ndescription (text-decoration-line resets text-\n" +
                "decoration, except when the latter is set as\nimportant):",
            run("Each line of this test should match its style description (text-decoration-line resets " +
                "text-decoration, except when the latter is set as important):").text)
    }

    /** css-text/hyphens/hyphens-none-012, 6ch: the device painted `regu-l` / `ation`. */
    @Test
    fun aHyphenatedWordTooWideForItsBoxBreaksAtItsHyphens() {
        val mono: (String) -> Float = { it.length * 19.2f }
        val r = run("regu-lation imple-menta-tion now", width = 6 * 19.2f, measure = mono)
        assertTrue(r.fired)
        assertEquals("regu-\nlation\nimple-\nmenta-\ntion\nnow", r.text)
    }

    /**
     * css-contain/contain-body-dir-001 (and 15 more contain-body / contain-html
     * documents with this paragraph), on the document's own 200px box: line two
     * is 195.8px wide, so `upper-left` fits whole and nothing may change.
     */
    @Test
    fun aHyphenThatEndsNoLineLeavesThePlatformAlone() {
        val text = "Test passes if the orange square is in the upper-left corner."
        val r = run(text, width = 200f)
        assertFalse(r.fired)
        assertSame(text, r.text)
        // How far away the trigger is: still untouched 4px narrower …
        assertSame(text, run(text, width = 196f).text)
        // … and cut at 195px, where the word no longer fits.
        assertEquals("Test passes if the orange\nsquare is in the upper-\nleft corner.",
            run(text, width = 195f).text)
    }

    /** css-anchor-position/anchor-center-safe: 259.4px of text in a box rounded to 259px. */
    @Test
    fun aRunThatOnlyLostAFractionToRoundingIsNotCut() {
        val text = "Anchored element with justify-self"
        assertSame(text, run(text, width = 259f).text)
        // The same words in a genuinely narrow box do break at the hyphen.
        assertEquals("Anchored element with justify-\nself", run(text, width = 250f).text)
    }

    @Test
    fun runsTheFoldCannotModelStayWithThePlatform() {
        // An ideograph has opportunities the fold does not know: the same box and
        // hyphenated word that fire above, plus two ideographs, stay untouched.
        val cjk = "regu-lation \u6F22\u5B57"
        assertSame(cjk, run(cjk, width = 6 * 19.2f, measure = { it.length * 19.2f }).text)
        // A `hyphens: auto` run belongs to the platform's dictionary.
        assertSame(borders006, run(borders006, dictionary = true).text)
        // The caller said no (see eligible below).
        assertSame(borders006, run(borders006, allowed = false).text)
    }

    @Test
    fun eligibleRejectsWhateverChangesAdvances() {
        fun span(style: InlineSpanRing.Style) = listOf(InlineRunFold.Span(0, 0, 3, style))
        // Plain paragraphs and members that change only ink or lines are fine.
        assertTrue(HardHyphenCuts.eligible(false, null, false))
        assertTrue(HardHyphenCuts.eligible(false, span(InlineSpanRing.Style(underline = true)), false))
        // A different font size, weight or slant moves the breaks; so does an atom.
        assertFalse(HardHyphenCuts.eligible(false, span(InlineSpanRing.Style(fontSizeEm = 1.5f)), false))
        assertFalse(HardHyphenCuts.eligible(false, span(InlineSpanRing.Style(fontWeight = 700)), false))
        assertFalse(HardHyphenCuts.eligible(false, span(InlineSpanRing.Style(italic = true)), false))
        assertFalse(HardHyphenCuts.eligible(true, null, false))
        // Justified text needs the platform's own soft lines.
        assertFalse(HardHyphenCuts.eligible(false, null, true))
    }
}
