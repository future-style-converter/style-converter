package com.styleconverter.runtime.spacing

// Wave 58 (lane L24, U4) — a height and an aspect ratio give a width, so auto
// margins centre the box (css-sizing-4 §4.2, CSS 2.1 §10.3.3).

import androidx.compose.ui.Alignment
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.has
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoMarginRatioWidthTest {

    private val box = { CorpusTree.of("css-sizing", "aspect-ratio__auto-margins-001").first { it.has("AspectRatio") } }

    @Test
    fun `auto-margins-001 centres its square`() {
        assertEquals(Alignment.TopCenter, ComponentRenderer.autoMarginAlignment(box().properties))
    }

    @Test
    fun `a ratio without a height gives no width`() {
        // The box then fills its parent and there is nothing to centre.
        assertNull(ComponentRenderer.autoMarginAlignment(box().properties.filter { it.type != "Height" }))
    }
}
