package com.styleconverter.runtime.layout.position

// Wave 58 (lane L24, U7) — insets count from the padding edge (CSS 2.1 §10.1).

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.has
import com.styleconverter.runtime.CorpusTree.word
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class AbsposPaddingOriginTest {

    private fun shifts(section: String, name: String, parent: (IRComponent) -> Boolean): List<DpOffset> =
        CorpusTree.parents(section, name, parent).flatMap { p ->
            p.children!!.filter { it.word("Position") == "ABSOLUTE" }
                .map { AbsposPaddingOrigin.shift(p.properties, it.properties, parentRtl = false) }
        }.filter { it != DpOffset.Zero }

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private val padded = listOf(p("PaddingTop", """{"px":1}"""), p("PaddingRight", """{"px":2}"""),
        p("PaddingBottom", """{"px":3}"""), p("PaddingLeft", """{"px":4}"""))

    @Test
    fun `the corpus boxes move up by the padding`() {
        // `padding-top: 100px` around a child with `top: 100px`: attachment-local-positioning-3 as wave57-final has it
        // (since wave 58 the reader delivers that page scrolled, without the inner absolute box).
        assertEquals(DpOffset(0.dp, (-100).dp), AbsposPaddingOrigin.shift(listOf(p("PaddingTop", """{"px":100}""")),
            listOf(p("Position", "\"ABSOLUTE\""), p("Left", """{"px":44.66}"""), p("Top", """{"px":100}""")), parentRtl = false))
        assertEquals(listOf(DpOffset(0.dp, (-5).dp)),
            shifts("css-transforms", "3d-rendering-context-and-z-ordering-001") { it.word("Position") == "RELATIVE" })
    }

    @Test
    fun `a static box with a transform is a containing block too`() {
        // Two nested boxes, `padding: 5px 6px 7px 8px`, two absolute children each. Since wave 59 the page reader gives
        // them `bottom` instead of `top` (their place in the cut containing block), so they move down by the bottom padding.
        assertEquals(List(4) { DpOffset((-8).dp, 7.dp) },
            shifts("css-anchor-position", "anchor-position-multicol-004") { it.has("Transform") })
    }

    @Test
    fun `an axis without an inset keeps the static position`() {
        // grid-abspos-staticpos-*: padded, and no inset at all.
        val all = shifts("css-grid", "abspos__grid-abspos-staticpos-align-self-001") { true }
        assertEquals(emptyList<DpOffset>(), all)
        assertEquals(DpOffset(0.dp, (-1).dp),
            AbsposPaddingOrigin.shift(padded, listOf(p("Top", """{"px":0}""")), parentRtl = false))
    }

    @Test
    fun `the end insets count from the other edge`() {
        val child = listOf(p("Position", "\"ABSOLUTE\""), p("Right", """{"px":0}"""), p("Bottom", """{"px":0}"""))
        assertEquals(DpOffset(2.dp, 3.dp), AbsposPaddingOrigin.shift(padded, child, parentRtl = false))
        // The horizontal origin of an rtl slot belongs to another rule.
        assertEquals(DpOffset(0.dp, 3.dp), AbsposPaddingOrigin.shift(padded, child, parentRtl = true))
    }
}
