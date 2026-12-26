package com.styleconverter.runtime.typography.inline

// Wave 59 (lane L4) — CSS 2.1 §9.4.2: an inline box of edges only is one line high. The document is the wave58-final
// per-test IR of filter-effects/backdrop-filter-backdrop-root-clip-path-2, verbatim. Twin: EmptyInlineBoxTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.OutOfFlowOnlyBox
import com.styleconverter.runtime.typography.inline.FirstLetterLaneDocs as Docs
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EmptyInlineBoxTest {

    // Inter 16 px: round(15.5) + round(3.86) = 20.
    private val face = LoneInlineBox.Face { _, px -> 20f to px }

    private fun px(c: IRComponent, type: String) = ValueExtractors.extractDp(c.properties.last { it.type == type }.data)!!.value

    @Test fun `a box of 100 px padding stands over one line of 20 px`() {
        val root = Docs.root(CLIP_PATH_2)
        val line = EmptyInlineBox.resolve(root, emptyList(), face).children!!.single()
        val box = line.children!!.single()
        // 220 px high, and 20 px of it count: Chrome's yellow parent is 100 + 20 + 100.
        val height = px(box, "Height") + px(box, "PaddingTop") + px(box, "PaddingBottom")
        assertEquals(220f, height)
        assertEquals(20f, height + px(box, "MarginTop") + px(box, "MarginBottom"))
        assertEquals(-100f, px(box, "MarginTop"))
        assertEquals(0f, px(box, "Width"))
        assertEquals("flow_root", LineBoxChildMetrics.keyword(line.properties, "Display"))
        // The box keeps its own look and its absolute child.
        assertTrue(box.properties.any { it.type == "ClipPath" })
        assertEquals(1, box.children!!.size)
    }

    @Test fun `a box without edges, with text or with a child on the line is left alone`() {
        val root = Docs.root(CLIP_PATH_2)
        val box = root.children!!.single()
        fun same(c: IRComponent) = root.copy(children = listOf(c)).let { assertSame(it, EmptyInlineBox.resolve(it, emptyList(), face)) }
        same(box.copy(properties = box.properties.filterNot { it.type.startsWith("Padding") }))
        same(box.copy(_text = "x"))
        same(box.copy(children = listOf(box.children!!.single().let { a -> a.copy(properties = a.properties.filterNot { it.type == "Position" }) })))
        same(box.copy(properties = box.properties.filterNot { it.type == "Display" }))
    }

    /** The document's box without its edges on the given sides. */
    private fun without(vararg sides: String): IRComponent {
        val root = Docs.root(CLIP_PATH_2)
        val box = root.children!!.single()
        return root.copy(children = listOf(box.copy(properties = box.properties.filterNot { p -> sides.any { p.type == "Padding$it" } })))
    }

    @Test fun `edges above and below alone make no line and draw nothing`() {
        val box = EmptyInlineBox.resolve(without("Left", "Right"), emptyList(), face).children!!.single()
        assertEquals(0f, px(box, "Height"))
        assertEquals(0f, px(box, "Width"))
        assertTrue(box.properties.none { it.type.startsWith("Padding") || it.type == "BackgroundColor" })
        // Its absolute child is still there, and it is still the box that child is placed in.
        assertEquals(1, box.children!!.size)
        assertEquals("relative", LineBoxChildMetrics.keyword(box.properties, "Position"))
    }

    @Test fun `an absolute child the box does not hold stands before it, where the line starts, and adds no height`() {
        val root = Docs.root(CLIP_PATH_2)
        val box = root.children!!.single()
        val font = IRProperty("FontSize", Json.parseToJsonElement("""{"px":16}"""))
        val plain = box.copy(properties = box.properties.filterNot { it.type == "Position" || it.type == "ClipPath" } + font)
        val line = EmptyInlineBox.resolve(root.copy(children = listOf(plain)), emptyList(), face).children!!.single()
        // The box is pulled up by 100 px; its child must not go with it.
        val child = box.children!!.single()
        val (place, last) = line.children!!
        assertEquals(listOf(child.id, box.id), listOf(place.children!!.single().id, last.id))
        assertEquals(null, last.children)
        // Only a positioned box gives an absolute child no line of its own; this one is 0 high.
        assertTrue(OutOfFlowOnlyBox.collapses(place.properties, hasText = false, childrenOutOfFlow = listOf(true)))
        assertTrue("what the child inherits from the box", font in line.properties)
        // It is painted over the box that comes after it.
        assertTrue(place.properties.any { it.type == "ZIndex" })
        // One that is drawn over the page keeps its parents unpositioned, or it would be drawn here as well.
        val lifted = EmptyInlineBox.resolve(root.copy(children = listOf(plain)), emptyList(), face, toPage = { true })
        assertEquals(child, lifted.children!!.single().children!!.first())
    }

    @Test fun `one edge along the line makes the line, be it a margin`() {
        val left = EmptyInlineBox.resolve(without("Top", "Bottom", "Right"), emptyList(), face).children!!.single().children!!.single()
        assertEquals(20f, px(left, "Height"))
        val none = without("Top", "Bottom", "Left", "Right")
        val margin = IRProperty("MarginLeft", Json.parseToJsonElement("""{"px":30}"""))
        val moved = none.copy(children = none.children!!.map { it.copy(properties = it.properties + margin) })
        val line = EmptyInlineBox.resolve(moved, emptyList(), face).children!!.single()
        assertEquals(20f, px(line.children!!.single(), "Height"))
    }

    private companion object {
        private const val CLIP_PATH_2 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003","name":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}}]},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0-004","name":"backdrop-filter-backdrop-root-clip-path-2__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"ClipPath","data":{"type":"inset","t":{"px":-50},"r":{"px":-50},"b":{"px":-50},"l":{"px":-50}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1},"original":{"r":255,"g":0,"b":255}}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003"}},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0__0-005","name":"backdrop-filter-backdrop-root-clip-path-2__0__0__0","properties":[{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-50}},{"type":"Left","data":{"px":-50}},{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"backdrop-filter-backdrop-root-clip-path-2__0__0-004"}}]}"""
    }
}
