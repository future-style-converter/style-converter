package com.styleconverter.runtime.typography

// Wave 57 (lane L3) — lines that cover part of a paragraph. The documents are
// the converter's output for the named WPT tests (schema/conformance/
// fixtures/v2/decoration-ranges.json); the layouts use a 10 px advance so that
// every x can be read off the character offsets. Twin: DecorationRangesTests.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.DecorationColorOps.LineKind
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.ShiftedSpanLineGrowth
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DecorationRangesTest {

    private val golden: List<IRComponent> by lazy {
        var dir = File(System.getProperty("user.dir")!!)
        while (!File(dir, "schema/conformance").exists()) dir = dir.parentFile
        SlotComposer.compose(
            IRDocumentDecoder.decode(File(dir, "schema/conformance/fixtures/v2/decoration-ranges.json").readText()))
    }

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun byName(name: String) = golden.flatMap(::all).first { it.name == name }

    /** Bands over [text] broken after the given offsets; 20 px per line, the
     *  baseline at 15, 22 px font (automatic thickness 2.2). */
    private fun place(
        lines: List<DecorationColorOps.DecorationLine>, text: String, breaks: List<Int> = emptyList(),
        fontPx: Float = 22f, rtl: Boolean = false, lowered: List<DecorationInkSkip.Word> = emptyList(),
        members: List<DecorationMembers.Member> = emptyList(),
    ): List<DecorationRanges.StyledBand> {
        val edges = listOf(0) + breaks + text.length
        val visual = edges.zipWithNext().mapIndexed { i, (a, b) ->
            val core = DecorationSkipSpaces.coreRange(text.substring(a, b))!!
            DecorationRanges.VisualLine(a + core.first, a + core.last + 1, 15f + 20f * i)
        }
        return DecorationRanges.bands(
            lines, visual,
            DecorationRanges.Paragraph(fontPx, 10f, DecorationOps.LineStyle.SOLID, null, null, members),
            text.length, { it },
            { i, from, to -> (from - edges[i]) * 10f to (to - edges[i]) * 10f },
            { rtl },
            lowered,
        )
    }

    private fun wire(name: String) = DecorationWire.toDecorationLines(byName(name).decorations)!!

    @Test
    fun `inset-009 each underline has its own word, inset and offset`() {
        val name = "text-decoration-inset-009__1__0"
        val (black, green) = place(wire(name), byName(name)._text!!).map { it.band }
        // `ultra-quick brown` = 4..21, trimmed by 0.25em (5.5 px) on each side.
        assertEquals(45.5f, black.left, 0.01f)
        assertEquals(159f, black.width, 0.01f)
        // Automatic offset: one thickness below the baseline.
        assertEquals(17f, black.top, 0f)
        // `quick` = 10..15, 0.5em (11 px) wider on each side, 10 px down.
        assertEquals(89f, green.left, 0.01f)
        assertEquals(72f, green.width, 0.01f)
        assertEquals(25f, green.top, 0f)
    }

    @Test
    fun `style-multiple draws one style per line`() {
        val name = "text-decoration-style-multiple__0__2"
        assertEquals(
            listOf(DecorationOps.LineStyle.SOLID, DecorationOps.LineStyle.DASHED, DecorationOps.LineStyle.WAVY),
            place(wire(name), "AAAA").map { it.style },
        )
    }

    private fun fold(name: String): InlineRunFold.Outcome.Folded {
        val host = byName(name)
        // The renderer passes the inherited list; `color: black` comes from
        // the test's <div>, the host's parent.
        val inherited = golden.first { host in it.children.orEmpty() }.properties.filter { it.type == "Color" }
        val plan = InlineRunPlan.resolve(host.runs, host.children.orEmpty())!!
        return InlineRunFold.fold(plan.entries, host.children.orEmpty(), host.properties + inherited, null)
            as InlineRunFold.Outcome.Folded
    }

    @Test
    fun `inset-005 one line runs under the raised and the lowered word`() {
        val folded = fold("text-decoration-inset-005__1__0")
        assertEquals("the ultra-quick brown fox", folded.text)
        val line = folded.lines.single()
        assertEquals(LineKind.UNDERLINE, line.kind)
        val band = place(folded.lines, folded.text).single().band
        // `ultra-quick brown` = 4..21, 0.25em wider on both sides, one level.
        assertEquals(34.5f, band.left, 0.01f)
        assertEquals(181f, band.width, 0.01f)
        assertEquals(17f, band.top, 0f)
    }

    @Test
    fun `an overline and a line-through follow the raised and the lowered word`() {
        // inset-005's heading with the two lines Chrome 155 moves along (text-decoration-color has them on a sub and a sup).
        val folded = fold("text-decoration-inset-005__1__0")
        val members = DecorationMembers.of(folded.text, folded.text, folded.spans, 22f)
        fun tops(kind: LineKind) = place(folded.lines.map { it.copy(kind = kind) }, folded.text, members = members)
            .map { Triple(it.band.left, it.band.left + it.band.width, it.band.top) }
        val strike = tops(LineKind.LINE_THROUGH)
        val over = tops(LineKind.OVERLINE)
        // `ultra-quick b`, `row`, `n` and the raised word: the outer ends keep the inset, the parts touch.
        assertEquals(34.5f, strike.first().first, 0.01f)
        assertEquals(215.5f, strike.last().second, 0.01f)
        strike.zipWithNext { a, b -> assertEquals(a.second, b.first, 0.01f) }
        // The baseline is 15, Inter's ascent 21: 6.9 on the box's own letters. A 18.33 px word (ascent 18) is raised by
        // 8 rows or lowered by 5.
        assertEquals(setOf(6.9f, 1.9f, 14.9f), strike.map { Math.round(it.third * 10) / 10f }.toSet())
        assertEquals(setOf(-8f, -13f, 0f), over.map { it.third }.toSet())
        // The underline stays level.
        assertEquals(1, place(folded.lines, folded.text, members = members).size)
    }

    @Test
    fun `inset-005 the line leaves the lowered word free, not the raised one`() {
        val folded = fold("text-decoration-inset-005__1__0")
        // What the label asks, for its lines and the text it draws.
        fun ask(lines: List<DecorationColorOps.DecorationLine>, drawn: String = folded.text) =
            DecorationInkSkip.forLabel(emptyList(), lines, folded.text, drawn, folded.spans, 22f)
        val members = ShiftedSpanLineGrowth.ranges(folded.text, folded.text, folded.spans)
        val words = ask(folded.lines)
        // No underline, or a text drawn without its members: nothing to skip.
        val through = folded.lines.map { it.copy(kind = LineKind.LINE_THROUGH) }
        assertTrue(ask(through).isEmpty())
        assertTrue(ask(folded.lines, drawn = "zzz").isEmpty())
        // `row` = 17..20, 22/5 + 1 = 5 rows under the baseline.
        assertEquals(listOf(Triple(17, 20, 5f)), words.map { Triple(it.from, it.to, it.inkBottomPx) })
        // The line of the test above, 34.5..215.5, without `row` (170..200).
        val bands = place(folded.lines, folded.text, lowered = words).map { it.band }
        assertEquals(listOf(34.5f to 135.5f, 200f to 15.5f), bands.map { it.left to it.width })
        // The author can ask for the whole line (the wire of inset-007).
        val none = listOf(IRProperty("TextDecorationSkipInk", JsonPrimitive("NONE")))
        assertTrue(DecorationInkSkip.words(none, members, 22f).isEmpty())
        // A line drawn through the letters, or under the whole word, has no gap.
        assertEquals(1, place(through, folded.text, lowered = words).size)
        assertTrue(DecorationInkSkip.crossed(words, 5f, 2f).isEmpty())
    }

    @Test
    fun `subelements-003 a raised word's own line moves by the word's rows`() {
        // The converter's document: <p>All this text should be <sup>underlined</sup>.</p>
        val host = SlotComposer.compose(IRDocumentDecoder.decode(DecorationPropagationTest.SUBELEMENTS_003))
            .single().children!!.single()
        val plan = InlineRunPlan.resolve(host.runs, host.children.orEmpty())!!
        val run = InlineRunFold.fold(plan.entries, host.children.orEmpty(), host.properties, null)
            as InlineRunFold.Outcome.Folded
        // The word's own line sits 2 rows under its baseline at 32 px (the
        // word has 26.7) and 1 row at 22.5 px (18.75). 32 px: 32/3 + 1 = 11.67, painted 12 rows up; 22.5 px:
        // 8.5, painted 9 rows up. Baseline 15.
        val tops = listOf(32f, 22.5f).map { px -> place(run.lines, run.text, fontPx = px).single().band }
        assertEquals(listOf(15f - 12 + 2, 15f - 9 + 1), tops.map { it.top })
    }

    private fun line(start: Int, end: Int, inset: Float = 0f, clone: Boolean = false) =
        DecorationColorOps.DecorationLine(LineKind.UNDERLINE, null,
            DecorationExtent(start, end, DecorationLength(px = inset), DecorationLength(px = inset), clone = clone))

    @Test
    fun `a wrapped box is trimmed at its own two ends, or at each part when cloned`() {
        // "aaaa bbbb cccc" broken after each word; the space at a line end is
        // not underlined.
        val text = "aaaa bbbb cccc"
        val slice = place(listOf(line(0, 14, inset = 5f)), text, listOf(5, 10)).map { it.band.left to it.band.width }
        assertEquals(listOf(5f to 35f, 0f to 40f, 0f to 35f), slice)
        val clone = place(listOf(line(0, 14, 5f, clone = true)), text, listOf(5, 10)).map { it.band.left to it.band.width }
        assertEquals(List(3) { 5f to 30f }, clone)
    }

    @Test
    fun `an inset wider than the word leaves no line`() {
        assertTrue(place(listOf(line(0, 4, inset = 20f)), "aaaa").isEmpty())
    }

    @Test
    fun `right-to-left text starts at the right`() {
        val x = DecorationExtent(0, 4, DecorationLength(px = 10f), DecorationLength(px = -10f))
        val band = place(listOf(DecorationColorOps.DecorationLine(LineKind.UNDERLINE, null, x)), "aaaa", rtl = true)
            .single().band
        assertEquals(-10f, band.left, 0f)
        assertEquals(40f, band.width, 0f)
    }

    @Test
    fun `lengths parse by unit and refuse what they cannot read`() {
        assertEquals(DecorationLength(em = -0.25f), DecorationLength.parse("-0.25em"))
        assertEquals(DecorationLength(ch = 2f), DecorationLength.parse("2ch"))
        assertEquals(DecorationLength.AUTO, DecorationLength.parse("from-font"))
        assertEquals(DecorationLength.ZERO, DecorationLength.parse("0"))
        assertNull(DecorationLength.parse("5"))
        assertNull(DecorationLength.parse("calc(1px + 2px)"))
    }

    @Test
    fun `offsets follow the text through a marker and added breaks`() {
        // The marker comes first; the breaker put a line end where a space was.
        val map = DecorationRangePaint.offsetMap("aa bb", "- aa\nbb", "- ")!!
        assertEquals(listOf(2, 5, 7), listOf(map(0), map(3), map(5)))
        // A transform that changes letters keeps positions only at equal length.
        assertEquals(3, DecorationRangePaint.offsetMap("aa bb", "AA BB", "")!!(3))
        assertNull(DecorationRangePaint.offsetMap("aß", "ASS", ""))
    }

    @Test
    fun `inset-orthogonal-block-001 the line starts at the word, not in the indent`() {
        // The converter's document. `horizontal` inherits the 40 px indent; on
        // the device Compose answers getLineLeft = 0 and a first caret at 40.
        val outer = SlotComposer.compose(IRDocumentDecoder.decode(ORTHOGONAL)).single()
        val indent = TextStyleApplier.extractTextStyle(outer.properties).textIndent!!.firstLine.value
        assertEquals(40f, indent, 0f)
        assertEquals(40f, DecorationRangePaint.indentedLeft(indent, moved = true, rtl = false, lineLeft = 0f) { 40f }, 0f)
        // Only the lines Android indents: the first and those after a hard
        // break. A wrapped line keeps the layout's edge, whatever the caret says.
        assertEquals(listOf(true, false, true), listOf(0, 11, 16).map { DecorationRangePaint.takesIndent("horizontal text\nb", it) })
        assertEquals(3f, DecorationRangePaint.indentedLeft(indent, moved = false, rtl = false, lineLeft = 3f) { 4f }, 0f)
        // Right-to-left text has its indent at the other edge.
        assertEquals(12f, DecorationRangePaint.indentedLeft(indent, moved = true, rtl = true, lineLeft = 12f) { 300f }, 0f)
        // No indent: the layout's own edge, whatever the caret says.
        assertEquals(16f, DecorationRangePaint.indentedLeft(0f, moved = true, rtl = false, lineLeft = 16f) { 17f }, 0f)
        // Both painters need a laid-out paragraph: pinned on their sources.
        val main = "runtimes/compose/src/main/java/com/styleconverter/runtime/"
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, main).exists() }
        assertTrue(File(root, main + "typography/DecorationRangePaint.kt").readText()
            .contains("if (wholeLine) return inkLeft(layout, line) to"))
        assertTrue(File(root, main + "core/renderer/ComponentRenderer.kt").readText()
            .contains("left = com.styleconverter.runtime.typography.DecorationRangePaint.inkLeft(layout, i)"))
    }

    @Test
    fun `a box whose letters changed underlines the whole text`() {
        // inset-009's two boxes over a text of another length: from one end of
        // the text to the other, each still with its own inset.
        val bands = place(DecorationRanges.wholeText(wire("text-decoration-inset-009__1__0")), "ASS b").map { it.band }
        assertEquals(listOf(5.5f to 39f, -11f to 72f), bands.map { it.left to it.width })
        // The painter needs a laid-out paragraph, so that it asks is pinned on its source.
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/typography/DecorationRangePaint.kt"
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, anchor).exists() }
        assertTrue(java.io.File(root, anchor).readText()
            .contains("if (mapOffset != null) requests else DecorationRanges.wholeText(requests)"))
    }

    private companion object {
        /** The converter's output for the test (its body root left out). */
        const val ORTHOGONAL = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1-166","name":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1","properties":[{"type":"WritingMode","data":"SIDEWAYS_LR"},{"type":"TextIndent","data":{"type":"length","px":40}},{"type":"FontSize","data":{"px":64,"original":{"type":"length","px":64}}}],"text":"verticaltext","meta":{"sourceTag":"u","decorations":[{"line":"underline","inset":"10px"}],"runs":[{"text":"vertical"},{"child":"text-decoration-inset-orthogonal-block-001__0__0"},{"text":"text"}]}},{"id":"text-decoration-inset-orthogonal-block-001__0__0-167","name":"text-decoration-inset-orthogonal-block-001__0__0","properties":[{"type":"WritingMode","data":"HORIZONTAL_TB"}],"slot":{"parent":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1-166"},"text":"horizontal"}]}"""
    }
}
