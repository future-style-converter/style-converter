package com.styleconverter.runtime.page

// Wave 60, round 5: pictures as flex items. Every document is one of Check4Rows;
// each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PicturesInRowsTest {

    private fun row(doc: String) = PageExcerpts.root(doc)
    private fun first(doc: String) = row(doc).children!!.first()
    private fun word(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()?.trim('"')

    /** css-flexbox-1 §4.5: a picture shrinks to the width that its height gives it. */
    @Test fun picturesShrinkInTheirRow() {
        val item = FlexFlowItem.of(first(Check4Rows.shrinkingPictures), true, FlexFlowItem.Align.STRETCH, ratio = 640f / 360f)
        assertEquals(120f, item.basis!!.used(342f)!!, 0f)
        assertEquals(1f, item.shrink, 0f)
        assertEquals(53.3f, item.minMain!!.used(342f)!!, 0.1f)
    }

    /** css-flexbox-1 §9.4 step 11: `height: auto` in a row with a height is stretched. */
    @Test fun aPictureWithHeightAutoIsStretched() {
        assertEquals(71.0, PageExcerpts.px(first(Check4Rows.stretchedPictures), "Height")!!, 0.0)
    }

    /** css-sizing-3 §3.3: the frame of a picture is part of the width its line gives it, and so of its height. */
    @Test fun aFramedPictureFillsItsItem() {
        val item = FlexFlowItem.of(first(Check4Rows.framedPictures).children!!.first(), true, FlexFlowItem.Align.STRETCH, ratio = 640f / 360f)
        assertEquals(204f, item.basis!!.used(342f)!!, 0f)
        assertEquals("BORDER_BOX", word(item.component, "BoxSizing"))
        assertEquals(44.0, PageExcerpts.px(item.component, "Height")!!, 0.0)
    }

    /** css-flexbox-1 §7.1.1: `flex: 1` gives a picture without a width its share of the row. */
    @Test fun picturesGrowInTheirRow() {
        val item = FlexFlowItem.of(first(Check4Rows.growingPictures).children!!.first(), true, FlexFlowItem.Align.STRETCH, ratio = 640f / 360f)
        assertEquals(1f, item.grow, 0f)
        assertEquals(0f, item.basis!!.used(342f)!!, 0f)
        assertEquals(0f, item.minMain!!.used(342f)!!, 0f)
    }

    /** css-flexbox-1 §9.3: an item with a basis of its own breaks the line by its least width, not by its widest. */
    @Test fun onlyAnItemWithABasisIsAskedForItsLeastWidth() {
        val item = FlexFlowItem.of(first(Check4Rows.growingPictures).children!!.first(), true, FlexFlowItem.Align.STRETCH)
        assertFalse(item.declaresBasis)
        val text = item.component.copy(_tag = "div", attrs = null)
        assertTrue(FlexFlowItem.of(text, true, FlexFlowItem.Align.STRETCH).declaresBasis)
    }
}
