package com.styleconverter.runtime.content

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.effects.clip.ClipPathExtractor
import com.styleconverter.runtime.effects.clip.ClipRadius
import com.styleconverter.runtime.effects.clip.ClipShape
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 62 — `clip-path` on generated content, read by the reader of elements (css-shapes-1 §3.1). */
class PseudoClipTest {

    private fun shape(css: String) = PseudoDeclarations.one("clip-path", css, JsonObject(emptyMap()))
        ?.let { list -> ClipPathExtractor.extractClipPathConfig(list.map { it.type to it.data }).shape }

    @Test fun `an arrow, a dot and a slice`() {
        fun percent(v: Float) = ClipShape.PolygonAxis.Percent(v)
        assertEquals(ClipShape.Polygon(listOf(ClipShape.PolygonPoint(ClipShape.PolygonAxis.Length(0.dp), ClipShape.PolygonAxis.Length(0.dp)),
            ClipShape.PolygonPoint(percent(100f), ClipShape.PolygonAxis.Length(0.dp)), ClipShape.PolygonPoint(percent(50f), percent(100f)))),
            shape("polygon(0 0,100% 0,50% 100%)"))
        assertEquals(ClipRadius.Percentage(40f) to (100f to 0f), (shape("circle(40% at top right)") as ClipShape.Circle).let { it.radius to (it.centerX to it.centerY) })
        assertEquals(ClipRadius.ClosestSide, (shape("circle()") as ClipShape.Circle).radius)
        val slice = shape("inset(2px 0 4px round 3px)") as ClipShape.Inset
        assertEquals(listOf(2.dp, 0.dp, 4.dp, 0.dp, 3.dp), listOf(slice.top, slice.right, slice.bottom, slice.left, slice.borderRadius))
    }

    @Test fun `none clips nothing, and an unknown shape is no value`() {
        assertEquals(emptyList<Any>(), PseudoDeclarations.one("clip-path", "none", JsonObject(emptyMap())))
        for (css in listOf("polygon(0 0, 1px)", "polygon(evenodd, 0 0, 1px 0, 1px 1px)", "circle(1px 2px)", "url(#a)", "border-box")) assertNull(css, shape(css))
    }
}
