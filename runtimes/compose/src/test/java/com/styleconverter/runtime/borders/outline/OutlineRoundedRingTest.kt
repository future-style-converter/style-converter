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
    fun `a dashed ring has Chrome's dashes, fitted to the closed line`() {
        // outline: 4px dashed; border-radius: 8px on a 200x60 box: 12 px dashes with 8 px gaps before.
        val length = 2 * (184f + 44f) + 2 * Math.PI.toFloat() * 10f
        val (dash, gap) = OutlineRoundedRing.rhythm(OutlineStyle.DASHED, length, 4f, 1f).toList()
        assertEquals(8f, dash, 0f)
        assertEquals(4f, gap, 0.2f)
        // Whole periods, so no broken dash at the seam.
        val periods = length / (dash + gap)
        assertEquals(Math.round(periods).toFloat(), periods, 0.001f)
        // The threshold is one of CSS px: 4 device px at density 2 are 2 CSS px (3w dashes).
        assertEquals(12f, OutlineRoundedRing.rhythm(OutlineStyle.DASHED, length, 4f, 0.5f)[0], 0f)
        assertEquals(listOf(4f, 4f), OutlineRoundedRing.rhythm(OutlineStyle.DOTTED, length, 4f, 1f).toList())
    }

    @Test
    fun `the shaded styles keep the square painter`() {
        assertTrue(OutlineRoundedRing.paints(OutlineStyle.SOLID))
        assertFalse(OutlineRoundedRing.paints(OutlineStyle.RIDGE))
    }

    @Test
    fun `the ring turns its flow-relative corners in a right-to-left box`() {
        val radii = Array(4) { CornerRadius(it + 1f) }
        assertEquals(listOf(1f, 2f, 3f, 4f), OutlineRoundedRing.physical(radii, startIsLeft = true).map { it.x })
        assertEquals(listOf(2f, 1f, 4f, 3f), OutlineRoundedRing.physical(radii, startIsLeft = false).map { it.x })
    }
}
