package com.styleconverter.runtime.borders

// Wave 58 (lane L44) — `border-top-left-radius` rounds the top LEFT corner in
// right-to-left text too (css-backgrounds-3 §4.1); only the flow-relative names
// (css-logical-1 §4.5) change sides. Wires as the converter writes them.
// Fails with BorderRadiusConfig.startIsLeft returning `ltr`, the shape test without
// the AbsoluteRoundedCornerShape branch of BorderRadiusApplier.shapeFor.

import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.borders.radius.BorderRadiusApplier
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.effects.backdrop.BackdropClipGeometry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicalCornersRtlTest {

    private fun radius(properties: String): BorderRadiusConfig =
        BorderRadiusExtractor.extractRadiusConfig(
            Json.parseToJsonElement("[$properties]").jsonArray.map {
                it.jsonObject.getValue("type").jsonPrimitive.content to it.jsonObject["data"]
            })

    private val topLeft = radius(
        """{"type":"BorderTopLeftRadius","data":{"px":30}},{"type":"BorderTopRightRadius","data":{"px":0}},""" +
            """{"type":"BorderBottomRightRadius","data":{"px":0}},{"type":"BorderBottomLeftRadius","data":{"px":0}}""")
    private val startStart = radius("""{"type":"BorderStartStartRadius","data":{"px":30}}""")

    /** The x radii of the top left and the top right corner. */
    private fun top(radius: BorderRadiusConfig, direction: LayoutDirection): Pair<Float, Float> {
        val corners = RoundedBox.borderBox(Size(120f, 40f), radius, Density(1f), direction).corners
        return corners.topLeft.x to corners.topRight.x
    }

    @Test
    fun `a physical corner stays on its side`() {
        assertEquals(30f to 0f, top(topLeft, LayoutDirection.Ltr))
        assertEquals(30f to 0f, top(topLeft, LayoutDirection.Rtl))
    }

    @Test
    fun `a flow-relative corner changes sides`() {
        assertEquals(30f to 0f, top(startStart, LayoutDirection.Ltr))
        assertEquals(0f to 30f, top(startStart, LayoutDirection.Rtl))
    }

    @Test
    fun `both sorts on one box read as physical`() {
        val both = radius("""{"type":"BorderTopLeftRadius","data":{"px":30}},{"type":"BorderEndEndRadius","data":{"px":9}}""")
        assertFalse(both.flowRelative)
        assertEquals(30f to 0f, top(both, LayoutDirection.Rtl))
    }

    @Test
    fun `the backdrop patch is cut like the box`() {
        val patch = BackdropClipGeometry.resolve(topLeft, 120f, 40f, { it.value }, isLtr = false)!!
        assertEquals(30f, patch.topLeftX, 0f)
        assertEquals(0f, patch.topRightX, 0f)
    }

    @Test
    fun `the clip shape of physical corners ignores the direction`() {
        assertTrue(BorderRadiusApplier.shapeFor(topLeft) is AbsoluteRoundedCornerShape)
        assertTrue(BorderRadiusApplier.shapeFor(startStart) is RoundedCornerShape)
        // Nothing to swap: the shape every other box always had.
        val even = radius("""{"type":"BorderTopLeftRadius","data":{"px":9}},{"type":"BorderTopRightRadius","data":{"px":9}}""")
        assertTrue(BorderRadiusApplier.shapeFor(even) is RoundedCornerShape)
    }
}
