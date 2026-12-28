package com.styleconverter.runtime.page

// Wave 60, round 6: form controls with letters and sizes of the page, and the line they stand in.
// Documents are rows of PageRowsSix; every test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.layout.RootControlLine
import com.styleconverter.runtime.widgets.CheckSize
import com.styleconverter.runtime.widgets.SelectArrow
import com.styleconverter.runtime.widgets.UAWidgetsGeometry.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlBoxesTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun boxes(doc: String) = all(PageExcerpts.root(doc))
    private fun word(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** `select { font: inherit }` and `width: 100%`: a box with the page's letters or the author's width, and the arrow. */
    @Test fun aDropDownTakesLettersAndWidth() {
        for (doc in listOf(PageRowsSix.selectInherits, PageRowsSix.selectWide)) {
            val select = boxes(doc).single { SelectArrow.isMarked(it) }
            assertTrue(select._text!!.endsWith("choice"))
        }
        // As wide as its widest option, not as the one it shows.
        val wide = PageExcerpts.root(PageExcerpts.menu)
        assertTrue((wide.properties.last { it.type == "RuntimeSelectArrow" }.data as kotlinx.serialization.json.JsonArray).size > 1)
        // Inherited letters are left to the ordinary inheritance.
        val inherits = boxes(PageRowsSix.selectInherits).single { SelectArrow.isMarked(it) }
        assertTrue(inherits.properties.none { it.type == "FontFamily" || it.type == "FontSize" || it.type == "Color" })
    }

    /** Fields reset the line of the page (`font: -webkit-small-control`), and their text stays the baseline. */
    @Test fun aFieldHasItsOwnLine() {
        val form = boxes(PageRowsSix.form).first { it.children?.size == 4 }
        val field = form.children!![0]
        assertEquals("normal", (field.properties.last { it.type == "LineHeight" }.data as kotlinx.serialization.json.JsonObject)["original"]
            .let { (it as kotlinx.serialization.json.JsonPrimitive).content })
        assertFalse(BoxLine.standsOnEdge(field))
        // Field, check box, button and drop-down are one line, each control with its own part below the baseline.
        assertEquals(listOf(listOf(0, 1, 2, 3)), BoxLine.groups(form.children!!)!!.map { it.indices })
        assertEquals(listOf(null, 0f, 6f, 5f), form.children!!.map { BoxLine.control(it)?.below })
        assertEquals(4f, BoxLine.control(form.children!![1])!!.start)
    }

    /** `rows` lines of `line-height: 16px`, whatever the value; a text area stands on its lower edge (CSS 2.1 §10.8.1). */
    @Test fun aTextAreaKeepsItsRows() {
        val area = boxes(PageRowsSix.textarea).single { it._text?.startsWith("The quick") == true }
        assertEquals(32.0, PageExcerpts.px(area, "Height"))
        assertTrue(BoxLine.standsOnEdge(area))
    }

    /** `<button>` and `<textarea cols=16>` between the blocks of the body: one line with the body's letters. */
    @Test fun controlsOfTheBodyShareALine() {
        val roots = RootControlLine.rewrite(SlotComposer.compose(IRDocumentDecoder.decode(PageRowsSix.rootControls)))
        assertEquals(listOf("Alone", "Alone too"), roots.last().children!!.map { it._text?.trim() })
        assertEquals(15.0, PageExcerpts.px(roots.last(), "FontSize"))
        // Boxes without a native control keep the canvas's rows (css-position/position-absolute-semi-replaced-stretch-input).
        val boxes = roots.last().children!!.map { it.copy(_tag = "div", attrs = null, properties = it.properties.filter { p -> p.type != "Display" } +
            com.styleconverter.runtime.core.ir.IRProperty("Display", kotlinx.serialization.json.JsonPrimitive("INLINE_BLOCK"))) }
        assertEquals(boxes, RootControlLine.rewrite(boxes))
    }

    /** `width: 30px; height: 30px` on a check box and a radio button. */
    @Test fun aLargeCheckBox() {
        val inputs = boxes(PageRowsSix.largeChecks).filter { it._tag == "input" }
        assertEquals(listOf(30f / 13, 30f / 13), listOf(CheckSize.scale(Kind.CHECKBOX, inputs[0].properties), CheckSize.scale(Kind.RADIO, inputs[1].properties)))
        assertNull(CheckSize.scale(Kind.CHECKBOX, emptyList()))
    }
}
