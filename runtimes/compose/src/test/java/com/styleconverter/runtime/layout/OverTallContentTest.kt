package com.styleconverter.runtime.layout

import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.tree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 62 — what is taller than its box hangs out of it (CSS 2.1 §11.1.1). */
class OverTallContentTest {

    private fun applies(css: String, inner: String = "") = OverTallContent.applies(tree(box("b", null, css), box("in", "b", inner, """"text":"words"""")))
    private val low = """Height={"type":"length","px":100}"""

    @Test fun `the content gets the height it wants`() {
        assertEquals(130, OverTallContent.height(room = 100, wants = 130, flat = false))
        assertEquals(100, OverTallContent.height(room = 100, wants = 60, flat = false))
        assertEquals(100, OverTallContent.height(room = 100, wants = null, flat = false))
        // `height: 0` shows its words; a box its parent left no room for stays unseen.
        assertEquals(18, OverTallContent.height(room = 0, wants = 18, flat = true))
        assertEquals(0, OverTallContent.height(room = 0, wants = 18, flat = false))
    }

    @Test fun `in a block with a height of its own`() {
        assertTrue(applies("""$low;Display="FLOW_ROOT""""))
        assertTrue(applies("""MaxHeight={"type":"length","px":40}"""))
        assertFalse(applies(""))
        // Wave 64: `height: 100%` is a height of its own too; `max-height: 50%` still is not.
        assertTrue(applies("""Height={"type":"percentage","value":100}"""))
        assertFalse(applies("""MaxHeight={"type":"percentage","value":50}"""))
        // Items shrink by rules of their own, and a share counts from the room.
        assertFalse(applies("""$low;Display="FLEX""""))
        assertFalse(applies(low, """Height={"type":"percentage","value":50}"""))
        // css-cascade/unset-val-001: the second box lies over the first by its margin.
        assertFalse(applies(low, """MarginBottom={"px":-100}"""))
        assertTrue(applies(low, """MarginBottom={"px":36}"""))
        assertTrue(applies(low, """MarginTop={"px":-10}"""))
        // The older branch counts `bottom: 0` from the room it is given.
        assertFalse(applies(low, """Position="ABSOLUTE";Bottom={"px":0}"""))
        assertTrue(applies(low, """Position="ABSOLUTE";Top={"px":4};Left={"px":0}"""))
        // A box on a path counts the steps to its parent; with one more it missed the border.
        assertFalse(applies(low, """OffsetPath={"type":"ray","angle":45}"""))
    }

    /** The call needs a device to run; its place is pinned in the source. */
    @Test fun `the renderer lays the content out with it`() {
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        assertTrue(source.contains("shown.then(com.styleconverter.runtime.layout.OverTallContent.modifier(component)) else shown"))
    }
}
