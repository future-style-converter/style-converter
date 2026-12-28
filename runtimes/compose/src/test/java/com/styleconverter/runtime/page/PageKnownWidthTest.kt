package com.styleconverter.runtime.page

// Wave 60 (lane android), U2: is the width of a box known by the layout?

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.KnownWidth
import com.styleconverter.runtime.layout.KnownWidth.Kind
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.layout.flexbox.FlexFlowPlan
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PageKnownWidthTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(tag: String, vararg p: IRProperty) = IRComponent(id = tag, name = tag, _tag = tag, _text = "x", properties = p.toList())
    private fun kind(c: IRComponent, item: Boolean = false, composed: Boolean = true) =
        KnownWidth.kind(c, c.properties, composed, item)

    /** A heading, a flex item and a button of a page: who gives each its width. */
    @Test fun whoGivesTheWidth() {
        assertEquals(Kind.FILLS, kind(box("h1", p("TextAlign", "\"CENTER\""))))
        assertEquals(Kind.SHRINKS, kind(box("div"), item = true))
        assertEquals(Kind.SHRINKS, kind(box("a", p("Display", "\"INLINE_BLOCK\""))))
        assertEquals(Kind.DECLARED, kind(box("div", p("Width", """{"type":"length","px":100}"""))))
        // `width: auto` says nothing (android-auto-margin-hugs).
        assertEquals(Kind.FILLS, kind(box("div", p("Width", "\"auto\""))))
        // Outside a page nothing changes.
        assertEquals(Kind.UNKNOWN, kind(box("h1"), composed = false))
        assertEquals(Kind.UNKNOWN, kind(box("div", p("Position", "\"ABSOLUTE\""))))
    }

    /** `margin: 0 auto` centres the room that is left, one auto side takes all of it (CSS 2.1 §10.3.3). */
    @Test fun autoMargins() {
        val auto = arrayOf(p("MarginLeft", "\"auto\""), p("MarginRight", "\"auto\""))
        assertEquals(0.5f, KnownWidth.autoSide(auto.toList()))
        assertEquals(1f, KnownWidth.autoSide(listOf(auto[0])))
        assertEquals(0f, KnownWidth.autoSide(listOf(auto[1])))
    }

    /** product-page: `flex: 1` beside "Save" takes the rest of the 326px, whose own width nobody declared. */
    @Test fun growingButton() {
        val items = PageExcerpts.root(PageExcerpts.actions).children!!.map { FlexFlowItem.of(it, true, FlexFlowItem.Align.STRETCH) }
        assertEquals(1f, items[0].grow)
        val bases = items.map { it.basis?.used(326f) ?: 80f }
        val used = FlexFlowPlan.flexed(bases, listOf(0f, 80f), listOf(9999f, 9999f), items.map { it.grow }, items.map { it.shrink }, 326f, 8f)
        assertEquals(238f, used[0], 0.01f)
        assertEquals(80f, used[1], 0.01f)
    }

    /** android-wrap-row-items-fill-line: three links of 100 and gaps of 10 in 250: two lines. */
    @Test fun linesOfAWrappingRow() {
        assertEquals(listOf(0..1, 2..2), FlexFlowPlan.lines(listOf(100f, 100f, 100f), 250f, 10f, true))
        assertEquals(listOf(0..2), FlexFlowPlan.lines(listOf(100f, 100f, 100f), 250f, 10f, false))
    }
}
