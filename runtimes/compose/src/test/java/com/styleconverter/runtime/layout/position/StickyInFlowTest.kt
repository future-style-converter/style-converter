package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 60: a sticky box of a page is not moved by its `top`. MUST FAIL without the step in [PagePlacement]. */
class StickyInFlowTest {

    private fun box(position: String, children: List<IRComponent>? = null) = IRComponent(id = position, name = position,
        properties = listOf(IRProperty("Position", JsonPrimitive(position)), IRProperty("Top", JsonObject(mapOf("px" to JsonPrimitive(48)))),
            IRProperty("Width", JsonObject(mapOf("px" to JsonPrimitive(90))))), children = children)

    @Test
    fun `a sticky box keeps its normal place, at any depth`() {
        val page = PagePlacement.rewrite(listOf(box("STICKY"), box("RELATIVE", listOf(box("STICKY")))))
        assertEquals(listOf("Position", "Width"), page[0].properties.map { it.type })
        assertEquals(listOf("Position", "Top", "Width"), page[1].properties.map { it.type })
        assertEquals(listOf("Position", "Width"), page[1].children!!.single().properties.map { it.type })
    }

    @Test
    fun `a page without one is left as it is`() {
        val roots = listOf(box("RELATIVE"))
        assertSame(roots, StickyInFlow.rewrite(roots))
    }
}
