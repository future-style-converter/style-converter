package com.styleconverter.runtime.page

// Wave 60, round 4 (lane android), unit 1: what hung or crashed the app, and boxes on the wrong side.
// Every document is one of StressRows; each test was seen failing without its rule.

import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.renderer.ComputedLengths
import com.styleconverter.runtime.layout.KnownWidth
import com.styleconverter.runtime.layout.flexbox.FlexAutoMargins
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.layout.grid.GridRenderer
import com.styleconverter.runtime.layout.position.AbsoluteMount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageStressTest {

    private fun specs(doc: String) = PageExcerpts.root(doc).children!!.map {
        GridRenderer.resolvePlacementSpec(ItemPlacementExtractor.extract(it.properties).grid, 2, 0, emptyMap()) }

    /** css-grid-1 §8.5 step 3: `grid-column: 2 / span 2` in two columns makes a third one. */
    @Test(timeout = 5000) fun aSpanPastTheEndAddsAColumn() {
        val asked = specs(StressRows.spanPastTheEnd)
        assertEquals(3, GridRenderer.columnsFor(asked, 2))
        val wide = GridRenderer.placeItems(asked, 3)[1]
        assertEquals(listOf(0, 1, 2), listOf(wide.row, wide.col, wide.colSpan))
    }

    /** Where no column can be added the item ends at the last one, and the search for a free row ends too. */
    @Test(timeout = 5000) fun aSpanPastTheEndFindsARow() {
        assertEquals(3, GridRenderer.placeItems(specs(StressRows.spanPastTheEnd), 2).size)
    }

    /** `calc(100% - 500px)` in 342px is 0 and not negative: Constraints refuses a negative width. */
    @Test fun aShareIsNeverLessThanNothing() {
        val item = FlexFlowItem.of(PageExcerpts.root(StressRows.shareLessThanNothing), true, FlexFlowItem.Align.STRETCH)
        assertEquals(0f, item.basis!!.used(342f)!!, 0f)
    }

    /** CSS 2.1 §10.4: `max-width: 100%` of an absolute picture counts from its containing block. */
    @Test fun aHugePictureKnowsItsLimit() {
        val picture = PageExcerpts.root(StressRows.hugePicture)
        val placed = picture.copy(properties = picture.properties + com.styleconverter.runtime.core.ir.IRProperty(
            "Position", kotlinx.serialization.json.JsonPrimitive("ABSOLUTE")))
        assertTrue(AbsoluteMount.of(placed, first = true)!!.shareOfMost)
    }

    /** CSS 2.1 §17.5.2, §10.3.3: a table without a width in a <center> stands in the middle. */
    @Test fun aTableWithoutAWidthIsCentred() {
        val table = PageExcerpts.root(StressRows.tableInCentre).children!!.single()
        assertEquals(0.5f, KnownWidth.tableSide(table, table.properties, composed = true, isItem = false)!!, 0f)
    }

    /** css-flexbox-1 §8.1 in a right-to-left line: `margin-left: auto` keeps the item at the right, its start. */
    @Test fun autoMarginsOfARightToLeftLine() {
        val left = PageExcerpts.root(StressRows.rtlLeftAuto).children!!.first()
        assertEquals(FlexAutoMargins.Ends(start = false, end = true), FlexAutoMargins.ends(left, horizontal = true, rtl = true))
        val start = PageExcerpts.root(StressRows.rtlStartAuto).children!!.first()
        assertEquals(FlexAutoMargins.Ends(start = true, end = false), FlexAutoMargins.ends(start, horizontal = true, rtl = true))
    }

    /** css-logical-1 §4.2: the inline start of a right-to-left box is its right side, so the box goes left. */
    @Test fun aCutBlockGoesToTheOtherSide() {
        val box = PageExcerpts.root(StressRows.rtlMaxStartAuto)
        assertEquals(0f, KnownWidth.autoSide(box.properties, rtl = true), 0f)
        assertEquals(1f, KnownWidth.autoSide(box.properties, rtl = false), 0f)
    }

    /** `50cqw` in a container of 200px is 100px. */
    @Test fun containerUnits() {
        val inner = ComputedLengths.resolved(PageExcerpts.root(StressRows.containerUnits)).children!!.first()
        assertEquals(100.0, PageExcerpts.px(inner, "Width")!!, 0.0)
    }
}
