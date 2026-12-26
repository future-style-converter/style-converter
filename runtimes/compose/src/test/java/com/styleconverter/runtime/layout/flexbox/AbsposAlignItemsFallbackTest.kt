package com.styleconverter.runtime.layout.flexbox

// Wave 58 (lane L24, U1) — an absolute child of a flex box without insets
// stands where the only item of the line would (css-flexbox-1 §4.1), on the
// documents of the corpus.

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.word
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AbsposAlignItemsFallbackTest {

    private val dir = "abspos__flex-abspos-staticpos"
    private fun flex(name: String) = CorpusTree.parents("css-flexbox", name) { it.word("Display") == "FLEX" }
    private fun resolve(box: IRComponent) =
        AbsposAlignItemsFallback.resolve(box.properties, box.children!!.single().properties)

    @Test
    fun `align-items of the container places the child on the cross axis`() {
        // margin-003 aligns with `align-items: flex-end`; its 6 x 8 box plus a
        // margin of 3 is 9 high in a line of 2..6, so it ends 0 below the end
        // edge and starts above the start edge.
        val boxes = flex("$dir-margin-003").filter { it.word("AlignItems") != null }
        assertTrue("carriers", boxes.isNotEmpty())
        for (box in boxes) {
            val y = resolve(box).y
            assertNotNull("${box.id} ${box.word("AlignItems")}", y)
            assertNull("the old rule knew nothing", AbsposStaticPosition.resolveStatic(
                box.properties, box.children!!.single().properties).y)
            if (box.word("AlignItems") == "FLEX_END")
                assertEquals(-7.0, AbsposStaticPosition.axisOffset(9.0, 2.0, y!!), 0.0)
        }
    }

    @Test
    fun `an own align-self wins over the container`() {
        // Its children say `align-self: safe center` on the untyped channel.
        val boxes = flex("$dir-align-self-safe-001")
        assertTrue(boxes.isNotEmpty())
        for (box in boxes) {
            val container = box.properties + IRProperty("AlignItems", JsonPrimitive("FLEX_END"))
            val child = box.children!!.single().properties
            assertEquals(AbsposStaticPosition.resolveStatic(container, child),
                AbsposAlignItemsFallback.resolve(container, child))
        }
    }

    @Test
    fun `the flex loop keeps the real box, so its middle is the middle of the box`() {
        val box = CorpusTree.parents("css-flexbox", "abspos__position-absolute-007")
            .first { b -> b.word("Display") == "FLEX" && b.children!!.any { it.word("Position") == "ABSOLUTE" } }
        val child = box.children!!.first { it.word("Position") == "ABSOLUTE" }
        assertSame(child, AbsposAlignItemsFallback.owner(child, placed = true, current = null))
        // Outside the loops nothing changes.
        assertNull(AbsposAlignItemsFallback.owner(child, placed = false, current = null))
    }

    @Test
    fun `a box of auto width keeps the mount that wraps its text`() {
        val box = flex("$dir-margin-002").first()
        val child = box.children!!.single()
        assertSame(child, AbsposAlignItemsFallback.owner(child, placed = true, current = null))
        val auto = child.copy(properties = child.properties.filter { it.type != "Width" })
        assertNull(AbsposAlignItemsFallback.owner(auto, placed = true, current = null))
    }

    @Test
    fun `justify-content places a line that holds only the absolute child`() {
        // margin-002: `justify-content: flex-end`, a box of 8 in a line of 4 or
        // more, which overflows over the start edge when it does not fit.
        for (box in flex("$dir-margin-002")) {
            val places = OutOfFlowInLine.places(box.properties, box.children!!, rowAxis = true)
            assertEquals(box.id, listOf(OutOfFlowInLine.Place.SOLE_ITEM), places)
            // The box reports no width: the line gives its end, 4, and the box
            // moves back from there by its own 8.
            val out = IntArray(1)
            with(OutOfFlowInLine.horizontal(Arrangement.End, places)) {
                Density(1f).arrange(4, intArrayOf(0), LayoutDirection.Ltr, out)
            }
            assertEquals(-4.0, out[0] + AbsposStaticPosition.axisOffset(8.0, 0.0, resolve(box).x!!), 0.0)
        }
    }
}
