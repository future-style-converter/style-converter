package com.styleconverter.runtime.color

// Wave 61: stops of a gradient that mix a share and a length (css-images-4 §3.5.1). Twin: GradientSharesTests.swift.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.LengthText
import com.styleconverter.runtime.core.renderer.WrittenValue
import com.styleconverter.runtime.effects.mask.MaskApplier
import com.styleconverter.runtime.effects.mask.MaskExtractor
import com.styleconverter.runtime.effects.mask.MaskGradientConfig
import com.styleconverter.runtime.effects.mask.MaskStopLengths
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.roundToInt

class GradientSharesTest {

    /** Where the stops of [text] stand on a line of [line] px, in px. */
    private fun places(text: String, line: Float): List<Double> {
        val raw = JsonArray(listOf(JsonObject(mapOf("raw" to JsonPrimitive(text)))))
        val layers = WrittenValue.typed(IRProperty("BackgroundImage", raw), LengthText.Bases(16.0)) ?: return emptyList()
        val stops = when (val layer = ColorExtractor.extractBackgroundImages(layers).last()) {
            is BackgroundImageConfig.LinearGradient -> layer.colorStops
            is BackgroundImageConfig.RadialGradient -> layer.colorStops
            is BackgroundImageConfig.ConicGradient -> layer.colorStops
            else -> return emptyList()
        }
        return GradientStopResolver.fixup(stops, line).map { (it.loc * line * 100).roundToInt() / 100.0 }
    }

    @Test
    fun `a stop counts from the line`() {
        assertEquals(listOf(32.0, 118.0), places("linear-gradient(to right, #c44 32px, #3b82c4 calc(100% - 32px))", 150f))
        assertEquals(listOf(12.0, 28.0), places("linear-gradient(#c44 calc(50% - 8px), #3b82c4 calc(50% + 8px))", 40f))
        assertEquals(listOf(25.0, 40.0), places("linear-gradient(45deg, #c44 min(50%, 30px), #3b82c4 max(60%, 40px))", 50f))
        assertEquals(listOf(32.0, 80.0), places("radial-gradient(circle 80px, #c44 calc(50% - 8px), #3b82c4)", 80f))
    }

    /** Around a circle an angle is a share. */
    @Test
    fun `a conic stop mixes a share and an angle`() {
        assertEquals(listOf(100.0, 260.0), places("conic-gradient(#c44 calc(25% + 10deg), #3b82c4 calc(75% - 10deg))", 360f))
        assertEquals(listOf(90.0, 216.0), places("conic-gradient(#c44 90deg, #3b82c4 calc(0.5turn + 10%))", 360f))
    }

    /** Two places, a hint in the middle, a picture above: the layer is drawn. */
    @Test
    fun `the layer stays`() {
        assertEquals(listOf(10.0, 45.0, 100.0), places("url(a.png), linear-gradient(#c44 10px calc(50% - 5px), #393)", 100f))
        assertEquals(listOf(0.0, 100.0), places("linear-gradient(#c44, calc(50% - 30px), #3b82c4)", 100f))
        // A number is no place: Chrome drops this one too.
        assertEquals(emptyList<Double>(), places("linear-gradient(#c44 calc(5), #3b82c4)", 100f))
    }

    /** The last 40px of a masked row fade. */
    @Test
    fun `a mask counts from its line`() {
        val image = Json.parseToJsonElement("""{"values":[{"type":"linear-gradient","angle":{"deg":90},"stops":[
            {"color":{"srgb":{"r":0,"g":0,"b":0}},"position":null,"positionLength":{"expr":"calc(100% - 40px)"}},
            {"color":{"srgb":{"r":0,"g":0,"b":0,"a":0}},"position":null}]}]}""")
        val config = MaskExtractor.extractMaskConfig(listOf("MaskImage" to image))
        val box = Size(320f, 40f)
        val placed = MaskStopLengths.placed(config.gradient!!, box, density = 2f) as MaskGradientConfig.Linear
        assertEquals(listOf(0.75f, 1f), placed.colorStops.map { it.position })
        // And so does the brush the applier paints with.
        val wanted = Brush.linearGradient(0.75f to Color.Black, 1f to Color.Black.copy(alpha = 0f), start = Offset(0f, 20f), end = Offset(320f, 20f))
        val drawn = MaskApplier.gradientBrush(config.gradient!!, box, 2f, config.mode)
        assertEquals(wanted.toString(), drawn.toString())
    }
}
