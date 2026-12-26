package com.styleconverter.runtime.effects.shadow

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import com.styleconverter.runtime.borders.radius.BoxCorners
import com.styleconverter.runtime.borders.radius.RoundedBox
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Wave 58 lane L28 (A15.4) - the corners of a shadow with spread (css-backgrounds-3 §6.1.1).
 * Fails with `radius + by` in RoundedBox.grown. Swift twin (which also draws the document):
 * ShadowSpreadCornerTests.
 */
class ShadowSpreadCornerTest {

    private val box = Rect(0f, 0f, 100f, 100f)

    private fun spread(r: Float, by: Float, box: Rect = this.box) = RoundedBox.spread(CornerRadius(r, r), by, box)

    @Test
    fun `a sharp corner stays sharp - fractional-box-with-shadow-new`() {
        // Its box is 100.125 x 50.875 without a radius, its shadow spreads 7px.
        assertEquals(CornerRadius.Zero, spread(0f, 7f, Rect(0f, 0f, 100.125f, 50.875f)))
    }

    @Test
    fun `a round corner grows as Chrome 155 draws it`() {
        assertEquals(CornerRadius(27f, 27f), spread(20f, 7f))
        // The arcs of a side meet: a circle casts a circle.
        assertEquals(CornerRadius(110f, 110f), spread(50f, 60f))
        // 5 + 20 * (1 - 0.75^3 * (1 - 0.1^3)): between 5 and 25, no jump from square to round.
        assertEquals(16.57f, spread(5f, 20f).x, 0.01f)
    }

    @Test
    fun `negative spread takes the radius down with it`() {
        assertEquals(CornerRadius(20f, 20f), spread(30f, -10f))
        assertEquals(CornerRadius.Zero, spread(5f, -10f))
    }

    /** Fails with the older `(radius - spread).coerceAtLeast(0f)`, which gave 7 and 25. */
    @Test
    fun `the hole of an inset shadow grows by the same rule`() {
        fun hole(radius: Float, spread: Float): Float {
            val c = CornerRadius(radius)
            return ShadowGeometry.insetHole(RoundedBox(box, BoxCorners(c, c, c, c)), spread).corners.topLeft.x
        }
        assertEquals(0f, hole(0f, -7f), 0f)
        assertEquals(16.57f, hole(5f, -20f), 0.01f)
        assertEquals(10f, hole(30f, 20f), 0f)
    }

    /** Wave 59 (L9): the four corners reach the hole one by one, and a spread that eats the box leaves no hole. */
    @Test
    fun `the hole keeps the corners of the padding box`() {
        val padding = RoundedBox(box, BoxCorners(topLeft = CornerRadius(20f), bottomRight = CornerRadius(30f, 10f)))
        val hole = ShadowGeometry.insetHole(padding, 5f)
        assertEquals(BoxCorners(topLeft = CornerRadius(15f), bottomRight = CornerRadius(25f, 5f)), hole.corners)
        assertEquals(box.deflate(5f), hole.rect)
        assertEquals(0f, ShadowGeometry.insetHole(padding, 500f).rect.width, 0f)
    }
}
