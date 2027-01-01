package com.styleconverter.runtime.layout.flexbox

// Wave 58, lane L25, U1: the own text of a flex box as its items.
// The documents are the per-test IR of the WPT pages named in the tests,
// without the declarations that play no part.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRDecoration
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FlexOwnTextItemsTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(
        name: String, props: List<IRProperty> = emptyList(), text: String? = null,
        children: List<IRComponent>? = null, runs: List<IRRun>? = null,
    ) = IRComponent(id = "$name-1", name = name, properties = props, children = children, _text = text, runs = runs)
    private val flex = p("Display", "\"FLEX\"")
    private val contents = p("Display", "\"CONTENTS\"")
    private val inline = p("Display", "\"INLINE\"")
    private val baseline = p("AlignItems", "\"BASELINE\"")

    @Test
    fun `css-multicol baseline-004 keeps PA before the multicol item`() {
        val doc = box("b__1", listOf(flex, baseline), text = "PA",
            children = listOf(box("b__1__0", listOf(p("ColumnCount", "3")))),
            runs = listOf(IRRun(text = "PA "), IRRun(child = "b__1__0")))
        val out = FlexOwnTextItems.withTextItems(doc)
        assertEquals(listOf("PA", null), out.children!!.map { it._text })
        assertNull(out._text)
        assertNull(out.runs)
    }

    /** `<div flex>P <contents>A</contents> <contents><inline>S<div>0</div></inline></contents> …S`. */
    private val contentsFlex = box("d__1", listOf(flex), text = "P",
        children = listOf(
            box("d__1__0", listOf(contents), children = listOf(box("d__1__0__0", text = "A"))),
            box("d__1__1", listOf(contents), children = listOf(
                box("d__1__1__0", listOf(inline), text = "S", children = listOf(box("d__1__1__0__0", text = "0")),
                    runs = listOf(IRRun(text = "S"), IRRun(child = "d__1__1__0__0"))))),
        ),
        runs = listOf(IRRun(text = "P "), IRRun(child = "d__1__0"), IRRun(text = " "), IRRun(child = "d__1__1")))

    @Test
    fun `display-contents-flex-001 has the items P A S and the S is a block`() {
        val out = FlexOwnTextItems.blockified(ContentsUnboxing.resolve(FlexOwnTextItems.withTextItems(contentsFlex)))
        // The white space between the contents boxes makes no item.
        assertEquals(listOf("P", "A", "S"), out.children!!.map { it._text })
        assertTrue(out.children!![2].properties.none { it.type == "Display" })
    }

    @Test
    fun `a line under some letters is not drawn under the letters of a piece`() {
        // "Read <b/>this now" with a line under "this".
        val doc = box("r", listOf(flex), text = "Read this now", children = listOf(box("b")),
            runs = listOf(IRRun(text = "Read "), IRRun(child = "b"), IRRun(text = "this now")))
            .copy(decorations = listOf(IRDecoration(line = "underline", start = 5, end = 9), IRDecoration(line = "overline")))
        val items = FlexOwnTextItems.withTextItems(doc).children!!.filter { it._text != null }
        assertEquals(listOf("Read", "this now"), items.map { it._text })
        // The line over the whole text stays.
        assertEquals(listOf(listOf("overline"), listOf("overline")), items.map { i -> i.decorations!!.map { it.line } })
        assertTrue(PropertyTracker.isUnhandled("FlexOwnTextItems::ranges-in-runs"))
    }

    @Test
    fun `other boxes keep their instance`() {
        val block = box("k", text = "PA", children = listOf(box("c", listOf(inline))))
        assertSame(block, FlexOwnTextItems.withTextItems(block))
        assertSame(block, FlexOwnTextItems.blockified(block))
        // A childless flex box is ChildlessFlexText's.
        val childless = box("k", listOf(flex), text = "PA")
        assertSame(childless, FlexOwnTextItems.withTextItems(childless))
    }

    /** `text-align: left` in a right-to-left row: the item stands at the start, the right side. */
    @Test
    fun `words alone in a row have no room to align in`() {
        assertTrue(FlexOwnTextItems.hugsWords(listOf(flex)))
        assertTrue(FlexOwnTextItems.hugsWords(listOf(p("Display", "\"INLINE_FLEX\""), p("FlexDirection", "\"ROW_REVERSE\""))))
        // Stretched items: a column and a grid give the words the whole width.
        assertEquals(false, FlexOwnTextItems.hugsWords(listOf(flex, p("FlexDirection", "\"COLUMN\""))))
        assertEquals(false, FlexOwnTextItems.hugsWords(listOf(p("Display", "\"GRID\""))))
        assertEquals(false, FlexOwnTextItems.hugsWords(emptyList()))
    }
}
