package app.parsing.css.properties.longhands.layout.flexbox

import app.irmodels.properties.layout.flexbox.DisplayProperty
import app.irmodels.properties.layout.flexbox.DisplayProperty.DisplayValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * wave-56 lane L13 (U4) — the two-keyword list item (css-display-3 §2.4).
 * css-display/display-flow-root-list-item-001 declares `flow-root list-item`;
 * the parser returned null, so the declaration shipped as an `_unmapped`
 * Generic and every renderer dropped it (web f 0.8003).
 */
class DisplayPropertyParserTest {

    private fun parse(css: String): DisplayValue? = (DisplayPropertyParser.parse(css) as DisplayProperty?)?.value

    @Test
    fun `flow-root list-item is one value in either keyword order`() {
        for (css in listOf("flow-root list-item", "list-item flow-root", "block flow-root list-item", " Flow-Root List-Item "))
            assertEquals(DisplayValue.FLOW_ROOT_LIST_ITEM, parse(css), css)
    }

    @Test
    fun `its single-keyword halves are unchanged and the inline forms stay unmapped`() {
        assertEquals(DisplayValue.FLOW_ROOT, parse("flow-root"))
        assertEquals(DisplayValue.LIST_ITEM, parse("list-item"))
        // css-pseudo/first-letter-exclude-inline-* declare these; no runtime models an inline list item.
        assertNull(parse("inline list-item"))
        assertNull(parse("inline flow-root list-item"))
    }
}
