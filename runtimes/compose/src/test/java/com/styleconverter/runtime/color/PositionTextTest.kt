package com.styleconverter.runtime.color

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** `background-position` and `background-size` with a share beside a length. Wires as the converter writes them. */
class PositionTextTest {

    private fun config(vararg declared: Pair<String, String>) =
        ColorExtractor.extractColorConfig(declared.map { it.first to Json.parseToJsonElement(it.second) })

    private fun start(vararg declared: Pair<String, String>): Offset =
        ColorApplier.tileAnchor(Size(200f, 100f), Size(40f, 20f), config(*declared).positionAt(0)) { it.value }

    @Test fun `the share counts from the free space`() {
        val at = start("BackgroundPositionX" to """{"type":"raw","value":"calc(50% + 4px)"}""",
            "BackgroundPositionY" to """{"type":"raw","value":"bottom calc(10% + 4px)"}""")
        assertEquals(84f, at.x, 0.01f); assertEquals(68f, at.y, 0.01f)
        assertEquals(30f, start("BackgroundPositionX" to """{"type":"raw","value":"min(30px, 50%)"}""").x, 0.01f)
    }

    @Test fun `in a layer of the shorthand`() {
        val at = start("BackgroundPosition" to """[{"type":"two-value","x":{"type":"length","expr":"calc(50% - 10px)"},"y":{"type":"edge-offset","edge":"BOTTOM","offset":{"expr":"calc(10% + 4px)"}}}]""")
        assertEquals(70f, at.x, 0.01f); assertEquals(68f, at.y, 0.01f)
    }

    @Test fun `a later declaration takes the whole axis`() {
        val at = start("BackgroundPositionX" to """{"type":"length","px":20.0}""", "BackgroundPositionX" to """{"type":"percentage","percentage":50.0}""")
        assertEquals(80f, at.x, 0.01f)
        assertEquals(20f, start("BackgroundPositionX" to """{"type":"raw","value":"calc(50% + 4px)"}""",
            "BackgroundPositionX" to """{"type":"length","px":20.0}""").x, 0.01f)
    }

    @Test fun `a tile of a share and a length`() {
        val size = ColorExtractor.extractBackgroundSizeLayers(Json.parseToJsonElement("""[{"w":{"expr":"calc(50% - 4px)"},"h":{"expr":"min(50%, 30px)"}}]""")).single()
        assertEquals(Size(96f, 30f), ColorApplier.imageTileSize(Size(200f, 100f), 10f, 10f, size) { it.value })
        assertTrue(ColorApplier.gradientNeedsGeometry(size, BackgroundPositionConfig(), BackgroundRepeatAxes()))
        // One axis is auto: the other keeps the picture's proportions.
        val wide = ColorExtractor.extractBackgroundSizeLayers(Json.parseToJsonElement("""[{"w":{"expr":"calc(50% - 4px)"}}]""")).single()
        assertEquals(Size(192f, 384f), ColorApplier.imageTileSize(Size(400f, 200f), 10f, 20f, wide) { it.value * 2 })
    }
}
