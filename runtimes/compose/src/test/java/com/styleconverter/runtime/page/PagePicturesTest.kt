package com.styleconverter.runtime.page

// Wave 60 (lane android), U6: pictures and percentages of the container.

import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.sizing.ContainerShare
import com.styleconverter.runtime.sizing.SizingConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PagePicturesTest {

    private val page = SizingConfig(wptCaptureMode = true, marginX = 20f)
    private fun percent(v: Double) = LengthValue.Relative(v, LengthUnit.PERCENT, pxFallback = null)

    /** `img { width: 480px; max-width: 100% }` ran out of the column. */
    @Test fun percentMaximumOfAPxWidth() {
        assertEquals(1f, ContainerShare.maximum(LengthValue.Exact(480.0), percent(100.0), page))
        assertNull(ContainerShare.maximum(LengthValue.Exact(480.0), LengthValue.Exact(300.0), page))
        assertNull(ContainerShare.maximum(percent(50.0), percent(100.0), page))
        // Fixtures keep the old answer.
        assertNull(ContainerShare.maximum(LengthValue.Exact(480.0), percent(100.0), page.copy(wptCaptureMode = false)))
    }

    /** A percentage counts from the container, not from what the box's own margins leave of it. */
    @Test fun ownMarginsDoNotShrinkAPercentage() {
        assertEquals(10f, ContainerShare.marginBand(percent(50.0), page), 0.001f)
        assertEquals(0f, ContainerShare.marginBand(LengthValue.Exact(50.0), page), 0.001f)
    }
}
