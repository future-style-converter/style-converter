package com.styleconverter.runtime.borders.outline

// Wave 58, lane L25, U8: the ring around WPT css-masking/clip-path-marginBox-1c
// (50 px box, radius 50 px, outline 200 px) and -1d (radius 10 px).

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.effects.clip.ClipReferenceBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutlineRoundedRingTest {

    private val box = Rect(0f, 0f, 50f, 50f)
    private fun radii(dp: Int): Array<CornerRadius> {
        val r = dp.dp to dp.dp
        return ClipReferenceBox.borderRadii(BorderRadiusConfig(r, r, r, r), box, Density(1f))
    }

    @Test
    fun `marginBox-1c has a round hole, so no square shows in the round box`() {
        // 50 px corners on a 50 px side are scaled to 25 (css-backgrounds-3 §4.5).
        val hole = OutlineRoundedRing.grown(box, radii(50), 0f)
        assertEquals(25f, hole.topLeftCornerRadius.x, 0.01f)
        assertEquals(50f, hole.width, 0.01f)
    }

    @Test
    fun `marginBox-1d grows its curve by the spread rule`() {
        val outer = OutlineRoundedRing.grown(box, radii(10), 200f)
        assertEquals(450f, outer.width, 0.01f)
        // 10 + 200 * (1 + (10/200 - 1)^3)
        assertEquals(38.525f, outer.topLeftCornerRadius.x, 0.01f)
    }

    @Test
    fun `a square corner stays square and an offset inward shrinks the curve`() {
        assertEquals(0f, OutlineRoundedRing.grown(box, radii(0), 8f).topLeftCornerRadius.x, 0f)
        assertEquals(6f, OutlineRoundedRing.grown(box, radii(10), -4f).topLeftCornerRadius.x, 0.01f)
    }

    @Test
    fun `the shaded styles keep the square painter`() {
        assertTrue(OutlineRoundedRing.paints(OutlineStyle.SOLID))
        assertFalse(OutlineRoundedRing.paints(OutlineStyle.RIDGE))
    }
}
