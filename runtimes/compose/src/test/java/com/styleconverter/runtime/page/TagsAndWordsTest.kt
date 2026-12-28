package com.styleconverter.runtime.page

// Wave 60, round 6: `all: unset`, `visibility`, quotes, emphasis, steps of size, and the frames around them.
// Documents are rows of PageRowsSix; every test was seen failing without its rule.

import com.styleconverter.runtime.borders.FieldsetRound
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.EmphasisMark
import com.styleconverter.runtime.typography.TextEmphasisStyle
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsAndWordsTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun boxes(doc: String) = all(PageExcerpts.root(doc))
    private fun word(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** `button { all: unset }`, `a { all: unset }`, `h3 { all: unset }`: words of the line. */
    @Test fun unsetTakesTheTagsStyleAway() {
        val button = boxes(PageRowsSix.unsetButton).single { it._text == "Styled bare" }
        assertEquals("span", button._tag)
        assertTrue(button.properties.any { it.type == "BackgroundColor" } && button.properties.none { it.type == "All" })
        assertEquals("INLINE_BLOCK", word(button, "Display"))
        assertEquals(listOf("span", "span"), boxes(PageRowsSix.unsetLink).filter { it._text in setOf("bare link", "inline heading text") }.map { it._tag })
    }

    /** CSS 2.1 §11.2: a hidden box keeps its place without ink, and its visible child is seen. */
    @Test fun aVisibleChildOfAHiddenBox() {
        val tree = boxes(PageRowsSix.hiddenAround)
        assertTrue(tree.none { word(it, "Visibility") == "HIDDEN" })
        fun alpha(c: IRComponent) = ValueExtractors.extractColor(c.properties.last { it.type == "Color" }.data)!!.alpha
        assertEquals(0f, alpha(tree.first { it._text?.startsWith("hidden") == true }))
        assertEquals(1f, alpha(tree.first { it._text?.startsWith("seen") == true }))
    }

    @Test fun theDashedLineOfARoundFieldset() {
        val round = FieldsetRound.of(boxes(PageRowsSix.dashedRound).first { c -> c.properties.any { it.type == "BorderTopLeftRadius" } }.properties)
        assertEquals(12.0, round!!.radius, 0.0)
        assertTrue(round.dashed)
    }

    /** `quotes` inherits: the outer `<q>` has the first pair, the one in it the second (css-content-3 §2.4.1). */
    @Test fun quotesAreInherited() {
        val said = boxes(PageRowsSix.quotes).flatMap { c -> c.runs.orEmpty().mapNotNull { it.text } + listOfNotNull(c._text) }.joinToString("")
        assertEquals(listOf(true, true, true, true), listOf("\u00AB", "\u00BB", "\u2039", "\u203A").map { it in said })
        assertFalse("\u201C" in said)
    }

    @Test fun theLetterOfEmphasis() {
        val marked = boxes(PageRowsSix.emphasis).first { c -> c.properties.any { it.type.startsWith("TextEmphasis") } }
        val pairs = marked.properties.map { it.type to it.data }
        assertEquals("\u2605", EmphasisMark.letter(pairs, TextEmphasisStyle.NONE))
        assertNull(EmphasisMark.letter(emptyList(), TextEmphasisStyle.NONE))
        assertEquals(listOf(true, false), listOf('a', ' ').map(EmphasisMark::takesMark))
    }

    /** `font-size: larger` on an `<h3>` steps up from the 13px around it, not from the heading's size. */
    @Test fun largerCountsFromTheParent() {
        val heading = boxes(PageRowsSix.larger).single { it._tag == "h3" }
        assertEquals(15.6, PageExcerpts.px(heading, "FontSize")!!, 0.01)
    }

    /** A body with words of its own is a box with its padding; the sheet does not pad the page by it again. */
    @Test fun theBodysPaddingCountsOnce() {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode(PageRowsSix.bodyWithWords))
        assertEquals(16.dp, StylePageRoots(roots, 16.dp).resolvedPadding.top)
        assertEquals(28.dp, StylePageRoots(listOf(roots[0].copy(children = null)), 16.dp).resolvedPadding.top)
    }
}
