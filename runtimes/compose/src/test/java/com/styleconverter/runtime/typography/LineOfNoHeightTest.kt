package com.styleconverter.runtime.typography

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 60, round 5: the letters of a line under `line-height: 0` are drawn (CSS 2.1 §10.8.1). */
class LineOfNoHeightTest {
    @Test fun aLineOfNoHeightKeepsAHeightForCompose() {
        val drawn = LineHeightNormal.drawn(0.sp, composed = true)
        assertTrue(drawn.value > 0f && Math.round(drawn.value * 40) == 0)
        assertEquals(0.sp, LineHeightNormal.drawn(0.sp, composed = false))
        assertEquals(TextUnit.Unspecified, LineHeightNormal.drawn(TextUnit.Unspecified, composed = true))
    }
}
