package app.parsing.css.properties.primitiveParsers

// Wave 56, lane L8 U1: a CSS <number-token> may carry an exponent (CSS 2.2 §4.1.1,
// css-syntax-3 §4.3.12). The nine widths below are the author values of WPT
// CSS2/css-e-notation-test-2, every one of which means 300px; the length regex rejected all
// of them, so each bar fell back to its automatic width on the three platforms.

import app.irmodels.IRLength.LengthUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LengthParserExponentTest {

    @Test
    fun `the nine e-notation widths of css-e-notation-test-2 are 300px`() {
        listOf(
            "3e2px", "3.0e2px", "30.0e1px", "300.0e0px", "3e+2px", "3E+2px",
            "0.3E+3px", "3000.0E-1px", "30000.000000000000000E-2px"
        ).forEach { v -> assertEquals(300.0, LengthParser.parse(v)?.pixels ?: Double.NaN, 1e-9, v) }
    }

    @Test
    fun `an e that starts a unit is still a unit`() {
        // The exponent needs a digit, so these must not lose their unit to it.
        val cases = mapOf(
            "1em" to (1.0 to LengthUnit.EM), "1ex" to (1.0 to LengthUnit.EX),
            "-.5em" to (-0.5 to LengthUnit.EM), "1e2em" to (100.0 to LengthUnit.EM),
            "2e1ex" to (20.0 to LengthUnit.EX), "5e1%" to (50.0 to LengthUnit.PERCENT)
        )
        for ((text, want) in cases) {
            val got = LengthParser.parse(text)
            assertEquals(want, got?.let { it.originalValue to it.originalUnit }, text)
        }
    }

    @Test
    fun `malformed and overflowing exponents stay unparsed`() {
        // `3e+px` has no exponent digit; `1e999px` is Infinity, which JSON cannot carry.
        listOf("3e+px", "e2px", "3e2", "1e999px").forEach { assertNull(LengthParser.parse(it), it) }
    }
}
