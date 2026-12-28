package com.styleconverter.runtime.page

// Wave 60. An app draws with two or three pixels in a css px; every test picture has
// one. So a rule that mixes the two units is right in all pictures and wrong in an app:
// at density 2 a round face in a flex row left room for half of itself, and a line under
// a link was half as thick and at half its distance. Here each rule gets the numbers of
// a text laid out in two pixels per css px, and must answer twice what it says for one.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.styleconverter.runtime.color.inCssPx
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.effects.shadow.ShadowApplier
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.layout.InlineBlockAtom
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.layout.flexbox.FlexFlowSize
import com.styleconverter.runtime.sizing.CalcSizeBasis
import com.styleconverter.runtime.sizing.CalcSizeValue
import com.styleconverter.runtime.typography.ComposedLinePitch
import com.styleconverter.runtime.typography.DecorationColorOps
import com.styleconverter.runtime.typography.DecorationOps
import com.styleconverter.runtime.typography.DecorationRanges
import com.styleconverter.runtime.typography.inPixels
import com.styleconverter.runtime.typography.inline.ShiftedSpanLineGrowth
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class StylePageDensityTest {

    private fun px(type: String, value: Double) = IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(value))))

    private fun box(vararg properties: IRProperty) = IRComponent(id = "b", name = "b", properties = properties.toList())

    @Test
    fun `the sizes of a flex item are pixels, its shares stay shares`() {
        val face = FlexFlowItem.of(box(px("Width", 60.0), px("MinWidth", 20.0), px("MaxWidth", 80.0), px("MarginRight", 12.0)),
            row = true, alignItems = FlexFlowItem.Align.CENTER)
        val drawn = face.scaled(2f)
        assertEquals(2 * face.basis!!.used(null)!!, drawn.basis!!.used(null)!!, 0f)
        assertEquals(2 * face.minMain!!.used(null)!!, drawn.minMain!!.used(null)!!, 0f)
        assertEquals(2 * face.maxMain!!.used(null)!!, drawn.maxMain!!.used(null)!!, 0f)
        // calc(50% - 6px) of 600 pixels at two in a css px.
        assertEquals(288f, FlexFlowSize(-6f, 0.5f).scaled(2f).used(600f)!!, 0f)
    }

    @Test
    fun `a box is raised in the pixels of its line`() {
        val line = BoxLine.Strut(up = 30f, down = 10f, space = 8f, halfX = 8f, size = 32f, density = 2f)
        assertEquals(6f, BoxLine.raise(box(px("VerticalAlign", 3.0)), line), 0f)
        val one = BoxLine.Strut(up = 15f, down = 5f, space = 4f, halfX = 4f, size = 16f)
        val word = box(IRProperty("VerticalAlign", JsonPrimitive("SUPER")))
        assertEquals(2 * BoxLine.raise(word, one), BoxLine.raise(word, line), 0.001f)
    }

    /** The band under or through a text of 16 css px whose line has its baseline at [baseline]. */
    private fun band(kind: DecorationColorOps.LineKind, density: Float, baseline: Float) = DecorationRanges.bands(
        requests = listOf(DecorationColorOps.DecorationLine(kind, null)),
        lines = listOf(DecorationRanges.VisualLine(0, 4, baseline)),
        paragraph = DecorationRanges.Paragraph(16f, 8f, DecorationOps.LineStyle.SOLID, thicknessPx = 2f, underlineOffsetPx = 3f, density = density),
        textLength = 4, mapOffset = { it }, spanX = { _, _, _ -> 0f to 40f * density }, isRtl = { false },
    ).single().band

    @Test
    fun `a line under a text is as far and as thick as in the pictures`() {
        val one = band(DecorationColorOps.LineKind.UNDERLINE, 1f, 15f)
        val two = band(DecorationColorOps.LineKind.UNDERLINE, 2f, 30f)
        assertEquals(2 * one.thickness, two.thickness, 0f)
        assertEquals(2 * one.top, two.top, 0f)
        val over = band(DecorationColorOps.LineKind.OVERLINE, 2f, 30f)
        // Its place comes from the rounded ascent, so a pixel of the screen may be between them.
        assertEquals(2 * band(DecorationColorOps.LineKind.OVERLINE, 1f, 15f).top, over.top, 1f)
    }

    @Test
    fun `a row of boxes keeps the room below its baseline`() {
        fun row(px: Double) = InlineBlockAtom.rootRowPlan(listOf(100 * px, 80 * px), listOf(30 * px, 50 * px), 358 * px, 4 * px, strutScale = px)
        val one = row(1.0)
        val two = row(2.0)
        assertEquals(54.0, one.heightPx, 0.0)
        assertEquals(108.0, two.heightPx, 0.0)
        assertEquals(one.yPx.map { 2 * it }, two.yPx)
    }

    @Test
    fun `calc-size adds css px to a size in pixels`() {
        val size = CalcSizeValue(CalcSizeBasis.AUTO, 1.0, 20.0)
        assertEquals(100, size.targetPx(80, 1f))
        assertEquals(200, size.targetPx(160, 2f))
    }

    @Test
    fun `the shadow of letters`() {
        val read = Shadow(offset = Offset(3f, 1f), blurRadius = ShadowApplier.blurMaskRadius(4f))
        assertSame(read, read.inPixels(1f))
        val drawn = read.inPixels(2f)
        assertEquals(Offset(6f, 2f), drawn.offset)
        assertEquals(ShadowApplier.blurMaskRadius(8f), drawn.blurRadius, 0.001f)
        assertEquals(0f, Shadow(offset = Offset(1f, 1f), blurRadius = 0f).inPixels(3f).blurRadius, 0f)
    }

    @Test
    fun `a gradient of the pictures is the very same brush`() {
        val brush = Brush.linearGradient(listOf(Color.Red, Color.Blue))
        assertSame(brush, brush.inCssPx(1f))
        assertNotSame(brush, brush.inCssPx(2f))
    }

    @Test
    fun `a line made taller by a raised word, and a heading's rest`() {
        val layout = ShiftedSpanLineGrowth.Layout(45, ComposedLinePitch.Plan(listOf(ComposedLinePitch.Band(-4f, 20f, 3f)), ownsBaseline = true))
        assertEquals(ShiftedSpanLineGrowth.Layout(90, ComposedLinePitch.Plan(listOf(ComposedLinePitch.Band(-8f, 40f, 6f)), ownsBaseline = true)),
            layout.scaled(2f))
        // An <h3> of two lines: 18.72 + 46.8 + 18.72 css px are 168.48 pixels, and 37 + 94 + 37 of them.
        val h3 = HeadingRootEnd(23.4f, 18.72f, 18.72f)
        assertEquals(0, h3.scaled(2f).correction(94))
        assertEquals(1, h3.scaled(2f).correction(93))
        assertEquals(-1, h3.correction(47))
    }
}
