package com.styleconverter.runtime.page

// Wave 60 (lane android), U1: lines of inline children, pseudo-elements without content.

import com.styleconverter.runtime.content.PseudoWithoutBox
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.InlineSpanRing
import com.styleconverter.runtime.typography.inline.LinePieces
import com.styleconverter.runtime.typography.inline.MemberBox
import com.styleconverter.runtime.typography.inline.WordBox
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageLinesTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    private fun box(tag: String, text: String? = null, vararg p: IRProperty) =
        IRComponent(id = tag, name = tag, _tag = tag, _text = text, properties = p.toList())

    private fun fold(host: IRComponent): InlineRunFold.Outcome.Folded? {
        val plan = InlineRunPlan.resolve(host.runs, host.children)
        return InlineRunFold.fold(plan!!.entries, host.children.orEmpty(), host.properties, host.lang) as? InlineRunFold.Outcome.Folded
    }

    /** The words of the line; a box in it has its place marked in the text (WordBox). */
    private fun words(host: IRComponent) = fold(host)?.text?.filterNot { it == '\uFFFC' || it == '\uFEFF' }

    /** `* { box-sizing: border-box }`, small caps and letter spacing on a word broke the sentence in two boxes. */
    @Test fun smallCapsNameStaysInItsSentence() {
        // Small capitals are written as smaller capitals (MemberSmallCaps).
        val line = words(PageExcerpts.root(PageExcerpts.speaker))!!
        assertTrue(line, line.startsWith("NOOR: By breaking"))
    }

    /** Links after a word were a row of their own under it. */
    @Test fun linksOfASentenceFoldIntoIt() {
        assertEquals("Categories: Moths | Wetland insects", fold(PageExcerpts.root(PageExcerpts.categories))?.text)
    }

    /** Three spans without a word between them had no line: they were stacked. */
    @Test fun spansWithoutTextBetweenThemStandOnOneLine() {
        val host = PageExcerpts.root(PageExcerpts.byline)
        assertEquals(3, host.runs?.count { it.child != null })
        // The gaps are margins of the badge and the date, not spaces.
        assertEquals("OwenAUTHORMarch 3", words(host))
    }

    /** The badge at the end of a table cell stands behind its text; its ground is a line of its own high. */
    @Test fun badgeBehindATextKeepsItsBox() {
        val host = PageExcerpts.root(PageExcerpts.session)
        assertEquals("Mapping safe walking routes Workshop", words(host))
        val line = listOf(p("LineHeight", """{"multiplier":1.5}"""))
        assertEquals(16.8f, WordBox.linePx(host.children!!.first(), InlineSpanRing.Style(fontSizePx = 11.2f), line)!!, 0.01f)
    }

    /** `border: 0 solid` is no border: the text got a 3px frame. */
    @Test fun zeroWidthBorderMakesNoBox() {
        val small = PageExcerpts.root(PageExcerpts.price).children!!.first()
        assertNull(MemberBox.of(small.properties, InlineSpanRing.Style(), 14f))
    }

    /** Wave 61: `font-size: 150%` counts like the 24px it is; the padding stood over the line above. */
    @Test fun aBadgeInLargerTypeRaisesItsLine() {
        val badge = arrayOf(p("Display", "\"INLINE_BLOCK\""), p("PaddingTop", """{"px":12}"""), p("PaddingBottom", """{"px":12}"""))
        for (size in listOf("""{"px":24}""", """{"original":{"type":"percentage","value":150}}"""))
            assertNull(size, WordBox.asSpan(box("span", "Tag", *badge, p("FontSize", size))))
    }

    /** A badge of two words can break, one with a width of its own needs a box: both stay boxes. */
    @Test fun onlyAWordBecomesASpan() {
        val badge = arrayOf(p("Display", "\"INLINE_BLOCK\""), p("PaddingLeft", """{"px":6}"""))
        assertNotNull(WordBox.asSpan(box("span", "New", *badge)))
        // css-writing-modes/available-size-001: vertical lines have their own path (VerticalBoxLine).
        assertTrue(BoxLine.isVertical(listOf(p("WritingMode", "\"VERTICAL_RL\""))))
        assertFalse(BoxLine.isVertical(listOf(*badge)))
        assertNull(WordBox.asSpan(box("span", "In stock", *badge)))
        assertNull(WordBox.asSpan(box("span", "New", *badge, p("Width", """{"px":40}"""))))
    }

    /** CSS 2.1 §10.8.1: a badge whose padding makes it higher than its line makes the line higher, so it is a box of the line;
     *  small type leaves room for some. A paragraph has one height for all lines and painted the padding over the next one. */
    @Test fun aBadgeHigherThanItsLineIsABox() {
        fun badge(padding: Int, vararg more: IRProperty) = box("span", "New", p("Display", "\"INLINE_BLOCK\""),
            p("PaddingTop", """{"px":$padding}"""), p("PaddingBottom", """{"px":$padding}"""), *more)
        assertNull(WordBox.asSpan(badge(4)))
        assertNotNull(WordBox.asSpan(badge(2, p("FontSize", """{"px":12}"""))))
    }

    /** `Filed under [badge] [badge]`: two boxes in a row were packed without the words, which stood above them. */
    @Test fun wordsBeforeTwoBadgesShareTheirLine() {
        val footer = com.styleconverter.runtime.core.renderer.ComputedLengths.resolved(PageExcerpts.root(PageFloatExcerpts.tags))
        assertNotNull(com.styleconverter.runtime.core.renderer.ComponentRenderer.blockInlineAtomSegments(footer.children!!))
        assertTrue(LinePieces.holdsWords(footer))
        assertEquals(listOf(false, false, true, false, true), LinePieces.of(footer.runs, footer.children, footer.properties)!!.map { it.isAtom })
        // Boxes with white space between them have no words of their own.
        assertFalse(LinePieces.holdsWords(footer.copy(runs = footer.runs!!.drop(1))))
    }

    /** CSS 2.1 §9.2.1.1: "You are £6.50 away…" is one line box, the bar under it a block. */
    @Test fun sentenceThenBar() {
        val box = PageExcerpts.root(PageExcerpts.delivery)
        val children = box.children!!
        assertEquals(2, children.size)
        assertNull(box.runs)
        assertEquals(listOf(IRRun(text = "You are "), IRRun(child = children[0].children!!.first().name),
            IRRun(text = " away from free delivery.")), children[0].runs)
    }

    /** Shapes of the test corpus that no fold draws right stay boxes. */
    @Test fun whatKeepsItsBoxes() {
        fun runs(tag: String, child: IRComponent) = AnonymousLine.applied(box(tag).copy(children = listOf(child))).runs
        assertNotNull(runs("div", box("em", "f")))
        // An `a` without a colour is no link (InheritedInk): it has the paragraph's.
        assertNotNull(runs("div", box("a", "f")))
        assertNull(runs("div", box("span", "green", p("BackgroundColor", """{"srgb":{"r":0,"g":1,"b":0}}"""))))
    }

    /** `*, *::before { box-sizing: border-box }`, on nearly every page. */
    @Test fun pseudoWithoutContentHasNoBox() {
        fun pseudo(declarations: String) = PseudoWithoutBox.applied(box("p", "x").copy(
            pseudos = Json.parseToJsonElement("""{"before":{"properties":{$declarations}}}""") as kotlinx.serialization.json.JsonObject))
        assertNull(pseudo(""""box-sizing":"border-box"""").pseudos)
        assertNotNull(pseudo(""""box-sizing":"border-box","content":"\"/\""""").pseudos)
    }

    private val strut = BoxLine.Strut(up = 15f, down = 5f, space = 4f, halfX = 4f)

    /** The minus, the field and the plus of a basket stand on one line; a button under a paragraph has its own. */
    @Test fun whichChildrenShareALine() {
        assertEquals(listOf(BoxLine.Group(listOf(0, 1, 2), true)), BoxLine.groups(PageExcerpts.root(PageExcerpts.stepper).children!!))
        val button = box("a", "Write to us", p("Display", "\"INLINE_BLOCK\""))
        assertEquals(listOf(BoxLine.Group(listOf(0), false), BoxLine.Group(listOf(1), true)), BoxLine.groups(listOf(box("p", "x"), button)))
        assertNull(BoxLine.groups(listOf(box("p", "x"), box("p", "x"))))
    }

    /** `text-align: center` moves the line, and a higher box makes it higher around one baseline. */
    @Test fun placesOnOneBaseline() {
        val placed = BoxLine.place(listOf(BoxLine.Box(width = 40f, height = 40f, baseline = 25f, spaceAfter = true),
            BoxLine.Box(width = 16f, height = 16f, baseline = 12f)), 100f, strut, 0.5f)
        assertEquals(listOf(20f, 64f), placed.x)
        assertEquals(listOf(0f, 13f), placed.y)
        assertEquals(40f, placed.height)
    }

    /** `white-space: nowrap`, its own or inherited: boxes that have no room leave the line at the end, none goes below (css-text-3 §3). */
    @Test fun aLineThatStaysWhole() {
        val nowrap = listOf(p("WhiteSpace", "\"NOWRAP\"")); val normal = listOf(p("WhiteSpace", "\"NORMAL\""))
        assertTrue(BoxLine.staysWhole(nowrap, emptyList())); assertTrue(BoxLine.staysWhole(emptyList(), nowrap))
        assertFalse(BoxLine.staysWhole(normal, nowrap)); assertFalse(BoxLine.staysWhole(emptyList(), emptyList()))
        val placed = BoxLine.place(List(3) { BoxLine.Box(width = 40f, height = 10f, baseline = 10f, glued = it > 0) }, 100f, strut, 0f)
        assertEquals(listOf(0f, 40f, 80f), placed.x)
    }

    /** What has no box in its line keeps its place; a block in a span is as wide as the container (block-in-inline-014). */
    @Test fun linesWithoutABoxStayAsTheyWere() {
        assertNull(BoxLine.groups(listOf(box("div"), box("br"))))
        assertNull(BoxLine.groups(listOf(box("input"))))
        assertTrue(BoxLine.hugs(box("span", "7")))
        assertFalse(BoxLine.hugs(box("span").copy(children = listOf(box("div")))))
    }
}
