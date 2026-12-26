package com.styleconverter.runtime.effects.filter

// Pins the drop-shadow blur conversion used by FilterApplier's rewritten
// shadow path. Context: the old implementation drew a full-size rect at
// (0,0) with Paint.setShadowLayer — which hardware canvases only honour
// for TEXT draws, so `filter: drop-shadow(...)` rendered NO shadow at all
// on Android (filter-functions 016/017 vs web). The new path draws the
// offset silhouette blurred with a BlurMaskFilter whose radius comes from
// dropShadowMaskRadius.

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterDropShadowMathTest {

    @Test
    fun `the third length is the sigma, not a box-shadow radius`() {
        // Chrome draws drop-shadow(0 0 10px) with the very pixels of box-shadow: 0 0 20px (σ = 10).
        // drop-shadow(2px 2px 4px …): σ=4 → BlurMaskFilter radius (σ − 0.5)/0.57735 ≈ 6.062.
        assertEquals(6.062f, FilterApplier.dropShadowMaskRadius(4f), 0.01f)
    }

    @Test
    fun `the second drop-shadow goes around the first`() {
        // drop-shadow(10px 0 0 red) drop-shadow(0 10px 0 blue): the copy at (+10, +10) is the blue shadow of the red
        // one. The first of a modifier chain is the outermost, so the last of the list has to come first.
        val red = FilterFunction.DropShadow(10.dp, 0.dp, 0.dp, Color.Red)
        val blue = FilterFunction.DropShadow(0.dp, 10.dp, 0.dp, Color.Blue)
        assertEquals(listOf(blue, red), FilterApplier.outermostFirst(listOf(red, blue)))
    }

    @Test
    fun `tiny blur stays positive`() {
        // BlurMaskFilter(radius ≤ 0) throws IllegalArgumentException — the
        // conversion must clamp: σ = 0.1 → raw radius below 0 → floor 0.1.
        assertTrue(FilterApplier.dropShadowMaskRadius(1f) > 0f)
        assertTrue(FilterApplier.dropShadowMaskRadius(0.1f) > 0f)
    }
}
