package com.styleconverter.runtime.page

// Wave 60 (lane android), U9: columns of boxes that may not be cut.

import com.styleconverter.runtime.columns.MulticolWholeBoxes
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageColumnsTest {

    /** The seven cards of portfolio-masonry (heights with their 10px margin): four, then three. */
    @Test fun cardsKeepTheirOrder() {
        val slots = MulticolWholeBoxes.distribute(listOf(267, 157, 112, 228, 157, 267, 220), 2)
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1), slots.map { it.columnIndex })
        assertEquals(listOf(0, 267, 424, 536, 0, 157, 424), slots.map { it.yOffsetPx })
    }

    @Test fun onlyWhenEveryBoxRefusesACut() {
        fun box(word: String?) = IRComponent(id = "a", name = "a", _text = "x",
            properties = listOfNotNull(word?.let { IRProperty("BreakInside", Json.parseToJsonElement("\"$it\"")) }))
        assertTrue(MulticolWholeBoxes.holds(listOf(box("AVOID"), box("AVOID_COLUMN"))))
        assertFalse(MulticolWholeBoxes.holds(listOf(box("AVOID"), box(null))))
        assertFalse(MulticolWholeBoxes.holds(listOf(box("AVOID"))))
    }
}
