package com.styleconverter.runtime.layout.position

// Wave 58 (lane L24, U8) — the in-flow children of a relative box stand below
// each other (CSS 2.1 §9.4.3).

import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.has
import com.styleconverter.runtime.CorpusTree.word
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.layout.position.PositionedBoxStack.Mode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class PositionedBoxStackTest {

    private fun modes(section: String, name: String, covered: Boolean = false): Set<Mode> =
        CorpusTree.parents(section, name) { it.word("Position") == "RELATIVE" }
            .map { PositionedBoxStack.mode(it, covered) }.toSet()

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(vararg props: IRProperty, children: List<IRComponent>? = null) =
        IRComponent(id = "b", name = "b", properties = props.toList(), children = children)
    private val relative = p("Position", "\"RELATIVE\"")
    private val absolute = box(p("Position", "\"ABSOLUTE\""))

    @Test
    fun `anchor-name-multicol-004 - three blocks in a column, two absolute boxes over it`() {
        // One of the page's four relative boxes holds both kinds of children.
        val box = CorpusTree.parents("css-anchor-position", "anchor-name-multicol-004") { it.word("Position") == "RELATIVE" }
            .single { PositionedBoxStack.mode(it, clearanceCovers = false) == Mode.COLUMN_AND_OVERLAY }
        val column = PositionedBoxStack.column(box)
        assertEquals(listOf(10.0, 120.0, 70.0), column.children!!.map { c ->
            (com.styleconverter.runtime.core.types.extractLength(c.properties.first { it.type == "Height" }.data) as com.styleconverter.runtime.core.types.LengthValue.Exact).px })
        // The column itself is an ordinary flow: the same call ends the recursion.
        assertEquals(Mode.FLOW, PositionedBoxStack.mode(column, clearanceCovers = false))
    }

    @Test
    fun `the static transformed boxes of anchor-position-multicol-004 stack too`() {
        // Containing blocks by their transform: the renderer mounts them alike.
        val boxes = CorpusTree.parents("css-anchor-position", "anchor-position-multicol-004") { it.has("Transform") }
        assertEquals(List(2) { Mode.COLUMN_AND_OVERLAY },
            boxes.map { PositionedBoxStack.mode(it, clearanceCovers = false) })
        assertEquals(listOf(3, 2), boxes.map { PositionedBoxStack.column(it).children!!.size })
    }

    @Test
    fun `floats stack only when the next box clears them at their edge`() {
        assertEquals(setOf(Mode.FLOW), modes("CSS2", "floats-clear__clear-with-top-margin-after-cleared-empty-block"))
        // The next box has a margin of 25: clearance decides, not the stack.
        assertEquals(setOf(Mode.OVERLAY), modes("CSS2", "floats-clear__clear-on-parent-with-margins-no-clearance"))
        assertEquals(setOf(Mode.FLOW), modes("CSS2", "floats-clear__clear-on-parent-with-margins-no-clearance", covered = true))
    }

    @Test
    fun `line breaks are not boxes to stack`() {
        assertEquals(setOf(Mode.OVERLAY), modes("css-text", "bidi__bidi-lines-002"))
    }

    @Test
    fun `one child, a negative z-index and a list with absolute children stay on the overlay`() {
        val a = box(); val b = box()
        fun mode(vararg c: IRComponent, tag: String? = null) =
            PositionedBoxStack.mode(box(relative, children = c.toList()).copy(_tag = tag), clearanceCovers = false)
        assertEquals(Mode.FLOW, mode(a, b))
        assertEquals(Mode.OVERLAY, mode(a, absolute))
        assertEquals(Mode.OVERLAY, mode(a, box(relative, p("ZIndex", """{"value":-1}"""))))
        assertEquals(Mode.OVERLAY, mode(a, b, absolute, tag = "ul"))
        assertEquals(Mode.COLUMN_AND_OVERLAY, mode(a, b, absolute))
    }

    @Test
    fun `the margins of a stacking relative box collapse like in any block`() {
        val kid = box(p("MarginTop", """{"px":10}"""), p("MarginBottom", """{"px":10}"""), p("Height", """{"type":"length","px":5}"""))
        assertNotNull(ComponentRenderer.blockCollapsePlanFor(box(relative, children = listOf(kid, kid))).plan)
        assertNull(ComponentRenderer.blockCollapsePlanFor(box(relative, children = listOf(kid, absolute))).plan)
    }
}
