package app.parsing.css.properties.primitiveParsers

import app.irmodels.IRLength
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** css-values-4 §10: which math function is a length, which one holds a percentage, and what is none. */
class MathFunctionTypeTest {

    @Test fun `functions that give a length`() {
        listOf(
            "calc(1em + 2px)", "CALC(1EM + 2PX)", "calc( (1em + 2px) * 2 )", "calc(2 * 1em)", "calc(1em / 2)", "calc(-1 * 3px)",
            "min(2em, 40px)", "max(1rem, 10px, 1vw)", "clamp(1px, 2em, 900px)", "clamp(none, 2em, 900px)", "round(up, 13px, 5px)",
            "round(13px, 5px)", "mod(18px, 5px)", "rem(18px, 5px)", "abs(-10px)", "hypot(3px, 4px)", "calc(1px * sin(90deg))",
            "calc(10px * sign(-2em))", "calc(1px * pi)", "calc(1px * infinity)", "calc(10px * (4em / 2px))", "calc(min(1em, 3px) + 1lh)",
            "calc(calc(1em) + 2px)", "calc(1e2px + 0px)", "-webkit-calc(1em + 2px)",
            "calc(1rcap + 1rex)", "calc(1rch + 1ric)", "calc(1em /* gap */ + 2px)", "calc(1em + anchor-size(width))", "calc(1px * round(1.5))",
        ).forEach { assertEquals(it, LengthParser.parse(it)?.expression, it) }
    }

    @Test fun `functions that give something else, or nothing`() {
        listOf(
            "calc(2)", "calc(1em * 1em)", "calc(1 / 1em)", "calc(90deg)", "calc(1em + 2)", "calc(1em + 1s)", "sign(1em)",
            // §10.1: white space on both sides of + and -
            "calc(1em+2px)", "calc(1em +2px)", "calc(1em+ 2px)",
            "calc(1em/**/+/**/2px)", "round(1.5em)",
            "calc()", "calc(1em", "calc(1em + )", "calc(1xy + 2px)", "min()", "clamp(1px, 2px)", "calc(1em) calc(2px)", "rgb(1, 2, 3)",
        ).forEach { assertNull(LengthParser.parse(it, percentInMath = true), it) }
    }

    @Test fun `a percentage only where the property takes one`() {
        assertNull(LengthParser.parse("calc(100% - 40px)"))
        assertNotNull(LengthParser.parse("calc(100% - 40px)", percentInMath = true))
    }

    @Test fun `a var() inside is a value for the runtimes`() =
        assertEquals("calc(var(--Gap) * 2)", LengthParser.parse("calc(var(--Gap) * 2)")?.expression)

    @Test fun `the wire form, both ways`() {
        val json = Json.encodeToString(IRLength.serializer(), LengthParser.parse("calc(1em + 2px)")!!)
        assertEquals("""{"expr":"calc(1em + 2px)"}""", json)
        assertEquals("calc(1em + 2px)", Json.decodeFromString(IRLength.serializer(), json).expression)
    }

    @Test fun `splitting and lower-casing leave a function whole`() {
        assertEquals(listOf("calc(1em + 30px)", "3em"), "calc(1em + 30px) 3em".splitAtBlanks())
        assertEquals(listOf("calc(10px / 2)", "3px"), "calc(10px / 2) / 3px".splitAtSlashes())
        assertEquals(listOf("min(1em, 2px)", "", "x"), "min(1em, 2px),, x".splitAtCommas())
        assertEquals("solid calc(1EM + var(--Gap)) red", "SOLID calc(1EM + var(--Gap)) RED".lowercaseKeepingMath())
    }
}
