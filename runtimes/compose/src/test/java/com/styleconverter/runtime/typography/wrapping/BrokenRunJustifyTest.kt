package com.styleconverter.runtime.typography.wrapping

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Wave 58 (lane L15, U5) — `text-align: justify` for a run that carries its own breaks.
 * The clamped line is the third box of css-overflow/line-clamp/block-ellipsis-032:
 * 23 characters and the marker in a 29ch box, three spaces.
 */
class BrokenRunJustifyTest {

    private val mono: (String) -> Float = { it.length * 10f }
    private val clamped = "This text is justified…"

    @Test
    fun `the clamped line reaches the right edge`() {
        val growth = BrokenRunJustify.spaceGrowth(listOf(clamped), 290f, clamped = true, mono)
        assertEquals(listOf(20f), growth)
        val spans = BrokenRunJustify.apply(AnnotatedString(clamped), growth) { it }.spanStyles
        assertEquals(listOf(4, 9, 12), spans.map { it.start })
        assertEquals(listOf(20f, 20f, 20f), spans.map { it.item.letterSpacing.value })
    }

    @Test
    fun `the last line of the block stays short`() {
        val text = AnnotatedString("one two\nthree\nsix seven")
        val growth = BrokenRunJustify.spaceGrowth(text.text.split('\n'), 100f, clamped = false, mono)
        // `three` has no space to widen; the last line is start-aligned.
        assertEquals(listOf(30f, 0f, 0f), growth)
        assertEquals(listOf(3), BrokenRunJustify.apply(text, growth) { it }.spanStyles.map { it.start })
        // An overflowing line does not shrink, and nothing to widen is the same text.
        assertEquals(listOf(0f, 0f), BrokenRunJustify.spaceGrowth(listOf("aaa bbb", "c"), 50f, false, mono))
        assertSame(text, BrokenRunJustify.apply(text, listOf(0f, 0f, 0f)) { it })
    }
}
