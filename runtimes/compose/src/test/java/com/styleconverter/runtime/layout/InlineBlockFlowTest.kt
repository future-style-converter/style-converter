package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class InlineBlockFlowTest {

    private fun box(tag: String, vararg css: Pair<String, String>, children: List<IRComponent>? = null) = IRComponent(
        id = tag, name = tag, _tag = tag, properties = css.map { (type, word) -> IRProperty(type, JsonPrimitive(word)) }, children = children)

    @Test fun `an inline-block with a block in it stacks its children`() {
        fun stacks(vararg css: Pair<String, String>, children: List<IRComponent>) =
            InlineBlockFlow.stacks(box("div", *css, children = children))
        val atom = "Display" to "INLINE_BLOCK"
        assertEquals(true, stacks(atom, children = listOf(box("p"), box("p"))))
        assertEquals(true, stacks(atom, children = listOf(box("button"), box("div"))))
        assertEquals(true, stacks(atom, children = listOf(box("span", "Display" to "BLOCK"))))
        // Only boxes on a line, a float, a box outside the flow, none at all.
        assertEquals(false, stacks(atom, children = listOf(box("button"), box("span"))))
        assertEquals(false, stacks(atom, children = listOf(box("span"), box("div", "Float" to "LEFT"))))
        assertEquals(false, stacks(atom, children = listOf(box("span"), box("div", "Position" to "ABSOLUTE"))))
        assertEquals(false, stacks(atom, children = listOf(box("span"), box("div", "Display" to "NONE"))))
        // An inline box, and vertical lines, which another rule lays out.
        assertEquals(false, stacks("Display" to "INLINE", children = listOf(box("p"))))
        assertEquals(false, stacks(atom, "WritingMode" to "VERTICAL_RL", children = listOf(box("p"))))
        // A block with vertical lines (css-writing-modes/baseline-with-orthogonal-flow-001) keeps the row.
        assertEquals(false, stacks(atom, children = listOf(box("p"), box("div", "WritingMode" to "VERTICAL_RL"))))
    }
}
