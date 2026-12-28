package com.styleconverter.runtime.color

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.effects.mask.MaskLayers
import com.styleconverter.runtime.page.PageExcerpts
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Wave 60 (lane android): every background layer has a place of its own, on rows of a page as the converter writes
 * them (LayerRows). Swift twin: BackgroundLayerTests.
 */
class BackgroundLayersTest {

    private fun pairs(c: IRComponent) = c.properties.map { it.type to it.data }
    private fun config(doc: String) = ColorExtractor.extractColorConfig(pairs(PageExcerpts.root(doc)))

    /** css-backgrounds-3 §2.1: entry i belongs to image i. */
    @Test fun eachLayerHasItsPlace() {
        val icon = config(LayerRows.iconRight)
        assertEquals(BackgroundPositionConfig(1f, .5f, xOffset = (-8).dp), icon.positionAt(0))
        assertEquals(BackgroundPositionConfig(), icon.positionAt(1))
        assertEquals(listOf(BackgroundPositionConfig(), BackgroundPositionConfig.CENTER), List(2) { config(LayerRows.veil).positionAt(it) })
        assertEquals(4, List(4) { config(LayerRows.corners).positionAt(it) }.toSet().size)
    }

    /** … a shorter list starts again, and an axis declared after the list holds for every layer. */
    @Test fun aShortListStartsAgain() {
        val corners = config(LayerRows.corners)
        assertEquals(corners.positionAt(0), corners.positionAt(4))
        val box = pairs(PageExcerpts.root(LayerRows.corners))
        val down = box.first { it.first == "BackgroundPosition" }
        val across = "BackgroundPositionX" to kotlinx.serialization.json.Json.parseToJsonElement("""{"type":"length","px":3}""")
        val moved = ColorExtractor.extractColorConfig(box + across)
        assertEquals(List(4) { 3.dp }, List(4) { moved.positionAt(it).xOffset })
        assertEquals(listOf(0f, 0f, 1f, 1f), List(4) { moved.positionAt(it).y })
        // The list again, later: it replaces the axis.
        assertEquals(corners.backgroundPositions, ColorExtractor.extractColorConfig(box + across + down).backgroundPositions)
    }

    /** css-masking-1: a mask has one place per layer too, and a percentage is one. */
    @Test fun aMaskHasTwoPlaces() {
        val mask = MaskLayers.of(pairs(PageExcerpts.root(LayerRows.maskPlaces)))!!
        assertEquals(listOf(BackgroundPositionConfig(), BackgroundPositionConfig.BOTTOM_RIGHT), List(2) { mask.positionAt(it) })
    }
}
