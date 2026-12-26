package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L43) — css-break-3 §5.4: an inline box that the clamp cuts in its middle goes on behind the clamp, so it
// has no end edge on the clamped line. On the document of css-overflow/line-clamp/block-ellipsis-004.
// Twin: ClampSliceTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.inline.FirstLetterLaneDocs as Docs
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClampSliceTest {

    private fun span(c: IRComponent) = c.children!!.first { it._tag == "span" }
    private fun types(c: IRComponent) = c.properties.map { it.type }.toSet()
    private val root = Docs.root(Docs.blockEllipsis004)
    private val whole = span(root)

    @Test fun `a box cut by the clamp has no end edge`() {
        val cut = span(ClampCut.resolve(root, emptyList(), 358f))
        assertEquals("Line 3", cut._text)
        val found = types(cut)
        // The right side is where the box breaks: nothing of it is left.
        assertFalse("BorderRightStyle" in found)
        assertFalse("BorderRightWidth" in found)
        assertFalse("BorderRightColor" in found)
        // The three other sides are the box's own.
        assertTrue("BorderLeftStyle" in found)
        assertTrue("BorderTopStyle" in found)
        assertTrue("BorderBottomStyle" in found)
    }

    @Test fun `a box that ends on the line keeps its end edge`() {
        // Only spaces behind the cut: they hang, the box ends here.
        assertEquals(types(whole), types(ClampSlice.open(whole, whole, false, "  ", breaks = false)))
        // A character behind the cut: the box goes on.
        assertFalse("BorderRightStyle" in types(ClampSlice.open(whole, whole, false, " Line 4", breaks = false)))
    }

    @Test fun `clone and right-to-left keep the edge`() {
        val cloned = whole.copy(properties = whole.properties + IRProperty("BoxDecorationBreak", JsonPrimitive("clone")))
        assertEquals(types(cloned), types(ClampSlice.open(cloned, cloned, false, "x", breaks = false)))
        val rtl = whole.copy(properties = whole.properties + IRProperty("Direction", JsonPrimitive("rtl")))
        assertEquals(types(rtl), types(ClampSlice.open(rtl, rtl, false, "x", breaks = false)))
    }

    @Test fun `a break as the last thing closes the box`() {
        // The end tag stands in front of the cut: Chrome 155 draws all four sides.
        val doc = Docs.blockEllipsis004.replace(""""text":"Line 3 Line 4"""", """"text":"Line 3"""")
            .replace(""",{"text":" Line 4"}]""", "]")
            .replace("""{"child":"n3"}]""", """{"child":"n3"},{"text":"Line 4"}]""")
        val cut = span(ClampCut.resolve(Docs.root(doc), emptyList(), 358f))
        assertEquals("Line 3", cut._text)
        assertTrue("BorderRightStyle" in types(cut))
    }

    @Test fun `an inherited right-to-left keeps the right edge`() {
        // The direction of an ancestor counts like a declared one: the broken edge is not the right one.
        val cut = span(ClampCut.resolve(root, listOf(IRProperty("Direction", JsonPrimitive("rtl"))), 358f))
        assertEquals("Line 3", cut._text)
        assertTrue("BorderRightStyle" in types(cut))
    }
}
