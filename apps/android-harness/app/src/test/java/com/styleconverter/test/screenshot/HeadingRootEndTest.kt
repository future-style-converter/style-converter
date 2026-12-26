package com.styleconverter.test.screenshot

// css-text-decor/text-decoration-color: the page below its <h3> of two lines stood a
// row low. MUST FAIL with `correction` returning 0.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeadingRootEndTest {

    private fun root(tag: String?, text: String? = "text", vararg types: String) = IRComponent(
        id = "r", name = "r", _tag = tag, _text = text, properties = types.map { IRProperty(it, JsonPrimitive("x")) })

    private fun end(vararg roots: IRComponent): HeadingRootEnd? {
        val plans = roots.map { rootStackMargin(it._tag, false, false, 0f to 0f) }
        return HeadingRootEnd.of(roots.toList(), collapsedRootStackGapsPx(plans), 0)
    }

    @Test
    fun `the page below a heading goes on at the row of the exact sum`() {
        val h3 = end(root("h3"), root(null))!!
        // 18.72 + 46.8 + 18.72 = 84.24; the canvas makes 19 + 47 + 19 of it.
        assertEquals(-1, h3.correction(47))
        // One line: 60.84 px, and 19 + 23 + 19 is right.
        assertEquals(0, h3.correction(23))
        // An <h2> of css-lists/counter-list-item: 19.92 + 60 + 19.92.
        assertEquals(0, end(root("h2"), root("p"))!!.correction(60))
        // Not a number of its lines.
        assertEquals(0, h3.correction(80))
    }

    @Test
    fun `any other root keeps its height`() {
        assertNull(end(root("p"), root(null)))
        assertNull(end(root("h3", null), root(null)))
        assertNull(end(root("h3", "text", "FontSize"), root(null)))
        assertNull(end(root("h3", "text", "PaddingTop"), root(null)))
    }
}
