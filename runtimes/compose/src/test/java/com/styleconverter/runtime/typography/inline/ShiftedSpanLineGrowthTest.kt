package com.styleconverter.runtime.typography.inline

// Wave 56 (lane L18, U1) — a sup / sub member makes its line box taller
// (CSS 2.1 §10.8.1). Pinned on the VERBATIM per-test IR of
// css-text-decor/text-decoration-inset-005, against the reference picture:
// heading line top 129.44, baselines on rows 167 and 213. Twin of
// ShiftedSpanLineGrowthTests.swift — same numbers.

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.typography.UAHeadingFaceReplay
import com.styleconverter.runtime.typography.UAHeadingFaceWire
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftedSpanLineGrowthTest {

    /** The folded heading exactly as the renderer folds it. */
    private val folded: InlineRunFold.Outcome.Folded by lazy {
        val s = UAHeadingFaceReplay.site(
            UAHeadingFaceWire.INSET_005, "text-decoration-inset-005__1__0-069")
        val plan = InlineRunPlan.resolve(s.component.runs, s.component.children)!!
        InlineRunFold.fold(plan.entries, s.component.children!!, s.mergedPreUa, s.component.lang)
            as InlineRunFold.Outcome.Folded
    }

    /** The run as laid out at the 2em face: L = 40, Compose pitch 40. */
    private fun layout(final: String, baselineInLine: Float): ShiftedSpanLineGrowth.Layout? {
        val lines = final.split("\n")
        val starts = lines.runningFold(0) { at, l -> at + l.length + 1 }
        val n = lines.size
        return ShiftedSpanLineGrowth.layout(
            ShiftedSpanLineGrowth.ranges(folded.text, final, folded.spans),
            fontSizePx = 32f, lineHeightPx = 40f, lineHeightScales = true,
            lineStarts = IntArray(n) { starts[it] },
            lineEnds = IntArray(n) { starts[it] + lines[it].length },
            lineTopsPx = FloatArray(n) { it * 40f },
            lineBottomsPx = FloatArray(n) { it * 40f + 40f },
            baselinesPx = FloatArray(n) { it * 40f + baselineInLine },
            naturalHeightPx = n * 40,
        )
    }

    @Test
    fun `inset-005 - the sup raises the line top by 6,67 and the sub lowers its bottom by 5,73`() {
        val e = ShiftedSpanLineGrowth.edge(folded.spans.map { it.style }, 32f, 40f, true)
        // sup: floor(26 + (33.33 − 32) / 2) = 26, raised 32/3 + 1, over the strut's 31.
        assertEquals(6.6667f, e.top, 0.001f)
        // sub: 33.33 − 26 = 7.33, lowered 32/5 + 1, under the strut's 9.
        assertEquals(5.7333f, e.bottom, 0.001f)
    }

    @Test
    fun `inset-005 - both baselines land on the reference's rows`() {
        // Whatever the platform's own baseline is (it depends on the members).
        for (baseline in listOf(31f, 33f)) {
            val l = layout("the ultra-quick brown\nfox", baseline)!!
            assertEquals(92, l.heightPx) // 2 × 40 + 12.4
            val placement = (92 - 80) / 2
            val painted = l.plan.bands.mapIndexed { i, b ->
                Math.round(129.44f + placement + i * 40f + baseline + b.deltaYPx)
            }
            // The second row is 212 against the reference's 213: the platform
            // draws whole-pixel deltas inside a box that starts at 129.44.
            assertEquals(listOf(167, 212), painted)
            // The whole-run half-leading correction must not be added on top.
            assertTrue(l.plan.ownsBaseline)
        }
    }

    /** Rows [inkTop]..[inkBottom] belong to [line]'s band, and to no other. */
    private fun assertWhole(l: ShiftedSpanLineGrowth.Layout, line: Int, inkTop: Float, inkBottom: Float) {
        l.plan.bands.forEachIndexed { i, b ->
            if (i == line) {
                assertTrue("line $i cuts the word: $b", b.clipTopPx <= inkTop && b.clipBottomPx >= inkBottom)
            } else {
                assertTrue("line $i draws a piece of the word: $b", b.clipBottomPx <= inkTop || b.clipTopPx >= inkBottom)
            }
        }
    }

    @Test
    fun `inset-005 - the lowered word is drawn by its own line only`() {
        // Compose puts line 0's baseline on row 32 (the shifted words enlarge
        // the first line's metrics); "row" hangs 7 rows lower, 14.7 px high.
        val l = layout("the ultra-quick brown\nfox", 32f)!!
        assertWhole(l, 0, 32 + 7 - 0.5527f * 26.67f, 32 + 7 + 0.0117f * 26.67f)
        // "fox" of the next line: ink from "f" (0.7617 em) to its baseline.
        assertWhole(l, 1, 72 - 0.7617f * 32, 72.4f)
        // The bands meet: no row is lost and none is drawn twice.
        assertEquals(l.plan.bands[0].clipBottomPx, l.plan.bands[1].clipTopPx, 0f)
    }

    @Test
    fun `subelements-003 - the raised word is drawn by its own line only`() {
        // The converter's document: a <p> at 32 px with <sup>underlined</sup>.
        val host = com.styleconverter.runtime.core.renderer.SlotComposer.compose(
            com.styleconverter.runtime.core.ir.IRDocumentDecoder.decode(
                com.styleconverter.runtime.typography.DecorationPropagationTest.SUBELEMENTS_003))
            .single().children!!.single()
        val plan = InlineRunPlan.resolve(host.runs, host.children.orEmpty())!!
        val run = InlineRunFold.fold(plan.entries, host.children.orEmpty(), host.properties, null)
            as InlineRunFold.Outcome.Folded
        val final = "All this text should\nbe underlined."
        val l = ShiftedSpanLineGrowth.layout(
            ShiftedSpanLineGrowth.ranges(run.text, final, run.spans), 32f, 40f, true,
            intArrayOf(0, 21), intArrayOf(20, final.length), floatArrayOf(0f, 40f), floatArrayOf(40f, 80f),
            floatArrayOf(31f, 71f), 80)!!
        // "underlined" stands 12 rows up; "d" and "l" are 0.7275 em high.
        assertWhole(l, 1, 71 - 12 - 0.7275f * 26.67f, 59.4f)
        // The first line keeps its letters and its line, two rows below them.
        assertWhole(l, 0, 31 - 0.7275f * 32, 31 + 2 + 3f)
        assertEquals(l.plan.bands[0].clipBottomPx, l.plan.bands[1].clipTopPx, 0f)
    }

    @Test
    fun `a length line-height is inherited as is`() {
        // The sup keeps L = 40: floor(26 + 4) = 30, raised 11.67, over 31.
        val e = ShiftedSpanLineGrowth.edge(folded.spans.map { it.style }, 32f, 40f, false)
        assertEquals(10.6667f, e.top, 0.001f)
    }

    @Test
    fun `only a number and no declaration scale with the member`() {
        // The four `line-height` wires of the corpus, verbatim.
        fun scales(wire: String?): Boolean {
            val properties = listOfNotNull(wire).map {
                IRProperty("LineHeight", Json.parseToJsonElement(it)) }
            // The style the label gets: a size is resolved for every flavour.
            val style = TextStyle(lineHeight = if (wire == null) TextUnit.Unspecified else 40.sp)
            return ShiftedSpanLabel.lineHeightScales(style, properties)
        }
        assertTrue(scales(null)) // the reference's own unitless 1.25
        assertTrue(scales("""{"multiplier": 1.25, "original": {"type": "number", "value": 1.25}}"""))
        // §10.8.1: these two are inherited as the computed length.
        assertFalse(scales("""{"original": {"type": "length", "px": 32}}"""))
        assertFalse(scales("""{"multiplier": 1.5, "original": {"type": "percentage", "value": 150}}"""))
        // The keyword is not a number (its 1.2 is a stand-in on the wire).
        assertFalse(scales("""{"multiplier": 1.2, "original": "normal"}"""))
    }

    @Test
    fun `block-ellipsis-007 - a 24 px word makes its 20 px line 30 px high`() {
        // Strut 16 / 4; the word floor(23 + (30 − 29) / 2) = 23 / 7 (wave 58, L11 U8).
        val big = InlineSpanRing.Style(fontSizePx = 24f)
        assertEquals(ShiftedSpanLineGrowth.Edge(7f, 3f),
            ShiftedSpanLineGrowth.edge(listOf(big), 16f, 20f, lineHeightScales = true))
        val spans = listOf(InlineRunFold.Span(memberIndex = 0, start = 0, end = 6, style = big))
        assertEquals(1, ShiftedSpanLineGrowth.ranges("Line 1 Line 2", "Line 1\nLine 2", spans).size)
    }

    @Test
    fun `block-ellipsis-005 - a bigger word under another line grows it unless their letters touch`() {
        // Wave 59 (lane L3): "Line 1 / Line 2 / Line 3" with a 24 px third line, all baselines 14 rows down.
        val big = InlineSpanRing.Style(fontSizePx = 24f)
        fun layout(second: String): ShiftedSpanLineGrowth.Layout? {
            val lines = listOf("Line 1", second, "Line 3")
            val final = lines.joinToString("\n")
            return ShiftedSpanLineGrowth.layout(
                listOf(ShiftedSpanLineGrowth.Range(14, 20, big)), 16f, 20f, true,
                intArrayOf(0, 7, 14), intArrayOf(6, 13, final.length),
                floatArrayOf(0f, 20f, 40f), floatArrayOf(20f, 40f, 60f), floatArrayOf(14f, 34f, 54f), 60,
                lineDescends = BooleanArray(3) { ShiftedSpanLineGrowth.descends(lines[it]) })
        }
        // 20 + 20 + 30, as Chrome lays it out; no digit or "Line" hangs below its baseline.
        assertEquals(70, layout("Line 2")!!.heightPx)
        // The "g" would reach the rows of the big letters: the lines keep their height.
        assertNull(layout("Ling 2"))
    }

    @Test
    fun `nothing grows without a shifted or resized member or without a line box`() {
        // Every span on the line and of the host's size: no range, hence the caller's untouched path.
        val flat = folded.spans.map {
            it.copy(style = it.style.copy(shift = null, fontSizePx = null, fontSizeEm = null)) }
        assertTrue(ShiftedSpanLineGrowth.ranges(folded.text, folded.text, flat).isEmpty())
        assertNull(ShiftedSpanLineGrowth.layout(emptyList(), 32f, 40f, true,
            intArrayOf(0), intArrayOf(3), floatArrayOf(0f), floatArrayOf(40f), floatArrayOf(31f), 40))
        assertEquals(ShiftedSpanLineGrowth.NONE,
            ShiftedSpanLineGrowth.edge(folded.spans.map { it.style }, 32f, 0f, true))
    }

    @Test
    fun `the renderer snaps to the grown boxes and lets the plan own the baseline`() {
        // The seam is Compose code a JVM test cannot run: pin its tokens.
        val rel = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .first { File(it, rel).exists() }
        val src = File(root, rel).readText().replace(Regex("\\s+"), " ")
        assertTrue(src.contains("val target = grown?.heightPx ?: Math.round(lines * refLineBoxPx)"))
        assertTrue(src.contains("val plan = grown?.plan ?: com.styleconverter"))
        assertTrue(src.contains("label.lineHeightScales(textStyle, properties)"))
        assertTrue(src.contains("linePitchPlan.value?.ownsBaseline != true"))
    }
}
