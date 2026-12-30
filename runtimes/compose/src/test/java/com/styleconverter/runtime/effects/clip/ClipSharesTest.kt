package com.styleconverter.runtime.effects.clip

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A share and a length together inside a basic shape: the outline of the px shape. Wires as the converter writes them. */
class ClipSharesTest {

    private fun shape(wire: String) = ClipPathExtractor.extractClipPathConfig(listOf("ClipPath" to Json.parseToJsonElement(wire))).shape

    private fun settled(wire: String, w: Float = 200f, h: Float = 100f): ClipShape? =
        ClipPathExtractor.shapeOf(ClipShares.settled((shape(wire) as ClipShape.Shares).wire, w, h))

    private val half = """{"original":{"v":50.0,"u":"PERCENT"}}"""

    @Test fun `an inset with shares is the inset of its pixels`() {
        val i = settled("""{"type":"inset","t":{"expr":"calc(10% + 2px)"},"r":{"expr":"min(50%, 30px)"},"b":{"px":4.0},"l":{"original":{"v":5.0,"u":"PERCENT"}}}""") as ClipShape.Inset
        assertEquals(listOf(12f, 30f, 4f, 10f), listOf(i.top, i.right, i.bottom, i.left).map { it.value })
        val box = ClipRectShapes.insetRoundRect(i, Rect(0f, 0f, 200f, 100f), Density(1f))
        assertEquals(Rect(10f, 12f, 170f, 96f), Rect(box.left, box.top, box.right, box.bottom))
    }

    @Test fun `one radius with a share is wider than high`() {
        val i = settled("""{"type":"inset","t":{"px":0.0},"r":{"px":0.0},"b":{"px":0.0},"l":{"px":0.0},"round":{"expr":"calc(5% + 4px)"}}""") as ClipShape.Inset
        assertEquals(14f, i.corners!!.horizontal[0].length.value, 0.01f)
        assertEquals(9f, i.corners!!.vertical[2].length.value, 0.01f)
    }

    @Test fun `circles, ellipses and polygons`() {
        // Half the diagonal over the root of two, less 4px (css-shapes-1 section 3.1).
        val alone = settled("""{"type":"circle","expr":"calc(50% - 4px)"}""") as ClipShape.Circle
        assertEquals(75.06f, (alone.radius as ClipRadius.Fixed).dp.value, 0.01f)
        val c = settled("""{"type":"circle","r":{"expr":"min(50%, 40px)"},"pos":{"x":{"expr":"calc(50% - 8px)"},"y":$half}}""") as ClipShape.Circle
        assertEquals(40f, (c.radius as ClipRadius.Fixed).dp.value, 0.01f)
        assertEquals(92f, c.centerXDp!!.value, 0.01f); assertEquals(50f, c.centerYDp!!.value, 0.01f)
        val e = settled("""{"type":"ellipse","rx":{"expr":"calc(50% - 20px)"},"ry":{"expr":"calc(10% - 90px)"},"pos":{"x":$half,"y":$half}}""") as ClipShape.Ellipse
        assertEquals(80f, (e.radiusX as ClipRadius.Fixed).dp.value, 0.01f); assertEquals(0f, (e.radiusY as ClipRadius.Fixed).dp.value, 0f)
        val p = settled("""{"type":"polygon","points":[{"x":{"expr":"calc(100% - 20px)"},"y":{"px":0.0}},{"x":100.0,"y":100.0}]}""") as ClipShape.Polygon
        assertEquals(180f, (p.points[0].x as ClipShape.PolygonAxis.Length).dp.value, 0.01f)
        assertEquals(ClipShape.PolygonAxis.Percent(100f), p.points[1].x)
    }

    @Test fun `xywh and rect take percentages`() {
        val x = settled("""{"type":"xywh","x":{"original":{"v":10.0,"u":"PERCENT"}},"y":{"px":5.0},"w":$half,"h":{"expr":"calc(50% - 4px)"},"round":{"px":3.0}}""") as ClipShape.Xywh
        assertEquals(listOf(20f, 5f, 100f, 46f, 3f), listOf(x.x, x.y, x.w, x.h, x.round).map { it.value })
        val r = settled("""{"type":"rect","t":{"original":{"v":10.0,"u":"PERCENT"}},"r":"auto","b":$half,"l":{"px":0.0}}""") as ClipShape.Rect
        assertEquals(listOf(10f, null, 50f, 0f), listOf(r.top, r.right, r.bottom, r.left).map { it?.value })
    }

    @Test fun `the painter asks with the box it has`() {
        val config = ClipPathExtractor.extractClipPathConfig(listOf("ClipPath" to Json.parseToJsonElement("""{"type":"xywh","x":{"px":0.0},"y":{"px":0.0},"w":{"expr":"calc(50% + 10px)"},"h":$half}""")))
        val drawn = ClipPathApplier.createShape(config)!!.createOutline(Size(400f, 200f), LayoutDirection.Ltr, Density(2f))
        assertEquals(Rect(0f, 0f, 220f, 100f), drawn.bounds)
    }

    @Test fun `a length nobody can read makes no clip`() = assertNull(shape("""{"type":"inset","t":{"expr":"calc(1px * 1px)"},"r":{"px":0.0},"b":{"px":0.0},"l":{"px":0.0}}"""))

    /** `circle(calc(50% - 4px))` has its text beside the shape's name: the containing block is not its measure. */
    @Test fun `the resolver leaves the radius of a circle alone`() {
        val circle = com.styleconverter.runtime.core.ir.IRProperty("ClipPath", Json.parseToJsonElement("""{"type":"circle","expr":"calc(50% - 4px)"}"""))
        val ctx = com.styleconverter.runtime.core.variables.DynamicValueResolver.Context(containingBlockWidthPx = 300f)
        assertEquals(listOf(circle), com.styleconverter.runtime.core.variables.DynamicValueResolver.resolve(listOf(circle), emptyMap(), ctx).properties)
    }
}
