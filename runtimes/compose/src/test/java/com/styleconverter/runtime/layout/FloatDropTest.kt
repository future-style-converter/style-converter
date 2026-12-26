package com.styleconverter.runtime.layout

// Wave 59 (L5 U2) — floats of different heights that do not fit on one line, and
// the box that clears them, on css-writing-modes/direction-upright-001 (sizes of
// the margin boxes as Chrome 155 draws them in a 358 px body).
// Swift twin: FloatDropTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FloatDropTest {

    @Test
    fun `a float that does not fit goes under the low one, beside the tall ones`() {
        val plan = FloatRowPacking.layout(
            listOf(86.0, 86.0, 153.0, 86.0, 86.0), listOf(245.0, 245.0, 86.0, 153.0, 153.0), 358.0, 0.0)
        assertEquals(listOf(0.0, 86.0, 172.0, 172.0, 258.0), plan.x)
        assertEquals(listOf(0.0, 0.0, 0.0, 86.0, 86.0), plan.y)
        assertEquals(344.0, plan.width, 0.0)
        assertEquals(245.0, plan.height, 0.0)
    }

    @Test
    fun `it goes on down until it fits`() {
        // 60 fits beside neither 50 + 40 nor 50: it stands under the higher one.
        val plan = FloatRowPacking.layout(listOf(50.0, 40.0, 60.0, 30.0), listOf(30.0, 10.0, 5.0, 5.0), 100.0, 0.0)
        assertEquals(listOf(0.0, 50.0, 0.0, 60.0), plan.x)
        // The last one may not stand higher than the one before it (rule 5).
        assertEquals(listOf(0.0, 0.0, 30.0, 30.0), plan.y)
        assertEquals(35.0, plan.height, 0.0)
    }

    private fun root(id: String, vararg props: Pair<String, String>, text: String? = null) = IRComponent(
        id = id, name = id, _text = text, properties = props.map { IRProperty(it.first, Json.parseToJsonElement(it.second)) })

    @Test
    fun `the margin of the box that clears them goes into the clearance`() {
        val hr = root("hr", "Clear" to "\"BOTH\"", "MarginTop" to """{"px":8}""", "MarginBottom" to """{"px":8}""")
        val line = root("f", "FontSize" to """{"px":20}""", text = "\u05D0")
        fun margin(c: IRComponent) = c.properties.first { it.type == "MarginTop" }.data.toString()
        assertEquals("""{"px":0}""", margin(FloatDrop.cleared(hr, listOf(line))))
        // Not known to be higher than the margin, or not cleared: as it was.
        assertSame(hr, FloatDrop.cleared(hr, listOf(root("f", "Height" to """{"px":5}"""))))
        val plain = root("p", "MarginTop" to """{"px":8}""")
        assertSame(plain, FloatDrop.cleared(plain, listOf(line)))
        // In the page: behind the row, which the two floats make.
        val floats = List(2) { root("f$it", "Float" to "\"LEFT\"", "FontSize" to """{"px":20}""", text = "a") }
        val roots = RootFloatForest.rewrite(floats + hr)
        assertEquals(2, roots.size)
        assertEquals("""{"px":0}""", margin(roots[1]))
    }
}
