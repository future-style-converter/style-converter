package com.styleconverter.runtime.page

// Wave 60 (lane android), U7: generated boxes and absolute children.

import com.styleconverter.runtime.content.PseudoBoxStyle
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.layout.position.AbsoluteLayer
import com.styleconverter.runtime.layout.position.AbsoluteMount
import com.styleconverter.runtime.typography.inline.InlineBoxFragments
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageAbsoluteTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun px(type: String, v: Int) = p(type, """{"px":$v}""")
    private fun box(id: String, vararg p: IRProperty) = IRComponent(id = id, name = id, _tag = "span", properties = p.toList())
    private val absolute = p("Position", "\"ABSOLUTE\"")

    /** The slash of a breadcrumb is a member of the item's line, with its margin. */
    @Test fun separatorOfABreadcrumb() {
        val item = PageExcerpts.root(PageExcerpts.crumb)
        assertNull(item.pseudos)
        assertEquals("/", item.children?.first()?._text)
        assertEquals(6.0, PageExcerpts.px(item.children?.first(), "MarginRight")!!, 0.0)
        assertEquals(2, item.runs?.size)
    }

    /** The circle of a step stands beside its sentence, which has a bold word in it. */
    @Test fun numberInACircle() {
        val children = PageExcerpts.root(PageExcerpts.step).children!!
        assertEquals(2, children.size)
        assertEquals("1", children[0]._text)
        assertEquals(14.0, PageExcerpts.px(children[0], "BorderTopLeftRadius")!!, 0.0)
    }

    /** The knob of a switch (settings-screen). */
    @Test fun shadowAndShift() {
        val none = JsonObject(emptyMap())
        assertNotNull(PseudoBoxStyle.typed("transform", "translateX(20px)", none))
        assertEquals("BoxShadow", PseudoBoxStyle.typed("box-shadow", "0 2px 5px rgba(0, 0, 0, 0.2)", none)?.first()?.type)
        assertNull(PseudoBoxStyle.typed("transform", "rotate(4deg)", none))
        assertNull(PseudoBoxStyle.typed("border-radius", "50%", JsonObject(mapOf("width" to JsonPrimitive("30px"), "height" to JsonPrimitive("20px")))))
    }

    /** settings-screen: the track of a switch, four insets of 0, beside an input without any. */
    @Test fun trackOfASwitch() {
        val input = box("i", absolute, px("Width", 0), px("Height", 0))
        val track = box("t", absolute, px("Top", 0), px("Right", 0), px("Bottom", 0), px("Left", 0))
        val split = AbsoluteLayer.split(box("l", p("Position", "\"RELATIVE\"")).copy(children = listOf(input, track)))!!
        assertEquals(2, split.above.size)
        assertNull(split.flow.children)
        assertTrue(split.flow.properties.none { it.type == "Position" })
        assertEquals(AbsoluteMount.Extent.AUTO, split.above[1].width)
    }

    /** weather-forecast: `left: 30%; width: 45%` of the bar. */
    @Test fun barInPercent() {
        val bar = AbsoluteMount.of(box("b", absolute, px("Top", 0), px("Bottom", 0), p("Left", "30"),
            p("Width", """{"type":"percentage","value":45}""")), first = true)!!
        assertEquals(21, bar.left!!.of(70, androidx.compose.ui.unit.Density(1f)))
        assertEquals(AbsoluteMount.Extent.SHARE, bar.width)
    }

    /** The static position in a flex or grid container is the alignment's (flex-abspos-staticpos-align-self-safe-003). */
    @Test fun itemsAndAreasStayWithTheirContainer() {
        fun split(display: String, vararg child: IRProperty) = AbsoluteLayer.split(
            box("h", p("Position", "\"RELATIVE\""), p("Display", "\"$display\"")).copy(children = listOf(box("a", absolute, *child))))
        assertNull(split("FLEX"))
        assertNotNull(split("BLOCK"))
        assertNotNull(split("FLEX", px("Top", 0), px("Left", 0)))
        // text-decoration-subelements-002: 1em of an unknown font size.
        assertNull(split("BLOCK", p("Top", """{"original":{"v":1,"u":"EM"}}""")))
        // anchor-position-grid-002: the insets count from the named area.
        assertNull(split("GRID", px("Top", 0), px("Left", 0), p("GridRowStart", """{"type":"number","number":2}""")))
    }

    /** Wave 63: a fixed child that the page draws is none of the layer, and does not take it away from the others. */
    @Test fun aFixedChildOfThePage() {
        val fixed = box("f", p("Position", "\"FIXED\""), px("Bottom", 0), px("Right", 0))
        val below = box("a", absolute, px("Top", 40), px("Right", 0))
        fun split(pageTakesFixed: Boolean, vararg look: IRProperty) = AbsoluteLayer.split(box("h", p("Position", "\"STICKY\""), *look).copy(children = listOf(fixed, below)), pageTakesFixed)
        val split = split(true)!!
        assertEquals(listOf("a"), split.above.map { it.child.id })
        assertNull(split.flow.children)
        assertNull("nobody else draws it", split(false))
        assertNull("it stands in the box then (css-transforms-1 §3)", split(true, p("Transform", """{"type":"functions","list":[{"fn":"translateY","y":{"px":5}}]}""")))
    }

    /** Wave 63: where the layer refuses, a sticky box holds its absolute children like a relative one. */
    @Test fun aStickyBoxWithoutTheLayer() {
        fun holds(position: String, vararg child: IRProperty) = com.styleconverter.runtime.core.renderer.ComponentRenderer.holdsPlacedBoxes(box("h", p("Position", "\"$position\"")).copy(children = listOf(box("a", *child))))
        assertTrue(holds("STICKY", absolute, px("Top", 0)))
        assertTrue(holds("RELATIVE"))
        assertEquals("a plain flow", false, holds("STICKY"))
        assertEquals(false, holds("STATIC", absolute))
        val words = box("h", p("Position", "\"STICKY\"")).copy(children = listOf(box("b"), box("p"), box("a", absolute)))
        assertEquals("they would all stand on one spot", false, com.styleconverter.runtime.core.renderer.ComponentRenderer.holdsPlacedBoxes(words.copy(runs = listOf(IRRun(child = "b"), IRRun(text = " title"), IRRun(child = "p"), IRRun(child = "a")))))
    }

    /** What the insets alone do not answer stays with the older branch (css-position corpus). */
    @Test fun whatIsNotMounted() {
        val insets = arrayOf(absolute, px("Top", 0), px("Bottom", 0), px("Left", 0), px("Right", 0))
        assertNotNull(AbsoluteMount.of(box("a", *insets), first = false))
        assertNull("static position after content", AbsoluteMount.of(box("a", absolute, px("Top", 0)), first = false))
        assertNull("position-absolute-center-007", AbsoluteMount.of(box("a", *insets, p("Display", "\"TABLE\""), p("MarginTop", "\"auto\"")), first = true))
        assertNull("position-absolute-fit-content", AbsoluteMount.of(box("a", *insets, p("MaxHeight", """{"type":"fit-content"}""")), first = true))
        assertNull("aspect-ratio/abspos-003", AbsoluteMount.of(box("a", *insets, p("AspectRatio", """{"ratio":1}""")), first = true))
        assertNull("semi-replaced-stretch-button", AbsoluteMount.of(box("a", *insets).copy(_tag = "button"), first = true))
    }

    /** An absolute `<span>` is a block: its own background is painted by the box, circle and all. */
    @Test fun roundBadgeIsABox() {
        val paint = arrayOf(p("BackgroundColor", """{"srgb":{"r":1,"g":0,"b":0}}"""), px("BorderTopLeftRadius", 20))
        assertNotNull(InlineBoxFragments.of(box("b", *paint).copy(_text = "Sale"), true))
        assertNull(InlineBoxFragments.of(box("b", *paint, absolute).copy(_text = "Sale"), true))
    }
}
