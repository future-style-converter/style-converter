package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): lines beside the shape of a float.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.layout.FloatBand
import com.styleconverter.runtime.layout.FloatEdge
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.layout.FloatShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleShapesTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private fun shape(doc: String, w: Double, h: Double) = FloatFlowItems.shape(root(doc).children!!.first(), 155.0, 1f, false)!!.over(w, h)!!

    /** css-shapes-1, §3.4: a line of 15px beside a circle of 30px, and beside the same with a margin, never past the margin box. */
    @Test fun aCircle() {
        assertEquals(60.0, shape(circle, 60.0, 60.0).across(0.0, 15.0)!!.endInclusive, 0.01)
        val plain = FloatShape.Source("circle(50%)", 0.0, 0.0).over(60.0, 60.0)!!
        assertEquals(30 + kotlin.math.sqrt(900.0 - 225), plain.across(0.0, 15.0)!!.endInclusive, 0.01)
        assertEquals(60.0, plain.across(15.0, 45.0)!!.endInclusive, 0.01)
    }

    /** A triangle: each line starts where the slope has come at its foot. */
    @Test fun aTriangle() {
        val slope = shape(triangle, 80.0, 90.0)
        assertEquals(80 * 15.0 / 90, slope.across(0.0, 15.0)!!.endInclusive, 0.01)
        assertEquals(80.0, slope.across(75.0, 90.0)!!.endInclusive, 0.01)
    }

    /** css-shapes-1 §3.3: only pixels less transparent than the threshold count. */
    @Test fun aGradient() {
        val slope = shape(gradient, 90.0, 90.0)
        assertEquals(54.0, slope.across(0.0, 1.0)!!.endInclusive, 1.0)
        assertNull(slope.across(60.0, 75.0))
    }

    /** §3: only lines follow the shape; a box and the next float keep to the margin box. */
    @Test fun onlyLinesFollow() {
        val rect = FloatBand(155.0).placed(FloatEdge.LEFT, 80.0, 90.0, 0.0).copy(shape = shape(triangle, 80.0, 90.0))
        val band = FloatBand(155.0) + rect
        assertEquals(80.0, band.room(0.0, 15.0).left, 0.0)
        assertEquals(80 * 15.0 / 90, band.lineRoom(0.0, 15.0).left, 0.01)
        assertEquals(band.lineRoom(15.0, 15.0).left, band.inside(0.0, 15.0, 155.0).lineRoom(0.0, 15.0).left, 0.01)
    }

    /** CSS 2.1 §9.5.1: a float stands with its margin box, which a negative side margin makes narrower. */
    @Test fun aPulledFloatTakesLessRoom() {
        val initial = root(letter).children!!.first()
        assertNull(FloatFlowItems.refusal(initial))
        assertEquals(-3.06, FloatFlowItems.pulled(initial)!!, 0.001)
        // Its box is 54px high for a line of 54.8px: the letter is not cut to it, or it would stand 11px too low.
        val room = androidx.compose.ui.unit.Constraints(maxWidth = 47, maxHeight = PageExcerpts.px(initial, "Height")!!.toInt())
        assertEquals(androidx.compose.ui.unit.Constraints.Infinity, com.styleconverter.runtime.typography.ComposedLinePitch.uncut(room, 77f to 54.8f).maxHeight)
        assertNull(FloatFlowItems.pulled(root(circle).children!!.first().let { it.copy(properties = it.properties.filterNot { p -> p.type == "Float" }) }))
    }

    private val letter = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-22-with__0__13__0-2108","name":"gallery-22-with__0__13__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"InitialLetter","data":{"type":"size","size":3}},{"type":"Position","data":"STATIC"},{"type":"Height","data":{"type":"length","px":90}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"nce the garden was quiet and the morning light came slowly over the wall.","meta":{"sourceTag":"p","runs":[{"child":"gallery-22-with__0__13__0__0"},{"text":"nce the garden was quiet and the morning light came slowly over the wall."}]}},
{"id":"gallery-22-with__0__13__0__0-2109","name":"gallery-22-with__0__13__0__0","properties":[{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.2,"b":0.4},"original":{"r":34,"g":51,"b":102}}},{"type":"MarginRight","data":{"px":4}},{"type":"MarginLeft","data":{"px":-3.06}},{"type":"Width","data":{"type":"length","px":46.375}},{"type":"Display","data":"BLOCK"},{"type":"FontSize","data":{"px":63.29,"original":{"type":"length","px":63.29}}},{"type":"LineHeight","data":{"original":{"type":"length","px":54.8}}},{"type":"Height","data":{"type":"length","px":54}},{"type":"Float","data":"LEFT"},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0.13333333333333333,"g":0.2,"b":0.4},"original":{"r":34,"g":51,"b":102}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.13333333333333333,"g":0.2,"b":0.4},"original":{"r":34,"g":51,"b":102}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.13333333333333333,"g":0.2,"b":0.4},"original":{"r":34,"g":51,"b":102}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.13333333333333333,"g":0.2,"b":0.4},"original":{"r":34,"g":51,"b":102}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"gallery-22-with__0__13__0-2108"},"text":"O","meta":{"sourceTag":"span"}}]}
"""
    private val circle = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-20-with__0__5__0-1963","name":"gallery-20-with__0__5__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":12,"original":{"type":"length","px":12}}},{"type":"LineHeight","data":{"original":{"type":"length","px":15}}},{"type":"FontFamily","data":["Arial","sans-serif"]}],"text":"Short sample words flow beside the floated shape and follow its outline line after line down the box.","meta":{"runs":[{"child":"gallery-20-with__0__5__0__0"},{"text":"Short sample words flow beside the floated shape and follow its outline line after line down the box."}]}},
{"id":"gallery-20-with__0__5__0__0-1964","name":"gallery-20-with__0__5__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":60}},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.13333333333333333,"g":0.6666666666666666,"b":0.4666666666666667},"original":"#2a7"}},{"type":"ShapeOutside","data":{"type":"basic-shape","shape":"circle(50%)"}},{"type":"ShapeMargin","data":{"type":"length","px":16}}],"slot":{"parent":"gallery-20-with__0__5__0-1963"}}]}
"""
    private val triangle = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-20-with__0__6__0-1966","name":"gallery-20-with__0__6__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":12,"original":{"type":"length","px":12}}},{"type":"LineHeight","data":{"original":{"type":"length","px":15}}},{"type":"FontFamily","data":["Arial","sans-serif"]}],"text":"Short sample words flow beside the floated shape and follow its outline line after line down the box.","meta":{"runs":[{"child":"gallery-20-with__0__6__0__0"},{"text":"Short sample words flow beside the floated shape and follow its outline line after line down the box."}]}},
{"id":"gallery-20-with__0__6__0__0-1967","name":"gallery-20-with__0__6__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":90}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8666666666666667,"g":0.4,"b":0},"original":"#d60"}},{"type":"ClipPath","data":{"type":"polygon","points":[{"x":{"px":0},"y":{"px":0}},{"x":100,"y":100},{"x":{"px":0},"y":100}]}},{"type":"ShapeOutside","data":{"type":"basic-shape","shape":"polygon(0 0, 100% 100%, 0 100%)"}}],"slot":{"parent":"gallery-20-with__0__6__0-1966"}}]}
"""
    private val gradient = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-20-with__0__4__0-1960","name":"gallery-20-with__0__4__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":12,"original":{"type":"length","px":12}}},{"type":"LineHeight","data":{"original":{"type":"length","px":15}}},{"type":"FontFamily","data":["Arial","sans-serif"]}],"text":"Short sample words flow beside the floated shape and follow its outline line after line down the box.","meta":{"runs":[{"child":"gallery-20-with__0__4__0__0"},{"text":"Short sample words flow beside the floated shape and follow its outline line after line down the box."}]}},
{"id":"gallery-20-with__0__4__0__0-1961","name":"gallery-20-with__0__4__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":90}},{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":135},"stops":[{"color":{"srgb":{"r":0.2,"g":0.4,"b":0.8},"original":"#36c"},"position":0},{"color":{"srgb":{"r":0.2,"g":0.4,"b":0.8},"original":"#36c"},"position":30},{"color":{"srgb":{"r":0.2,"g":0.4,"b":0.8,"a":0.3},"original":{"r":51,"g":102,"b":204,"a":0.3}},"position":30},{"color":{"srgb":{"r":0.2,"g":0.4,"b":0.8,"a":0.3},"original":{"r":51,"g":102,"b":204,"a":0.3}},"position":60},{"color":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"},"position":60}]}]},{"type":"ShapeOutside","data":{"type":"raw","value":"linear-gradient(to bottom right,#36c 0,#36c 30%,rgba(51,102,204,0.3) 30%,rgba(51,102,204,0.3) 60%,transparent 60%)"}},{"type":"ShapeImageThreshold","data":0.5}],"slot":{"parent":"gallery-20-with__0__4__0-1960"}}]}
"""
}
