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
    fun `nothing grows without a shifted member or without a line box`() {
        // Every span un-shifted: no range, hence the caller's untouched path.
        val flat = folded.spans.map { it.copy(style = it.style.copy(shift = null)) }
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
