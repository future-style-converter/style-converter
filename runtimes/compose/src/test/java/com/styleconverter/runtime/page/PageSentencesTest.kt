package com.styleconverter.runtime.page

// Wave 60, round 3 (lane android), unit 3: words and boxes on one line (LINES).
// Every document is CheckerRows' or the test's own words; each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.typography.inline.LinePieceBox
import com.styleconverter.runtime.typography.inline.LinePieces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageSentencesTest {

    private fun host(doc: String): IRComponent = PageExcerpts.root(doc).let { r -> if (r.runs != null) r else r.children!!.first { it.runs != null } }
    private fun pieces(doc: String, rtl: Boolean = false) = host(doc).let { LinePieces.of(it.runs, it.children, it.properties, rtl)!! }

    /** A link, code with a ground, bold words, a badge, a picture and a raised figure stay one sentence. */
    @Test fun theSentenceStaysWhole() {
        val out = pieces(CheckerRows.sentence)
        val words = out.joinToString("") { it.text }
        for (word in listOf("installation", "install", "check", "setup")) assertTrue(word, word in words)
        assertTrue(out.any { it.isAtom && it.box?._tag == "img" })
    }

    /** css-text/hyphenate-character-004: texts with `<br>` between them are paragraphs, which know soft hyphens. */
    @Test fun aTextWithLineBreaksIsNotCut() {
        val children = listOf(IRComponent(id = "b", name = "b", _tag = "br"), IRComponent(id = "c", name = "c", _tag = "br"))
        val runs = listOf(IRRun(text = "im\u00ADple"), IRRun(child = "b"), IRRun(child = "c"), IRRun(text = "ini\u00ADtial"))
        assertNull(LinePieces.of(runs, children, emptyList()))
    }

    /** `position: relative; top: -4px` moves the word, not the line. */
    @Test fun aRaisedWordLeavesItsLineAlone() {
        val line = host(CheckerRows.relativeWord)
        assertTrue(LinePieces.raisesLine(line.children.orEmpty(), line.properties))
        val raised = pieces(CheckerRows.relativeWord).first { it.box != null }.box!!
        assertTrue(LinePieces.movedDown(LinePieceBox.boxed(raised, line.properties, null)) < 0f || LinePieces.movedDown(raised) < 0f)
    }

    /** UAX #9: English words in a right-to-left line keep the direction of their letters. */
    @Test fun wordsHaveTheirOwnDirection() = assertTrue(pieces(CheckerRows.mixedRtl, rtl = true).any { !it.isAtom && it.level == 2 })

    /** A parent that only asks for a height gets the one the line will have: a 45px field on a 24px line. */
    @Test fun aFieldIsAsHighAsItsLine() {
        val strut = BoxLine.Strut(18f, 6f, 4f, 4f)
        val base = BoxLine.guessedBaseline(45f, strut, textual = true)
        val line = BoxLine.place(listOf(BoxLine.Box(100f, 45f, base)), 300f, strut, 0f)
        assertEquals(45f, line.height, 0.01f)
        // Without text it stands on the line, which has room below it.
        assertEquals(51f, BoxLine.place(listOf(BoxLine.Box(100f, 45f, BoxLine.guessedBaseline(45f, strut, false))), 300f, strut, 0f).height, 0.01f)
    }
}
