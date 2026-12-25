package com.styleconverter.runtime.effects.clip

// Wave 56 (L9 U2) — `closest-corner` / `farthest-corner` radii. The wires are
// the converter's output for WPT css-masking/clip-path/clip-path-{circle-
// closest-corner,circle-farthest-corner,ellipse-closest-farthest-corner}; the
// expected radii are the references' own numbers (a 500px-wide circle, and an
// SVG ellipse with rx 247.487 / ry 125). Pure arithmetic, like the rest of the
// clip suite: the Outline itself needs an android.graphics.Path.

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ClipCornerRadiusTest {

    private val density = Density(1f)
    private fun shape(json: String) =
        ClipPathExtractor.extractClipPathConfig(listOf("ClipPath" to Json.parseToJsonElement(json))).shape

    /** Radius of a circle wire on a [w]x[h] box, centre read from the wire. */
    private fun circleRadius(json: String, w: Float, h: Float): Float {
        val c = shape(json) as ClipShape.Circle
        return ClipRadialShapes.resolveCircleRadius(
            c.radius, Size(w, h),
            ClipRadialShapes.axisCenter(c.centerXDp, c.centerX, c.centerFromRight, w, density),
            ClipRadialShapes.axisCenter(c.centerYDp, c.centerY, c.centerFromBottom, h, density),
            density,
        )
    }

    @Test
    fun `the two circle tests both resolve to 250`() {
        assertEquals(250f, circleRadius(
            """{"type":"circle","r":"closest-corner","pos":{"x":{"px":150},"y":{"px":200}}}""", 350f, 450f), 0.001f)
        assertEquals(250f, circleRadius(
            """{"type":"circle","r":"farthest-corner","pos":{"x":{"px":200},"y":{"px":150}}}""", 200f, 300f), 0.001f)
    }

    @Test
    fun `the ellipse uses the same distance on either axis`() {
        val e = shape(
            """{"type":"ellipse","rx":"farthest-corner","ry":"closest-corner","pos":{"x":{"px":175},"y":{"px":100}}}""",
        ) as ClipShape.Ellipse
        fun r(radius: ClipRadius, horizontal: Boolean) = ClipRadialShapes.resolveEllipseRadius(
            radius, Size(250f, 275f), 175f, 100f, density, isHorizontal = horizontal)
        assertEquals(247.487f, r(e.radiusX, true), 0.001f)
        assertEquals(125f, r(e.radiusY, false), 0.001f)
    }

    @Test
    fun `a centre outside the box still measures to a real corner`() {
        // Centre 30px left of and 40px above a 100x100 box: 50 to its nearest corner.
        assertEquals(50f, ClipRadialShapes.cornerDistance(Size(100f, 100f), -30f, -40f, farthest = false), 0.001f)
    }
}
