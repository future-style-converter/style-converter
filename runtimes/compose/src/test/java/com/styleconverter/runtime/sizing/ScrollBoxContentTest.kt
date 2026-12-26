package com.styleconverter.runtime.sizing

// Wave 58 (lane L24, U9) — `overflow` never shortens a child (css-overflow-3 §2.2).

import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.word
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollBoxContentTest {

    @Test
    fun `backdrop-filter-edge-behavior keeps its 202px box in the 250px scroller`() {
        val box = CorpusTree.parents("filter-effects", "backdrop-filter-edge-behavior") { it.word("OverflowY") == "SCROLL" }.single()
        assertTrue(ScrollBoxContent.applies(box.properties, box, insideMulticol = false))
        assertFalse("columns cut it", ScrollBoxContent.applies(box.properties, box, insideMulticol = true))
        // 100 + 202 + 100 fits in 402.
        val high = box.properties.map {
            if (it.type == "Height") IRProperty("Height", Json.parseToJsonElement("""{"type":"length","px":402}""")) else it }
        assertFalse(ScrollBoxContent.applies(high, box, insideMulticol = false))
        // A percentage would lose its base.
        val percent = box.copy(children = box.children!!.map { c -> c.copy(properties = c.properties +
            IRProperty("MinHeight", Json.parseToJsonElement("""{"type":"percentage","value":50}"""))) })
        assertFalse(ScrollBoxContent.applies(percent.properties, percent, insideMulticol = false))
    }

    /** Seen failing without the margins in the sum: the 100px box was measured at 0px. */
    @Test
    fun `anchor-scroll-chained-fallback keeps the box between its two 250px margins`() {
        val box = CorpusTree.parents("css-anchor-position", "anchor-scroll-chained-fallback") { it.word("OverflowY") == "SCROLL" }.single()
        assertTrue(ScrollBoxContent.applies(box.properties, box, insideMulticol = false))
    }

    @Test
    fun `overflow clip makes no scroll container`() {
        for (box in CorpusTree.parents("css-overflow", "clip-002"))
            assertFalse(box.id, ScrollBoxContent.applies(box.properties, box, insideMulticol = false))
    }
}
