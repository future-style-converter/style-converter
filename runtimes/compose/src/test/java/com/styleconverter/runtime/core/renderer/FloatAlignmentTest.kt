package com.styleconverter.runtime.core.renderer

// Wave-5 pinning — CSS 2.1 §9.5 float approximation. `float: right` (and
// the logical `inline-end` in the LTR-normalized engine) must shift the box
// to the END of its containing block; web floats PW_Borders_Layout_03's
// 200px green box flush against the right canvas edge while Android left it
// at the left (A-w 0.406 / 55% px, iOS sharing the identical native gap).

import androidx.compose.ui.Alignment
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.FloatSide
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FloatAlignmentTest {

    private fun prop(type: String, json: String) =
        IRProperty(type, Json.parseToJsonElement(json))

    @Test
    fun `float right aligns the box to the end`() {
        val a = FloatSide.alignment(listOf(prop("Float", "\"RIGHT\"")), rtl = false)
        assertEquals(Alignment.TopEnd, a)
    }

    @Test
    fun `float inline-end aligns to the end in LTR`() {
        // css-logical-1 §2.1: inline-end maps to right under LTR.
        val a = FloatSide.alignment(listOf(prop("Float", "\"INLINE_END\"")), rtl = false)
        assertEquals(Alignment.TopEnd, a)
    }

    @Test
    fun `float left and none keep block-start flow`() {
        // Left/inline-start is the block default — no wrapper, no-op.
        assertNull(FloatSide.alignment(listOf(prop("Float", "\"LEFT\"")), rtl = false))
        assertNull(FloatSide.alignment(listOf(prop("Float", "\"NONE\"")), rtl = false))
        assertNull(FloatSide.alignment(emptyList(), rtl = false))
    }

    @Test
    fun `left and right stay physical in a right-to-left block`() {
        // Block flow starts at the right there: a right float is there already.
        assertNull(FloatSide.alignment(listOf(prop("Float", "\"RIGHT\"")), rtl = true))
        assertEquals(Alignment.TopEnd, FloatSide.alignment(listOf(prop("Float", "\"LEFT\"")), rtl = true))
        // The logical ones turn with the block.
        assertEquals(Alignment.TopEnd, FloatSide.alignment(listOf(prop("Float", "\"INLINE_END\"")), rtl = true))
        assertNull(FloatSide.alignment(listOf(prop("Float", "\"INLINE_START\"")), rtl = true))
    }

    // The lines of a mixed-direction paragraph keep Float beside the baked position.
    @Test
    fun `an absolute box does not float`() {
        assertNull(FloatSide.alignment(listOf(prop("Float", "\"RIGHT\""), prop("Position", "\"ABSOLUTE\"")), rtl = false))
        assertEquals(Alignment.TopEnd, FloatSide.alignment(listOf(prop("Float", "\"RIGHT\""), prop("Position", "\"RELATIVE\"")), rtl = false))
    }
}
