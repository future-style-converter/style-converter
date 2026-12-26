package com.styleconverter.runtime.columns

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Wave 58 lane L28 (A6.7) - a gap rule with a 3D style has two half bands, and `inset` paints
 * as `ridge`, `outset` as `groove` (css-gaps-1). Fails when a style maps to one flat band.
 * The rule is that of css-gaps/flex/flex-gap-decorations-017 (`inset`) and -018 (`outset`),
 * 20px of red at y 50 of the content box; their reference pictures hold rgb(255,0,0) and
 * rgb(171,0,0). Swift twin (drawn from the documents): GapDecoration3DStyleTests.
 */
class GapDecoration3DStyleTest {

    private val rule = GapRect(0f, 50f, 50f, 70f)
    private val upper = GapRect(0f, 50f, 50f, 60f)
    private val lower = GapRect(0f, 60f, 50f, 70f)
    private val light = Color(255, 0, 0)
    private val dark = Color(171, 0, 0)

    private fun bands(style: ColumnRuleStyle, r: GapRect = rule, vertical: Boolean = false) =
        GapDecorationPainter.carvedBands(r, Color.Red, vertical, if (vertical) r.right - r.left else r.bottom - r.top, style)

    @Test
    fun `inset is a ridge and outset a groove`() {
        assertEquals(listOf(upper to light, lower to dark), bands(ColumnRuleStyle.INSET))
        assertEquals(listOf(upper to light, lower to dark), bands(ColumnRuleStyle.RIDGE))
        assertEquals(listOf(upper to dark, lower to light), bands(ColumnRuleStyle.OUTSET))
        assertEquals(listOf(upper to dark, lower to light), bands(ColumnRuleStyle.GROOVE))
    }

    @Test
    fun `a column rule splits left and right and the odd pixel is in the first half`() {
        assertEquals(
            listOf(GapRect(10f, 0f, 13f, 40f) to dark, GapRect(13f, 0f, 15f, 40f) to light),
            bands(ColumnRuleStyle.GROOVE, GapRect(10f, 0f, 15f, 40f), vertical = true))
    }

    @Test
    fun `one pixel is one flat band`() {
        val hairline = GapRect(0f, 50f, 50f, 51f)
        assertEquals(listOf(hairline to Color.Red), bands(ColumnRuleStyle.INSET, hairline))
    }
}
