package com.styleconverter.runtime.layout.flexbox

// Wave 58, lane L25, U2: which items of a row meet on their first lines.
// The documents are the per-test IR of the WPT pages named in the tests,
// without the declarations that play no part.

import androidx.compose.ui.layout.AlignmentLine
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer.AlignSelf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlexBaselineItemTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private val flex = p("Display", "\"FLEX\"")
    private val baseline = p("AlignItems", "\"BASELINE\"")

    @Test
    fun `css-multicol baseline-004 aligns both items by their first lines`() {
        assertTrue(FlexBaselineItem.aligns(listOf(flex, baseline), AlignSelf.AUTO, isOutOfFlow = false))
        // Its own align-self wins, and an absolute box is no item (§4.1).
        assertFalse(FlexBaselineItem.aligns(listOf(flex, baseline), AlignSelf.FLEX_START, isOutOfFlow = false))
        assertFalse(FlexBaselineItem.aligns(listOf(flex, baseline), AlignSelf.AUTO, isOutOfFlow = true))
        assertFalse(FlexBaselineItem.aligns(listOf(flex), AlignSelf.AUTO, isOutOfFlow = false))
        assertTrue(FlexBaselineItem.aligns(listOf(flex), AlignSelf.BASELINE, isOutOfFlow = false))
    }

    @Test
    fun `a box without a line takes its bottom edge`() {
        assertEquals(51, FlexBaselineItem.baselineOf(51, 60))
        assertEquals(60, FlexBaselineItem.baselineOf(AlignmentLine.Unspecified, 60))
    }
}
