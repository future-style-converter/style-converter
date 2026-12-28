package com.styleconverter.runtime.page

// Wave 60 (lane android), U8: a control with an author background or border is an ordinary box (css-ui-4 §7).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.widgets.StyledControl
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PageControlsTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun data(box: IRComponent, type: String) = box.properties.lastOrNull { it.type == type }?.data

    /** css-ui/appearance-revert-001: `all: revert` gives the native look back. */
    @Test fun revertKeepsTheNativeLook() {
        val area = IRComponent(id = "t", name = "t", _tag = "textarea", _text = "x",
            properties = listOf(p("BackgroundColor", """{"srgb":{"r":1,"g":0,"b":0}}""")))
        assertNotNull(StyledControl.resolve(area))
        assertNull(StyledControl.resolve(area.copy(properties = area.properties + p("All", "\"REVERT\""))))
    }

    /** The controls of a basket: buttons with a ground, a field with a border. */
    @Test fun stepperBecomesThreeBoxes() {
        val children = PageExcerpts.root(PageExcerpts.stepper).children!!
        assertEquals(listOf("div", "div", "div"), children.map { it._tag })
        assertEquals(listOf("\u2212", "1", "+"), children.map { it._text })
        assertEquals(JsonPrimitive("CENTER"), data(children[0], "TextAlign"))
        assertEquals(0.0, PageExcerpts.px(children[0], "BorderTopWidth")!!, 0.0)
    }

    /** `width: 100%` of a button holds its padding, also without a reset on the page; a field's does not. */
    @Test fun buttonsAreBorderBoxes() {
        fun sizing(tag: String) = data(StyledControl.resolve(IRComponent(id = "c", name = "c", _tag = tag, _text = "Continue",
            properties = listOf(p("BackgroundColor", """{"srgb":{"r":0,"g":0,"b":1}}"""))))!!, "BoxSizing")
        assertEquals(JsonPrimitive("BORDER_BOX"), sizing("button"))
        assertEquals(JsonPrimitive("CONTENT_BOX"), sizing("input"))
    }

    /** An empty field shows its placeholder in the browser's gray, also when the author gave the control a colour. */
    @Test fun placeholder() {
        val field = PageExcerpts.root(PageExcerpts.fields).children!!.last()
        assertEquals("Last name", field._text)
        val colours = field.properties.filter { it.type == "Color" }
        assertEquals(1, colours.size)
        val red = ((colours[0].data as JsonObject)["srgb"] as JsonObject)["r"]!!.jsonPrimitive.double
        assertEquals(117.0 / 255, red, 0.001)
        assertNull(data(field, "FontFamily"))
    }

    /** No background, no border and no letters: the native look stays. With `font: inherit` or a size it is a box
     *  (wave 60, round 6: the drop-down of the product grid was drawn in the browser's letters). */
    @Test fun unstyledControlStaysNative() {
        val menu = PageExcerpts.root(PageExcerpts.menu)
        assertEquals("div", menu._tag)
        assertNull(StyledControl.resolve(IRComponent(id = "s", name = "s", _tag = "select", children = listOf(IRComponent(id = "o", name = "o", _tag = "option", _text = "One")))))
    }
}
