package com.styleconverter.runtime.columns

import androidx.compose.ui.unit.Constraints
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 60, round 5: a strip of lines higher than its box stood half its excess too high. */
class MulticolStripHeightTest {
    @Test fun theStripIsNoHigherThanTheBoxAllows() {
        // The k4-grid row "multicol 3 text with rule": 84px of lines in a row of 71.
        assertEquals(71, MulticolLinesDownPlacement.height(84, Constraints(maxWidth = 342, maxHeight = 71)))
        assertEquals(84, MulticolLinesDownPlacement.height(84, Constraints(maxWidth = 342)))
    }
}
