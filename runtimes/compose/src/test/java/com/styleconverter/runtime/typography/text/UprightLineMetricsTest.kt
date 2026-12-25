package com.styleconverter.runtime.typography.text

// Wave 56 (lane L16, U2) — JVM pins for UprightLineMetrics and for the measure
// policy that consumes it. Wires: css-writing-modes/ch-units-vrl-001 and -005
// as re-extracted by this wave (the table cell now carries its row's values).

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.uprightFlowMeasurePolicy
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class UprightLineMetricsTest {

    // The cell's typographic declarations, verbatim; only the orientation
    // differs between -001 (UPRIGHT) and -005 (SIDEWAYS).
    private fun cell(orientation: String): List<IRProperty> = Json.parseToJsonElement(
        """[{"type":"Height","data":{"type":"length","original":{"v":5,"u":"CH"}}},
           {"type":"WritingMode","data":"VERTICAL_RL"},
           {"type":"TextOrientation","data":"$orientation"},
           {"type":"LineHeight","data":{"original":{"type":"length","original":{"v":5,"u":"CH"}}}}]"""
    ).jsonArray.map { IRProperty(it.jsonObject["type"]!!.jsonPrimitive.content, it.jsonObject["data"]!!) }

    private fun config(p: List<IRProperty>) = TextExtractor.extractWritingModeConfig(p.map { it.type to it.data })

    // Inter at 20 px: the '0' is 12.59 px wide, its em box 19 + 5 = 24 px tall.
    private val interCh = { _: Float, upright: Boolean -> if (upright) 24f else 12.59f }

    // The table's `font-size: 20px`, inherited into the cell's label.
    private val style20 = TextStyle(fontSize = 20.sp)

    private fun lineHeight(orientation: String): Float {
        val p = cell(orientation)
        return UprightLineMetrics.withChLineHeight(style20, p, { config(p) }, interCh).lineHeight.value
    }

    @Test
    fun `line-height 5ch resolves along the cell's own inline axis`() {
        // -001: upright, so 5 × 24 = the reference's 120-px square.
        assertEquals(120f, lineHeight("UPRIGHT"), 1e-3f)
        // -005: sideways glyphs keep the horizontal '0': 62.95, painted 63.
        assertEquals(62.95f, lineHeight("SIDEWAYS"), 1e-3f)
    }

    @Test
    fun `every other line-height keeps its own lane`() {
        val p = cell("UPRIGHT")
        // Already resolved: the same instance back, never re-measured.
        val resolved = style20.copy(lineHeight = 30.sp)
        assertSame(resolved, UprightLineMetrics.withChLineHeight(resolved, p, { config(p) }, interCh))
        // No line-height at all: untouched, and the mode is not even read.
        assertSame(style20, UprightLineMetrics.withChLineHeight(style20, p.dropLast(1), { error("read") }, interCh))
        // Other units and shapes are not this module's.
        assertNull(UprightLineMetrics.chLineHeight(Json.parseToJsonElement("""{"multiplier":1.2,"original":"normal"}""")))
        assertNull(UprightLineMetrics.chLineHeight(
            Json.parseToJsonElement("""{"original":{"type":"length","original":{"v":1,"u":"EM"}}}""")))
        // An unmeasurable face falls back to 0.5em (css-values-4 §6.1.1).
        assertEquals(50f, UprightLineMetrics.withChLineHeight(style20, p, { config(p) }, { _, _ -> null }).lineHeight.value, 1e-3f)
        assertEquals(TextUnit.Unspecified, style20.lineHeight)
    }

    @Test
    fun `the green cell and the blue block measure to the reference's 120 squares`() {
        val m = UprightLineMetrics.of(config(cell("UPRIGHT")), emBoxPx = 24f, lineHeightPx = 120f)
        // The cell's no-break space (6 × 24 px glyph): one 120-px column.
        assertEquals(IntSize(120, 24), measure(m, 1, glyphW = 6, glyphH = 24))
        // The blue block's five digits, whose natural box Compose rounds to 25:
        // 5 × 24, not 5 × 25.
        val blue = UprightLineMetrics.of(config(cell("UPRIGHT")), emBoxPx = 24f, lineHeightPx = 25f)
        assertEquals(IntSize(25, 120), measure(blue, 5, glyphW = 13, glyphH = 25))
        // Intrinsic width — what sizes the table's column — agrees.
        val policy = policy(m, 1)
        val slots = listOf(Fake(80, 40), Fake(6, 24))
        with(policy) {
            assertEquals(120, scope.maxIntrinsicWidth(slots, Constraints.Infinity))
            assertEquals(120, scope.minIntrinsicWidth(slots, 120))
            assertEquals(120, scope.maxIntrinsicWidth(slots, 120))
        }
    }

    @Test
    fun `a run that is upright only by its characters keeps measuring itself`() {
        // available-size-011: fullwidth letters under the initial `mixed`.
        val mixed = WritingModeConfig(writingMode = WritingModeValue.VERTICAL_RL)
        assertEquals(UprightLineMetrics.NONE, UprightLineMetrics.of(mixed, 19f, 16f))
        // Unusable numbers fall back one field at a time.
        val upright = config(cell("UPRIGHT"))
        assertEquals(UprightLineMetrics(advancePx = null, lineBoxPx = 25), UprightLineMetrics.of(upright, null, 25f))
        assertEquals(UprightLineMetrics(advancePx = 24, lineBoxPx = null), UprightLineMetrics.of(upright, 24f, 0f))
    }

    @Test
    fun `the label resolves the line-height and hands the metrics to the flow`() {
        val label = source("core/renderer/ComponentRenderer.kt")
        assertTrue(label.contains("text.UprightLineMetrics.withChLineHeight("))
        assertTrue(label.contains("metrics = uprightMetrics,"))
        assertTrue(source("core/renderer/VerticalTextFlowLayout.kt")
            .contains("fallbackBudgetPx = fallbackBudgetPx, metrics = metrics)"))
    }

    // ── Plain-JVM measure plumbing (the UprightOrthogonalBudgetTest shape) ──

    private val scope = object : MeasureScope {
        override val density: Float = 1f
        override val fontScale: Float = 1f
        override val layoutDirection: LayoutDirection = LayoutDirection.Ltr
    }

    private class Fake(val w: Int, val h: Int) : Measurable {
        override val parentData: Any? = null
        override fun measure(constraints: Constraints): Placeable = object : Placeable() {
            init { measuredSize = IntSize(w, h) }
            override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
            override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) = Unit
        }
        override fun minIntrinsicWidth(height: Int) = w
        override fun maxIntrinsicWidth(height: Int) = w
        override fun minIntrinsicHeight(width: Int) = h
        override fun maxIntrinsicHeight(width: Int) = h
    }

    private fun policy(m: UprightLineMetrics, glyphs: Int) = uprightFlowMeasurePolicy(
        glyphs = List(glyphs) { "0" }, stack = LineStack.RIGHT_TO_LEFT, fallbackBudgetPx = 568.0, metrics = m) {}

    private fun measure(m: UprightLineMetrics, glyphs: Int, glyphW: Int, glyphH: Int): IntSize {
        val slots = listOf(Fake(80, 40)) + List(glyphs) { Fake(glyphW, glyphH) }
        val r = with(policy(m, glyphs)) { scope.measure(slots, Constraints(maxWidth = 358)) }
        return IntSize(r.width, r.height)
    }

    // The runtime source, found by walking up to the repo root.
    private fun source(rel: String): String {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/$rel"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }
}
