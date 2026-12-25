package com.styleconverter.runtime.effects.clip

// Wave 57 (L14 U8): `clip-path: rect(top right bottom left)`. The converter writes it and the
// SwiftUI runtime reads it, but this extractor answered null, so the box was drawn unclipped.
// The wires are the converter's output; rect(10px 150px 110px 10px) on 160x120 is
// fixtures/properties/effects/clip-path-basic-shapes.json ClipPath_Rect.

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ClipPathRectTest {

    /** The outline this wire clips a [w]x[h] border box to, through the real Shape. */
    private fun outline(json: String, w: Float, h: Float): Outline.Rounded {
        val config = ClipPathExtractor.extractClipPathConfig(listOf("ClipPath" to Json.parseToJsonElement(json)))
        val ref = ClipPathApplier.ClipRefBox(config.box, config.geometryBox, ClipReferenceBox.nodeInsets(config.box, null))
        return ClipRectShapes.createRectShape(config.shape as ClipShape.Rect, ref)
            .createOutline(Size(w, h), LayoutDirection.Ltr, Density(2f)) as Outline.Rounded
    }

    private fun bounds(json: String, w: Float, h: Float): Rect =
        outline(json, w, h).roundRect.let { Rect(it.left, it.top, it.right, it.bottom) }

    @Test
    fun `the fixture keeps the middle of the box`() {
        // Density 2: a 160x120 box is 320x240 pixels, and every offset doubles.
        assertEquals(Rect(20f, 20f, 300f, 220f), bounds(
            """{"type":"rect","t":{"px":10.0},"r":{"px":150.0},"b":{"px":110.0},"l":{"px":10.0}}""", 320f, 240f))
    }

    @Test
    fun `auto sides are the sides of the box`() {
        assertEquals(Rect(0f, 20f, 320f, 240f), bounds(
            """{"type":"rect","t":{"px":10.0},"r":"auto","b":"auto","l":"auto"}""", 320f, 240f))
    }

    @Test
    fun `a right edge left of the left edge keeps nothing`() {
        assertEquals(0f, bounds(
            """{"type":"rect","t":"auto","r":{"px":20.0},"b":"auto","l":{"px":50.0}}""", 320f, 240f).width, 0f)
    }

    @Test
    fun `round gives every corner the radius`() {
        val r = outline("""{"type":"rect","t":"auto","r":"auto","b":"auto","l":"auto","round":{"px":12.0}}""", 320f, 240f)
        assertEquals(24f, r.roundRect.topLeftCornerRadius.x, 0.01f)
        assertEquals(24f, r.roundRect.bottomRightCornerRadius.y, 0.01f)
    }
}
