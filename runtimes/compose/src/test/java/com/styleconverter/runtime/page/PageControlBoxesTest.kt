package com.styleconverter.runtime.page

// Wave 60, round 3 (lane android), unit 6: the size and the look of controls.
// Every document is CheckerRows' or the test's own words; each test was seen failing without its rule.

import com.styleconverter.runtime.borders.FieldsetRound
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.widgets.SelectArrow
import com.styleconverter.runtime.widgets.StyledControl
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageControlBoxesTest {

    private fun box(doc: String): IRComponent = PageExcerpts.root(doc).children!!.first()
    private fun data(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data

    /** css-ui-4 §7.2 takes the frame of a drop-down away, not its arrow. */
    @Test fun aStyledSelectKeepsItsArrow() {
        val select = box(CheckerRows.styledSelect)
        assertNotNull(SelectArrow.ink(select.properties))
        assertEquals("First option", select._text)
        assertTrue(PageExcerpts.px(select, "PaddingRight")!! > PageExcerpts.px(select, "PaddingLeft")!!)
    }

    /** HTML §4.10.11: `rows="3"` is three lines high, whatever the text. */
    @Test fun rowsOfATextArea() {
        val area = box(CheckerRows.area)
        assertEquals("a\n\n\u00A0", area._text)
        assertEquals(JsonPrimitive("AUTO"), data(area, "OverflowY"))
    }

    /** `padding: 6px 20px` alone: the native frame with the padding inside; its line is a pixel thinner than the browser's own. */
    @Test fun paddingInsideTheNativeFrame() {
        val button = box(CheckerRows.padded)
        assertEquals("div", button._tag)
        assertEquals(7.0, PageExcerpts.px(button, "PaddingTop")!!, 0.0)
        assertEquals(1.0, PageExcerpts.px(button, "BorderTopWidth")!!, 0.0)
    }

    /** The page's `::placeholder { color: #c00 }`. */
    @Test fun colourOfAPlaceholder() = assertTrue("0.8" in data(box(CheckerRows.redHint), "Color").toString())

    /** The computed style of a native field is on the wire (`2px inset`): it is not the author's. */
    @Test fun theBrowsersOwnFrameIsNative() {
        val field = PageExcerpts.root(CheckerRows.nativeSearch).children!!.last()
        assertEquals(JsonPrimitive("SOLID"), data(field, "BorderTopStyle"))
        assertEquals(1.0, PageExcerpts.px(field, "BorderTopWidth")!!, 0.0)
        // With a ground of the author the frame stays the browser's `inset`.
        val own = StyledControl.resolve(IRComponent(id = "i", name = "i", _tag = "input", properties = listOf(
            IRProperty("BackgroundColor", Json.parseToJsonElement("""{"srgb":{"r":0.9,"g":0.9,"b":1}}""")))))!!
        assertEquals(JsonPrimitive("INSET"), data(own, "BorderTopStyle"))
    }

    /** HTML §15.5: the words of a disabled control are gray. */
    @Test fun aDisabledSelect() = assertTrue("\"a\":0.5" in data(box(CheckerRows.disabledSelect), "Color").toString())

    /** css-sizing-3 §5.2.2: a field of `width: 100%` in a cell asks for the browser's own 153px, not for the width of its text. */
    @Test fun aFieldOfAShareHasAWidthToAskFor() {
        val field = PageExcerpts.root(CheckerRows.formRow).children!![0].children!![1].children!!.first()
        assertEquals(153.0, PageExcerpts.px(field, "RuntimeOwnWidth")!!, 1.0)
        assertNull(data(box(CheckerRows.styledSelect), "RuntimeOwnWidth"))
    }

    /** `background: none` leaves no gray behind the word. */
    @Test fun noGround() = assertNull(data(StyledControl.resolve(IRComponent(id = "b", name = "b", _tag = "button", _text = "Tab", properties = listOf(
        IRProperty("BackgroundImage", JsonArray(listOf(JsonPrimitive("none")))), IRProperty("BorderBottomWidth", Json.parseToJsonElement("""{"px":2}""")))))!!, "BackgroundColor"))

    /** A fieldset with one line and one radius has its gap at the legend. */
    @Test fun aRoundFieldset() {
        fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
        val round = listOf("Top", "Right", "Bottom", "Left").flatMap { listOf(p("Border${it}Width", """{"px":1}"""), p("Border${it}Style", "\"SOLID\"")) } +
            listOf("TopLeft", "TopRight", "BottomRight", "BottomLeft").map { p("Border${it}Radius", """{"px":8}""") }
        assertEquals(FieldsetRound(8.0, 1.0), FieldsetRound.of(round))
        assertNull(FieldsetRound.of(round + p("BorderTopWidth", """{"px":4}""")))
    }
}
