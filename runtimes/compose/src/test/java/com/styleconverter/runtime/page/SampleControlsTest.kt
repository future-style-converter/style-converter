package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): native controls with a size, a scheme or a look of their own.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.UAWidgetIntrinsics
import com.styleconverter.runtime.widgets.DarkControls
import com.styleconverter.runtime.widgets.StyledControl
import com.styleconverter.runtime.widgets.UAWidgetsGeometry
import com.styleconverter.runtime.widgets.UAWidgetsResolve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleControlsTest {

    private fun root(doc: String) = PageExcerpts.root(doc)
    private fun word(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()

    /** HTML §15.5: the border of a check box counts in its size, also with `appearance: none`. */
    @Test fun aBareCheckBoxIsABorderBox() {
        val box = StyledControl.applied(root(bare)).children!!.single().let { it.children?.firstOrNull() ?: it }
        assertEquals("\"BORDER_BOX\"", word(box, "BoxSizing"))
        assertEquals(4.0, PageExcerpts.px(box, "MarginLeft")!!, 0.0)
    }

    /** A slider with a width is drawn and placed in that width; a check box has none to take. */
    @Test fun aSliderHasItsOwnWidth() {
        val slider = root(accent).children!!.last()
        assertEquals(90.0, UAWidgetIntrinsics.ownWidth(UAWidgetIntrinsics.Kind.RANGE, slider.properties)!!, 0.0)
        assertNull(UAWidgetIntrinsics.ownWidth(UAWidgetIntrinsics.Kind.CHECKBOX, slider.properties))
    }

    /** css-ui-4 `field-sizing: content`: the field shrinks to what it holds. */
    @Test fun aFieldAsWideAsItsText() {
        val field = root(content).let { StyledControl.resolve(it) ?: it }
        assertNull(word(field, "Width"))
        assertEquals("Hi", field._text)
    }

    /** css-color-adjust-1 §2.2: `color-scheme: dark` is inherited, and the browser's own controls are dark under it. */
    @Test fun controlsOfADarkScheme() {
        val (field, button, box) = StyledControl.applied(root(dark)).children!!
        assertTrue(word(field, "BackgroundColor")!!, "0.23" in word(field, "BackgroundColor")!!)
        for (control in listOf(button, box)) assertTrue(UAWidgetsResolve.resolve(control)!!.dark)
        assertEquals(0xFF858585L, DarkControls.ink(UAWidgetsGeometry.BORDER))
        assertTrue(StyledControl.applied(root(accent)).children!!.none { DarkControls.isDark(it.properties) == true })
    }

    private val bare = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-15-with__0__4__0-1629","name":"gallery-15-with__0__4__0","properties":[{"type":"Width","data":{"type":"length","px":120}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Option","meta":{"runs":[{"child":"gallery-15-with__0__4__0__0"},{"text":" Option"}]}},
{"id":"gallery-15-with__0__4__0__0-1630","name":"gallery-15-with__0__4__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.48627450980392156,"g":0.22745098039215686,"b":0.9294117647058824},"original":"#7c3aed"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.48627450980392156,"g":0.22745098039215686,"b":0.9294117647058824},"original":"#7c3aed"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.48627450980392156,"g":0.22745098039215686,"b":0.9294117647058824},"original":"#7c3aed"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.48627450980392156,"g":0.22745098039215686,"b":0.9294117647058824},"original":"#7c3aed"}},{"type":"VerticalAlign","data":{"type":"keyword","value":"MIDDLE"}},{"type":"Appearance","data":{"type":"none"}}],"slot":{"parent":"gallery-15-with__0__4__0-1629"},"meta":{"sourceTag":"input","attrs":{"type":"checkbox","checked":true}}}]}
"""
    private val accent = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-14-with__0__2__0-1553","name":"gallery-14-with__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"AccentColor","data":{"type":"color","srgb":{"r":0.8627450980392157,"g":0.14901960784313725,"b":0.14901960784313725},"original":"#dc2626"}}]},
{"id":"gallery-14-with__0__2__0__0-1554","name":"gallery-14-with__0__2__0__0","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"MIDDLE"}}],"slot":{"parent":"gallery-14-with__0__2__0-1553"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"checkbox","checked":true}}},
{"id":"gallery-14-with__0__2__0__1-1555","name":"gallery-14-with__0__2__0__1","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"MIDDLE"}}],"slot":{"parent":"gallery-14-with__0__2__0-1553"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"radio","checked":true}}},
{"id":"gallery-14-with__0__2__0__2-1556","name":"gallery-14-with__0__2__0__2","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"MIDDLE"}},{"type":"Width","data":{"type":"length","px":90}}],"slot":{"parent":"gallery-14-with__0__2__0-1553"},"meta":{"sourceTag":"input","attrs":{"type":"range","value":"60"}}}]}
"""
    private val content = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-15-with__0__8__0-1639","name":"gallery-15-with__0__8__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":3}},{"type":"PaddingRight","data":{"px":3}},{"type":"PaddingBottom","data":{"px":3}},{"type":"PaddingLeft","data":{"px":3}},{"type":"FieldSizing","data":"CONTENT"}],"meta":{"sourceTag":"input","attrs":{"value":"Hi"}}}]}
"""
    private val dark = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-14-with__0__6__0-1564","name":"gallery-14-with__0__6__0","properties":[{"type":"Width","data":{"type":"length","px":140}},{"type":"PaddingTop","data":{"px":8}},{"type":"PaddingRight","data":{"px":8}},{"type":"PaddingBottom","data":{"px":8}},{"type":"PaddingLeft","data":{"px":8}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.07058823529411765,"g":0.07058823529411765,"b":0.07058823529411765},"original":{"r":18,"g":18,"b":18}}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}},{"type":"ColorScheme","data":["DARK"]}]},
{"id":"gallery-14-with__0__6__0__0-1565","name":"gallery-14-with__0__6__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"gallery-14-with__0__6__0-1564"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"value":"Name"}}},
{"id":"gallery-14-with__0__6__0__1-1566","name":"gallery-14-with__0__6__0__1","properties":[],"slot":{"parent":"gallery-14-with__0__6__0-1564"},"text":"Save","meta":{"sourceTag":"button","role":"ws-after"}},
{"id":"gallery-14-with__0__6__0__2-1567","name":"gallery-14-with__0__6__0__2","properties":[],"slot":{"parent":"gallery-14-with__0__6__0-1564"},"meta":{"sourceTag":"input","attrs":{"type":"checkbox"}}}]}
"""
}
