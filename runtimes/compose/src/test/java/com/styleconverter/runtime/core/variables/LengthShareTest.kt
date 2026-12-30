package com.styleconverter.runtime.core.variables

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 61: a share and a length together (css-values-4 §10.9). Twin: LengthShareTests.swift, same table. */
class LengthShareTest {

    @Test
    fun `pixels where the basis is known`() {
        val table = listOf(
            Triple("calc(50% - 8px)", 200f, 92f), Triple("min(5ch, 30%)", 200f, null), Triple("min(40px, 30%)", 200f, 40f),
            Triple("min(80px, 30%)", 200f, 60f), Triple("max(1rem, 20%)", 50f, 16f), Triple("clamp(16px, 40%, 48px)", 100f, 40f),
            Triple("clamp(16px, 40%, 48px)", 1000f, 48f), Triple("calc(min(50%, 40px) * 2 + 1px)", 60f, 61f),
            Triple("CALC(100%\r\n- 10px)", 30f, 20f), Triple("25%", 80f, 20f), Triple("12px", 80f, 12f), Triple("0", 80f, 0f),
            Triple("calc(sign(-3px) * 10px)", 0f, -10f), Triple("round(up, 33%, 5px)", 100f, 35f), Triple("calc(100% / 3)", 90f, 30f),
            // Not readable: no basis for the unit, no length, no CSS, no end.
            Triple("calc(1em + 5%)", 10f, null), Triple("calc(1vw + 5%)", 10f, null), Triple("7", 10f, null), Triple("calc(2 * 3)", 10f, null),
            Triple("auto", 10f, null), Triple("", 10f, null), Triple("calc(1e400px + 5%)", 10f, 8190f), Triple("calc(1e308px * -10)", 10f, -8190f),
            Triple("calc(5% / 0)", 10f, null), Triple("50%", Float.POSITIVE_INFINITY, null), Triple("50%", Float.NaN, null))
        for ((text, basis, wanted) in table) {
            val found = LengthShare.px(text, basis)
            if (wanted == null) assertNull("$text of $basis", found) else assertEquals("$text of $basis", wanted, found ?: Float.NaN, 0.0001f)
        }
        assertEquals(40f, LengthShare.px("calc(10vw + 1dvh + 5%)", 100f, LengthShare.Page(300f, 500f)) ?: 0f, 0.0001f)
    }

    @Test
    fun `a share and pixels apart`() {
        val table = listOf(
            Triple("calc(100% - 28px)", 1f, -28f), Triple("calc((50% + 10px) / 2)", 0.25f, 5f), Triple("30%", 0.3f, 0f),
            Triple("12px", 0f, 12f), Triple("calc(5% + min(10px, 1rem))", 0.05f, 10f))
        for ((text, share, px) in table) {
            val found = LengthShare.split(text)
            assertEquals(text, share, found?.share ?: Float.NaN, 0.0001f)
            assertEquals(text, px, found?.px ?: Float.NaN, 0.001f)
        }
        // A bound that no usual box reaches is one all the same, and so is a step.
        for (text in listOf("min(50%, 40px)", "min(50%, 2000px)", "max(0.2px, 10%)", "clamp(1px, 50%, 9999px)", "round(100%, 1px)", "calc(1em + 5%)"))
            assertFalse(text, LengthShare.isLinear(text))
    }
}
