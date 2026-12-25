package app.parsing.css.properties.longhands.typography

// Wave 56, lane L8 U2: css-text-4 §5.4 lets each of the three positions be `auto`. The values
// below are the author values of WPT css-text/hyphens/hyphenate-limit-chars-001; a first token
// `auto` made the parser hand back Raw, which no runtime reads.

import app.irmodels.IRPropertySerializer
import app.irmodels.properties.typography.HyphenateLimitCharsProperty
import app.irmodels.properties.typography.HyphenateLimitCharsValue
import app.irmodels.properties.typography.HyphenateLimitCharsValue.Values
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class HyphenateLimitCharsPropertyParserTest {

    private fun value(css: String): HyphenateLimitCharsValue =
        (HyphenateLimitCharsPropertyParser.parse(css) as HyphenateLimitCharsProperty).value

    @Test
    fun `auto in the first position keeps the two integers behind it`() {
        assertEquals(Values(null, 2, 2), value("auto 2 2"))
        assertEquals(Values(null, 5, 2), value("auto 5 2"))
        assertEquals(Values(null, 2, 4), value("auto 2 4"))
        assertEquals(Values(null, 3, 4), value("AUTO 3 4")) // keywords are case-insensitive
    }

    @Test
    fun `an auto position is left out of the wire`() {
        // The web extractor prints `auto` for a missing key, so the round trip is exact.
        val json = Json.encodeToString(IRPropertySerializer, HyphenateLimitCharsPropertyParser.parse("auto 3 2"))
        assertEquals("""{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":3,"charsAfter":2}}""", json)
    }

    @Test
    fun `values that never had a leading auto are unchanged`() {
        assertEquals(HyphenateLimitCharsValue.Auto, value("auto"))
        assertEquals(Values(8, null, null), value("8"))
        assertEquals(Values(6, 2, 3), value("6 2 3"))
        assertEquals(Values(6, null, 3), value("6 auto 3"))
    }

    @Test
    fun `tokens outside the grammar keep the author's text`() {
        assertEquals(HyphenateLimitCharsValue.Raw("6 foo"), value("6 foo"))
        assertEquals(HyphenateLimitCharsValue.Raw("1 2 3 4"), value("1 2 3 4"))
    }
}
