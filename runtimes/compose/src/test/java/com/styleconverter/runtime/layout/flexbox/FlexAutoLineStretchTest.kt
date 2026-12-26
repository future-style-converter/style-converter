package com.styleconverter.runtime.layout.flexbox

// Wave 58, lane L25, U3: the items of a row without a height fill its line.
// The documents are the per-test IR of the WPT pages named in the tests,
// without the declarations that play no part.

import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlexAutoLineStretchTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(name: String, props: List<IRProperty> = emptyList(), children: List<IRComponent>? = null) =
        IRComponent(id = name, name = name, properties = props, children = children)
    private val flex = p("Display", "\"FLEX\"")

    /** flexbox_align-items-stretch-writing-modes: a 250 px row of three items, no height anywhere. */
    private val stretchRow = box("s__1__1", listOf(flex, p("Width", """{"type":"length","px":250}""")),
        children = listOf(box("a"), box("b", listOf(p("WritingMode", "\"VERTICAL_RL\""))), box("c")))

    private fun engages(row: IRComponent, definite: Boolean = false) = FlexAutoLineStretch.engages(
        row, definite, ComponentRenderer::isOutOfFlowChild) { ComponentRenderer.hasDefiniteSize(it, widthAxis = false) }

    @Test
    fun `align-items-stretch-writing-modes measures its line`() {
        assertTrue(engages(stretchRow))
        // A declared height is the line already.
        assertFalse(engages(stretchRow, definite = true))
        // Nothing to fill: every height is declared, one item, or no stretch.
        val fixed = p("Height", """{"type":"length","px":50}""")
        assertFalse(engages(stretchRow.copy(children = stretchRow.children!!.map { it.copy(properties = listOf(fixed)) })))
        assertFalse(engages(stretchRow.copy(children = stretchRow.children!!.take(1))))
        assertFalse(engages(stretchRow.copy(properties = listOf(flex, p("AlignItems", "\"CENTER\"")))))
    }

    @Test
    fun `the line height bounds the row, and a refused probe changes nothing`() {
        val incoming = Constraints(maxWidth = 250, maxHeight = 700)
        assertEquals(100, FlexAutoLineStretch.lineConstraints(incoming, 100).maxHeight)
        assertEquals(120, FlexAutoLineStretch.lineConstraints(incoming.copy(minHeight = 120), 100).maxHeight)
        assertEquals(incoming, FlexAutoLineStretch.lineConstraints(incoming, null))
    }

    /**
     * Wave 58 review: an intrinsic query through [depth] nested rows must reach
     * the innermost box ONCE. MUST FAIL without the four pass-through methods of
     * LineHeight: the default ones re-run measure (a probe and a measure), so
     * the innermost box is asked 2^depth times (4096 at depth 12).
     */
    @Test
    fun `an intrinsic query costs one query per nested row`() {
        val scope = object : IntrinsicMeasureScope {
            override val density = 1f
            override val fontScale = 1f
            override val layoutDirection = LayoutDirection.Ltr
        }
        for (depth in listOf(1, 6, 12)) {
            var asked = 0
            val leaf = object : IntrinsicMeasurable {
                override val parentData: Any? = null
                override fun minIntrinsicWidth(height: Int): Int { asked++; return 40 }
                override fun maxIntrinsicWidth(height: Int): Int { asked++; return 80 }
                override fun minIntrinsicHeight(width: Int): Int { asked++; return 50 }
                override fun maxIntrinsicHeight(width: Int): Int { asked++; return 100 }
            }
            // Each level: a row's own step around what is inside it.
            var inner: IntrinsicMeasurable = leaf
            var steps = 0
            repeat(depth) {
                val step = FlexAutoLineStretch().lineHeightStep()
                val below = inner
                inner = object : IntrinsicMeasurable {
                    override val parentData: Any? = null
                    override fun minIntrinsicWidth(height: Int): Int {
                        steps++; return with(step) { scope.minIntrinsicWidth(below, height) } }
                    override fun maxIntrinsicWidth(height: Int): Int {
                        steps++; return with(step) { scope.maxIntrinsicWidth(below, height) } }
                    override fun minIntrinsicHeight(width: Int): Int {
                        steps++; return with(step) { scope.minIntrinsicHeight(below, width) } }
                    override fun maxIntrinsicHeight(width: Int): Int {
                        steps++; return with(step) { scope.maxIntrinsicHeight(below, width) } }
                }
            }
            assertEquals(100, inner.maxIntrinsicHeight(250))
            assertEquals("depth $depth: the innermost box", 1, asked)
            assertEquals("depth $depth: one step per row", depth, steps)
            assertEquals(50, inner.minIntrinsicHeight(250))
            assertEquals(80, inner.maxIntrinsicWidth(100))
            assertEquals(40, inner.minIntrinsicWidth(100))
            assertEquals("depth $depth: four queries, each once", 4, asked)
            assertEquals(4 * depth, steps)
        }
    }
}
