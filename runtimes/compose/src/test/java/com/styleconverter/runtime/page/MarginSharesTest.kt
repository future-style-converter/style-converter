package com.styleconverter.runtime.page

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.spacing.BlockMarginCollapse
import com.styleconverter.runtime.spacing.BlockMarginRun
import com.styleconverter.runtime.spacing.CollapsedMargin
import com.styleconverter.runtime.spacing.UaBlockEdgeContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 63: margins in per cent inside of the page's blocks. */
class MarginSharesTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun px(type: String, v: Number) = p(type, """{"px":$v}""")
    private fun word(type: String, v: String) = IRProperty(type, JsonPrimitive(v))
    private fun box(id: String, vararg p: IRProperty, text: String? = "words", tag: String? = null, children: List<IRComponent>? = null) =
        IRComponent(id = id, name = id, properties = p.toList(), _text = if (children == null) text else null, _tag = tag, children = children)
    private fun holds(vararg p: IRProperty, tag: String? = null, children: List<IRComponent>) = box("b", *p, tag = tag, children = children)

    private val narrow = arrayOf(px("MaxWidth", 260), px("BorderLeftWidth", 1), word("BorderLeftStyle", "SOLID"),
        px("BorderRightWidth", 1), word("BorderRightStyle", "SOLID"), word("BoxSizing", "BORDER_BOX"))
    private val shares = listOf(box("one", px("MarginBottom", 15)), box("two", p("MarginTop", "20")),
        box("three", p("MarginTop", "10"), p("MarginBottom", "5")), box("four", px("MarginTop", 15)))

    private fun tops(box: IRComponent) = BlockMarginRun.plan(box, emptySet(), CollapsedMargin(0f, 0f),
        BlockMarginCollapse.HoistGates(false, false), UaBlockEdgeContext()).plan!!.perChild.map { it.topPx }

    /** CSS 2.1 §8.3, §8.3.1: 20% of 258 meets 15 px, 5% meets 15 px. */
    @Test fun `a body that holds its blocks`() {
        val body = holds(*narrow, children = shares)
        assertEquals(listOf(0f, 51.6f, 25.8f, 15f), tops(MarginShares.resolved(listOf(body), 374f).single()))
    }

    @Test fun `as far down as the widths are known`() {
        val inner = holds(px("PaddingLeft", 20), p("MarginLeft", "10"), children = shares)
        val out = MarginShares.resolved(listOf(holds(px("Width", 200), children = listOf(inner))), 374f).single()
        // 200 less 20 of margin and 20 of padding.
        assertEquals(listOf(0f, 32f, 16f, 15f), tops(out.children!!.single()))
    }

    @Test fun `the width of the content`() {
        fun width(vararg p: IRProperty, tag: String? = null) = MarginShares.contentWidth(box("b", *p, tag = tag), 400f)
        assertEquals(400f, width())
        assertEquals("auto margins", 258f, width(*narrow, word("MarginLeft", "auto"), word("MarginRight", "auto")))
        assertEquals("content-box", 260f, width(px("MaxWidth", 260), px("PaddingLeft", 10)))
        assertEquals("the least wins", 300f, width(p("Width", """{"type":"percentage","value":50}"""), px("MinWidth", 300)))
        assertEquals(360f, width(p("MarginLeft", "10")))
        for (other in listOf(word("Display", "FLEX"), word("Display", "INLINE_BLOCK"), word("Float", "LEFT"), p("ColumnCount", "2"),
            p("PaddingLeft", """{"original":{"v":1,"u":"EM"}}"""))) assertNull("$other", width(other))
        assertNull("a list has a padding of its own", width(tag = "ul"))
    }

    @Test fun `other boxes keep what they say`() {
        val items = listOf(holds(word("Display", "FLEX"), children = shares))
        assertSame(items[0], MarginShares.resolved(items, 374f)[0])
        val plain = listOf(holds(children = listOf(box("one", px("MarginTop", 3)))))
        assertSame(plain, MarginShares.resolved(plain, 374f))
        val above = holds(children = listOf(box("a", word("Position", "ABSOLUTE"), p("MarginTop", "10")), shares[1]))
        assertEquals("counts from another box", JsonPrimitive(10), MarginShares.resolved(listOf(above), 374f)[0].children!![0].properties[1].data)
    }
}
