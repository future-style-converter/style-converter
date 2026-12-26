package com.styleconverter.runtime.layout.flexbox

// Wave 58, lane L25, U1: the own text of a flex box as its items.
// The documents are the per-test IR of the WPT pages named in the tests,
// without the declarations that play no part.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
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
    fun `other boxes keep their instance`() {
        val block = box("k", text = "PA", children = listOf(box("c", listOf(inline))))
        assertSame(block, FlexOwnTextItems.withTextItems(block))
        assertSame(block, FlexOwnTextItems.blockified(block))
        // A childless flex box is ChildlessFlexText's.
        val childless = box("k", listOf(flex), text = "PA")
        assertSame(childless, FlexOwnTextItems.withTextItems(childless))
    }
}
