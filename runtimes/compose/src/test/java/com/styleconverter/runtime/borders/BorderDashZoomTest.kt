package com.styleconverter.runtime.borders

import com.styleconverter.runtime.borders.outline.OutlineDashedSides
import com.styleconverter.runtime.borders.sides.BlinkDashRhythm
import com.styleconverter.runtime.borders.sides.BorderSideApplier
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The dash rules of filter-effects/backdrop-filter-clip-radius-zoom (2px dashed
 * borders under `zoom: 5`, rounded) and of dashed outlines.
 */
class BorderDashZoomTest {

    @Test
    fun `a 2px border under zoom 5 is a thick one`() {
        // 10px on the page, so 2w on and w off: 4 and 2 in the box's own space.
        assertEquals(listOf(4f, 2f), BorderSideApplier.dashedIntervals(2f, 5f).toList())
        assertEquals(listOf(6f, 4f), BorderSideApplier.dashedIntervals(2f, 1.2f).toList())
    }

    @Test
    fun `a closed line keeps the dash and fits whole periods`() {
        // Measured on the reference: 1180.8px of 20+10 is 39 periods, gap 10.28.
        val fit = BlinkDashRhythm.closed(1180.8f, 10f)
        assertEquals(20f, fit[0], 0f)
        assertEquals(10.277f, fit[1], 0.001f)
        assertEquals(9.7f, BlinkDashRhythm.closed(891f, 10f)[1], 0.001f)
        // Shorter than one period: nothing to fit.
        assertEquals(listOf(20f, 10f), BlinkDashRhythm.closed(12f, 10f).toList())
    }

    @Test
    fun `an outline's sides span the outer rectangle`() {
        // 5px outline, 2px offset, on a 100 by 40 box: the ring runs 2..7px out.
        val top = OutlineDashedSides.lines(100f, 40f, 5f, 2f)[0]
        assertEquals(-7f, top.first.x, 0f)
        assertEquals(107f, top.second.x, 0f)
        assertEquals(-4.5f, top.first.y, 0f)
    }
}
