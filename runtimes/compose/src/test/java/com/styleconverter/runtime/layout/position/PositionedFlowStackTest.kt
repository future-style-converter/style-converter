package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.ComponentRenderer.DisplayType
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 (L3 U2) — the in-flow children of a `position: relative` box stack
 * ([PositionedFlowStack]). The wire is the wave57-final per-test IR of
 * css-multicol/abspos-multicol-in-second-outer-clipped without the prose line,
 * verbatim except that the test's name in ids and names is shortened to "t".
 */
class PositionedFlowStackTest {

    /** The relative box of the document: one absolute and three in-flow children. */
    private val box: IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$CLIPPED]}""")).first().children!!.single()

    /** The gate as the renderer asks it, with its own readers. */
    private fun stacks(c: IRComponent, capture: Boolean = true, ownRule: Boolean = false) =
        PositionedFlowStack.stacks(
            c, capture,
            blockFlow = ComponentRenderer.extractDisplayConfig(c.properties).type == DisplayType.BLOCK,
            childrenOutOfFlow = c.children.orEmpty().map { ComponentRenderer.isOutOfFlowChild(it.properties) },
            placedByItsOwnRule = ownRule)

    @Test
    fun `the corpus box stacks its three in-flow children`() {
        assertEquals("RELATIVE", (box.properties.first { it.type == "Position" }.data as JsonPrimitive).content)
        assertEquals(listOf(true, false, false, false),
            box.children!!.map { ComponentRenderer.isOutOfFlowChild(it.properties) })
        assertTrue(stacks(box))
    }

    @Test
    fun `one in-flow child stands at the origin as before`() {
        assertFalse(stacks(box.copy(children = box.children!!.take(2))))
        assertFalse(stacks(box.copy(children = box.children!!.take(1))))
    }

    @Test
    fun `other layouts and the fixture corpus keep the single Box`() {
        // Outside WPT capture nothing moves.
        assertFalse(stacks(box, capture = false))
        // The items of a flex box are placed by the flex layout.
        assertFalse(stacks(box.copy(properties = box.properties + IRProperty("Display", JsonPrimitive("FLEX")))))
        // Vertical blocks stack sideways, and the vertical rules place their child.
        assertFalse(stacks(box.copy(properties = box.properties + IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL")))))
        assertFalse(stacks(box, ownRule = true))
        // A float or an inline-level child has a rule this Box lacks.
        for (odd in listOf(IRProperty("Float", JsonPrimitive("LEFT")), IRProperty("Display", JsonPrimitive("INLINE_BLOCK")))) {
            val kids = box.children!!.toMutableList()
            kids[2] = kids[2].copy(properties = kids[2].properties + odd)
            assertFalse(stacks(box.copy(children = kids)))
        }
        // `display: none` makes no box: two in-flow boxes are left, which stack.
        val hidden = box.children!!.toMutableList()
        hidden[1] = hidden[1].copy(properties = hidden[1].properties + IRProperty("Display", JsonPrimitive("NONE")))
        assertTrue(stacks(box.copy(children = hidden)))
        assertFalse(stacks(box.copy(children = hidden.take(3))))
        assertTrue(stacks(box.copy(properties = box.properties + IRProperty("WritingMode", JsonPrimitive("HORIZONTAL_TB")))))
    }

    private companion object {
        const val CLIPPED = """{"id":"t__1-038","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"ColumnFill","data":"AUTO"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"t__1__0-039","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"OverflowY","data":"CLIP"},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"t__1-038"}},{"id":"t__1__0__0-040","name":"t__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":200}},{"type":"ColumnFill","data":"AUTO"}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0__0-041","name":"t__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":300}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0__0-040"}},{"id":"t__1__0__1-042","name":"t__1__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__2-043","name":"t__1__0__2","properties":[{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__3-044","name":"t__1__0__3","properties":[{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":1000}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"t__1__0-039"}}"""
    }
}
