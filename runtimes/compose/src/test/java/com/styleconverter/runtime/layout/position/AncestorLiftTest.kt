package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.ContainingBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 62 — an absolute box goes to its containing block ([AncestorLift]). The rows of AncestorLiftTests.swift. */
class AncestorLiftTest {

    private fun root(json: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(json)).first()
    private fun ids(c: IRComponent) = c.children.orEmpty().map { it.id }

    @Test
    fun `a box with both insets goes to the positioned ancestor, right after the wrapper it came from`() {
        val whole = AncestorLift.resolve(root(BOTH))
        assertEquals(listOf("body", "badge", "after"), ids(whole))
        assertEquals(listOf("text"), ids(whole.children!![0]))
        assertNull(whole.children!![1].staticPlace)
        // Nothing is left to lift: the renderer asks again for the new box.
        assertSame(whole, AncestorLift.resolve(whole))
    }

    @Test
    fun `it keeps what the wrapper hands down`() {
        val badge = AncestorLift.resolve(root(BOTH)).children!![1]
        assertTrue(badge.properties.any { it.type == "Color" })
        assertEquals(listOf("""{"alpha":0.25}"""), badge.properties.filter { it.type == "Opacity" }.map { it.data.toString() })
    }

    @Test
    fun `on an axis without an inset a marker keeps the static place`() {
        val whole = AncestorLift.resolve(root(ONE))
        assertEquals(listOf("body", "badge"), ids(whole))
        val marker = whole.children!![0].children!!.single()
        assertEquals("badge" + AncestorLift.PLACE, marker.id)
        val place = whole.children!![1].staticPlace
        assertNotNull(place)
        assertSame(place, marker.staticPlace)
        assertEquals(false to true, place!!.x to place.y)
    }

    @Test
    fun `these stay where they are`() {
        // No inset at all; a positioned wrapper; a wrapper that paints as one group; fixed below a box that does not hold it.
        for (json in listOf(NONE, NEAR, MASK, FIXED)) root(json).let { assertSame(json, it, AncestorLift.resolve(it)) }
    }

    @Test
    fun `a 3D scene keeps what does not belong to it`() {
        val scene = BOTH.replaceFirst(RELATIVE, "$RELATIVE,$SPACE")
        // A box without a depth of its own leaves as in any other box.
        assertEquals(listOf("body", "badge", "after"), ids(AncestorLift.resolve(root(scene))))
        // css-transforms/3d-rendering-context-and-abspos: `translateZ` below a plain wrapper does not count in the scene.
        val moved = root(scene.replace(ABSOLUTE, "$ABSOLUTE,$DEEP"))
        assertSame(moved, AncestorLift.resolve(moved))
        // css-transforms/backface-visibility-hidden-003: the wrapper is the containing block.
        val hidden = root(scene.replace(WRAPPER, WRAPPER + BACK))
        assertSame(hidden, AncestorLift.resolve(hidden))
    }

    @Test
    fun `a transform holds fixed boxes too`() {
        val turned = FIXED.replaceFirst("""{"type":"Position","data":"RELATIVE"}""",
            """{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":3}}]}}""")
        assertEquals(listOf("body", "badge"), ids(AncestorLift.resolve(root(turned))))
    }

    @Test
    fun `behind a word the marker is a box of no size on the line`() {
        val whole = AncestorLift.resolve(root(WORDS))
        val body = whole.children!![0]
        val marker = body.children!!.single()
        assertTrue(AncestorLift.isPlace(marker))
        assertEquals("INLINE_BLOCK", ValueExtractors.extractKeyword(marker.properties.first { it.type == "Display" }.data))
        assertTrue(marker.properties.none { it.type == "Position" })
        // The line names it where the box was.
        assertEquals(listOf(null, marker.name), body.runs!!.map { it.child })
    }

    @Test
    fun `a box beside the words of its own containing block leaves a marker for the free axis`() {
        val whole = AncestorLift.resolve(root(DIRECT))
        assertEquals(listOf("dot" + AncestorLift.PLACE, "dot"), ids(whole))
        assertEquals(true to false, whole.children!![1].staticPlace!!.let { it.x to it.y })
        assertSame(whole, AncestorLift.resolve(whole))
        // With both insets no word matters.
        val both = root(DIRECT.replace(TOP, TOP + "," + TOP.replace("Top", "Left")))
        assertSame(both, AncestorLift.resolve(both))
    }

    @Test
    fun `percentages count from the padding box`() {
        val host = root(BOTH.replaceFirst("""{"type":"Position","data":"RELATIVE"}""",
            """{"type":"Position","data":"RELATIVE"},{"type":"PaddingLeft","data":{"px":10}},{"type":"PaddingTop","data":{"px":4}}"""))
        val split = AbsoluteLayer.split(AncestorLift.resolve(host))!!
        val block = split.paddingBox(ContainingBlock(widthPx = 100f, heightPx = null, absHeightPx = 50f))
        assertEquals(listOf(110f, null, 54f), listOf(block.widthPx, block.heightPx, block.absHeightPx))
    }

    private companion object {
        const val RELATIVE = """{"type":"Position","data":"RELATIVE"}"""
        const val ABSOLUTE = """{"type":"Position","data":"ABSOLUTE"}"""
        const val SPACE = """{"type":"TransformStyle","data":"PRESERVE_3D"}"""
        const val DEEP = """{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":20}}]}}"""
        const val WRAPPER = """"name":"body","properties":["""
        const val BACK = """{"type":"BackfaceVisibility","data":"HIDDEN"},"""
        const val TOP = """{"type":"Top","data":{"px":-6}}"""
        const val WORDS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[],"text":"Inbox","meta":{"runs":[{"text":"Inbox "},{"child":"dot"}]},"slot":{"parent":"card"}},{"id":"dot","name":"dot","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":4}}],"text":"9","meta":{"sourceTag":"span"},"slot":{"parent":"body"}}]}"""
        const val DIRECT = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}],"text":"Inbox","meta":{"runs":[{"text":"Inbox "},{"child":"dot"}]}},{"id":"dot","name":"dot","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-6}}],"text":"9","meta":{"sourceTag":"span"},"slot":{"parent":"card"}}]}"""
        const val BOTH = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"Opacity","data":{"alpha":0.5}}],"slot":{"parent":"card"}},{"id":"text","name":"text","properties":[],"slot":{"parent":"body"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}},{"type":"Bottom","data":{"px":6}},{"type":"Opacity","data":{"alpha":0.5}}],"slot":{"parent":"body"}},{"id":"after","name":"after","properties":[],"slot":{"parent":"card"}}]}"""
        const val ONE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}},{"type":"Width","data":{"type":"length","px":30}}],"slot":{"parent":"body"}}]}"""
        const val NONE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":30}}],"slot":{"parent":"body"}}]}"""
        const val NEAR = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}}],"slot":{"parent":"body"}}]}"""
        const val MASK = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[{"type":"MixBlendMode","data":"MULTIPLY"}],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}},{"type":"Top","data":{"px":8}}],"slot":{"parent":"body"}}]}"""
        const val FIXED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"FIXED"},{"type":"Right","data":{"px":8}},{"type":"Top","data":{"px":8}}],"slot":{"parent":"body"}}]}"""
    }
}
