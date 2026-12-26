package com.styleconverter.test.screenshot

// Wave 58 review: a root moved up by a negative gap stands in a wrapper Box, and
// the z-index the runtime puts on the root's own node orders nothing among the
// other roots any more. The reviewer's stack: A {position:relative; z-index:1;
// margin-top:-20px} then B {margin-top:-50px}; A must stay above B.
//
// MUST FAIL without the fix: with `pulledRootModifier` ignoring its `z` the
// wrapper is a bare offset.

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class NegativeRootGapsTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private val relative = p("Position", "\"RELATIVE\"")
    private val pull = p("MarginTop", """{"px":-20}""")

    private fun z(value: Int) = pulledRootZ(listOf(relative, p("ZIndex", ZINDEX.replace("N", "$value")), pull))

    @Test
    fun `a shifted root keeps its z-index on the wrapper`() {
        assertEquals(1f, z(1), 0f)
        assertEquals(-1f, z(-1), 0f)
        // No condition on position: the runtime orders a static root by it too.
        assertEquals(1f, pulledRootZ(listOf(p("ZIndex", ZINDEX.replace("N", "1")))), 0f)
        // auto
        assertEquals(0f, pulledRootZ(listOf(relative, pull)), 0f)
        // The z-index is on the wrapper itself, before the offset.
        assertEquals(Modifier.zIndex(1f).offset(y = (-20).dp), pulledRootModifier(-20f, z(1)))
        assertEquals(Modifier.zIndex(-1f).offset(y = (-70).dp), pulledRootModifier(-70f, z(-1)))
        // Without one the wrapper is what it was.
        assertEquals(Modifier.offset(y = (-70).dp), pulledRootModifier(-70f, 0f))
    }

    private companion object {
        /** The wire shape of `z-index: N`, as the converter writes it. */
        const val ZINDEX = """{"value":N,"original":{"type":"integer","value":N}}"""
    }
}
