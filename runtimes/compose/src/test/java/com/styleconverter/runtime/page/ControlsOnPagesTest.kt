package com.styleconverter.runtime.page

// Wave 60, round 5: fields, drop-downs and buttons of ordinary pages. Every document is one of Check4Rows;
// each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.widgets.FieldLetters
import com.styleconverter.runtime.widgets.StyledControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ControlsOnPagesTest {

    private fun controls(doc: String): List<IRComponent> = PageExcerpts.root(doc).children!!
    private fun px(c: IRComponent, type: String) = PageExcerpts.px(c, type)

    /** HTML §15.5.4: `size` is the number of letters; 20 of them in 13.3333px are the 145px of the browser. */
    @Test fun aFieldIsAsWideAsItsLetters() {
        assertEquals(145.0, FieldLetters.width(20, 13.3333), 0.0)
        val (four, ten) = controls(Check4Rows.fieldSizes)
        assertEquals(FieldLetters.width(4, 13.3333), px(four, "Width")!!, 0.0)
        assertEquals(FieldLetters.width(10, 16.0), px(ten, "Width")!!, 0.0)
    }

    /** A drop-down has the line of its own font whatever `line-height` says, and 1px above and below. */
    @Test fun aDropDownHasItsOwnLine() {
        controls(Check4Rows.dropDowns).forEach { c ->
            assertEquals(17.0, com.styleconverter.runtime.widgets.StyledControl.px(listOf(
                com.styleconverter.runtime.core.ir.IRProperty("L", (c.properties.last { it.type == "LineHeight" }.data
                    as kotlinx.serialization.json.JsonObject)["original"]!!)), "L")!!, 0.0)
            assertEquals(0.0, px(c, "PaddingTop") ?: 0.0, 0.0)
        }
    }

    /** The painted button writes in the browser's letters: one with its own is a box. */
    @Test fun aButtonWithItsOwnLettersIsABox() {
        controls(Check4Rows.writtenButtons).forEach { assertEquals("div", it._tag) }
        assertEquals("Go", controls(Check4Rows.pushInput).last()._text)
    }
}
