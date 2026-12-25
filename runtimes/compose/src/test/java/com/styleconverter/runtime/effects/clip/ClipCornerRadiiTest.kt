package com.styleconverter.runtime.effects.clip

// Wave 56 (L9 U4) — independent corner radii of inset() / xywh(). The first
// wire is the converter's output for WPT css-masking/clip-path/
// clip-path-inset-round-rendering (`inset(11.2923% round 50% 50% 0 0)` on a
// 661x445 box), whose reference draws the same green arch.

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipCornerRadiiTest {

    private val density = Density(1f)
    private fun shape(json: String) =
        ClipPathExtractor.extractClipPathConfig(listOf("ClipPath" to Json.parseToJsonElement(json))).shape

    @Test
    fun `the corpus arch scales both top radii by one factor and keeps square feet`() {
        val side = """{"original":{"v":11.2923,"u":"PERCENT"}}"""
        val half = """{"original":{"v":50,"u":"PERCENT"}}"""
        val inset = shape("""{"type":"inset","t":$side,"r":$side,"b":$side,"l":$side,
            "roundCorners":{"h":[$half,$half,{"px":0},{"px":0}]}}""") as ClipShape.Inset
        val r = ClipRectShapes.insetRoundRect(inset, Rect(0f, 0f, 661f, 445f), density)
        assertEquals(74.642f, r.left, 0.01f)
        assertEquals(511.716f, r.width, 0.01f)
        // 330.5 + 330.5 does not fit 511.7: every radius shrinks by 0.7742,
        // so the arch is half the width and 222.5 x 0.7742 tall.
        assertEquals(255.858f, r.topLeftCornerRadius.x, 0.01f)
        assertEquals(172.251f, r.topLeftCornerRadius.y, 0.01f)
        assertEquals(r.topLeftCornerRadius, r.topRightCornerRadius)
        assertEquals(CornerRadius(0f, 0f), r.bottomRightCornerRadius)
        assertEquals(CornerRadius(0f, 0f), r.bottomLeftCornerRadius)
    }

    @Test
    fun `slash radii land per axis, in CSS corner order`() {
        val x = shape("""{"type":"xywh","x":{"px":0},"y":{"px":0},"w":{"px":90},"h":{"px":90},"roundCorners":
            {"h":[{"px":1},{"px":2},{"px":3},{"px":4}],"v":[{"px":5},{"px":6},{"px":7},{"px":8}]}}""") as ClipShape.Xywh
        val r = x.corners!!.roundRect(Rect(0f, 0f, 90f, 90f), Size(200f, 200f), density)
        assertEquals(CornerRadius(1f, 5f), r.topLeftCornerRadius)
        assertEquals(CornerRadius(2f, 6f), r.topRightCornerRadius)
        assertEquals(CornerRadius(3f, 7f), r.bottomRightCornerRadius)
        assertEquals(CornerRadius(4f, 8f), r.bottomLeftCornerRadius)
    }

    @Test
    fun `the one-value radius keeps its own path`() {
        // clip-path-inset-round-percent: 8% of the 100px box, on a 100x20 strip.
        val inset = shape("""{"type":"inset","t":{"original":{"v":80,"u":"PERCENT"}},"r":{"px":0},"b":{"px":0},
            "l":{"px":0},"round":{"original":{"v":8,"u":"PERCENT"}}}""") as ClipShape.Inset
        assertNull(inset.corners)
        val r = ClipRectShapes.insetRoundRect(inset, Rect(0f, 0f, 100f, 100f), density)
        assertEquals(CornerRadius(8f, 8f), r.bottomLeftCornerRadius)
        assertEquals(80f, r.top, 0.001f)
    }
}
