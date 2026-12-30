package com.styleconverter.runtime.core.renderer

// Wave 61 — em below a media block or a state that changes the font. Twin: LengthsInForceTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocument
import com.styleconverter.runtime.core.ir.IRMedia
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRSelector
import com.styleconverter.runtime.core.ir.IRSlot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LengthsInForceTest {

    private fun p(type: String, data: String) = IRProperty(type, Json.parseToJsonElement(data))
    private fun em(type: String, v: Double) = p(type, """{"original":{"v":$v,"u":"EM"}}""")
    private fun size(px: Int) = p("FontSize", """{"px":$px,"original":{"type":"length","px":$px}}""")
    private fun px(c: IRComponent, type: String) = (c.properties.last { it.type == type }.data as JsonObject)["px"]?.jsonPrimitive?.doubleOrNull
    private fun box(id: String, parent: String?, own: List<IRProperty>, media: List<IRMedia> = emptyList(), states: List<IRSelector> = emptyList()) =
        IRComponent(id = id, name = id, _tag = "div", properties = own, media = media, selectors = states, slot = parent?.let(::IRSlot))

    /** A parent of 20px, a child in em with a state of its own, and a grandchild. */
    private fun tree(parent: IRComponent) = SlotComposer.compose(IRDocument(components = listOf(parent,
        box("child", "top", listOf(em("PaddingLeft", 1.0), p("Width", """{"type":"expression","expr":"calc(5em + 2px)"}"""), em("LineHeight", 2.0)),
            states = listOf(IRSelector("active", listOf(em("PaddingLeft", 3.0))))),
        box("inner", "child", listOf(em("MarginLeft", 1.0), p("FontSize", """{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}"""), em("Height", 2.0)))))).single()

    private val block = IRMedia("(min-width: 100px)", listOf(size(14)))
    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun inForce(root: IRComponent) = LengthsInForce.of(root) { box -> box.media.map { it.properties } + box.selectors.filter { it.condition == "hover" }.map { it.properties } }

    @Test fun `below a block that holds em counts from its size`() {
        val top = tree(box("top", null, listOf(size(20), em("PaddingTop", 1.0)), media = listOf(block)))
        val (_, child, inner) = all(top)
        assertEquals(listOf(20.0, 102.0, 20.0, 60.0), listOf(px(child, "PaddingLeft"), px(child, "Width"), px(inner, "MarginLeft").let { it!! / 1.5 }, px(inner, "Height")))
        val held = all(inForce(top))
        // What the same tree has with the size written in.
        val written = all(tree(box("top", null, listOf(size(14), em("PaddingTop", 1.0)))))
        for (i in 1..2) assertEquals(held[i].id, written[i].properties, held[i].properties)
        assertEquals(14.0, px(held[0], "PaddingTop")!!, 0.0)
        assertEquals(42.0, (held[1].selectors.single().properties.single().data as JsonObject)["px"]!!.jsonPrimitive.doubleOrNull!!, 0.0)
        // Asked once more it is the same.
        assertEquals(held.map { it.properties }, all(inForce(held[0])).map { it.properties })
    }

    @Test fun `a state and a media block together`() {
        val top = tree(box("top", null, listOf(size(20)), media = listOf(IRMedia("(min-width: 1px)", listOf(em("PaddingLeft", 2.0)))), states = listOf(IRSelector("hover", listOf(size(30))))))
        val held = inForce(top)
        // The other block counts from the size in force too.
        assertEquals(60.0, (held.media.single().properties.single().data as JsonObject)["px"]!!.jsonPrimitive.doubleOrNull!!, 0.0)
        assertEquals(30.0, px(held.children!!.single(), "PaddingLeft")!!, 0.0)
        // Only the block without a size holds: nothing changes.
        assertSame(top, LengthsInForce.of(top) { box -> box.media.map { it.properties } })
    }

    @Test fun `a width that cqw counts from`() {
        val top = SlotComposer.compose(IRDocument(components = listOf(
            box("top", null, listOf(p("ContainerType", "\"INLINE_SIZE\""), p("Width", """{"type":"length","px":100}""")), media = listOf(IRMedia("print", listOf(p("Width", """{"type":"length","px":200}"""))))),
            box("child", "top", listOf(p("PaddingLeft", """{"original":{"v":10,"u":"CQW"}}""")))))).single()
        assertEquals(10.0, px(top.children!!.single(), "PaddingLeft")!!, 0.0)
        assertEquals(20.0, px(inForce(top).children!!.single(), "PaddingLeft")!!, 0.0)
    }

    @Test fun `other documents remember nothing`() {
        val top = tree(box("top", null, listOf(size(20)), media = listOf(IRMedia("print", listOf(em("PaddingLeft", 2.0))))))
        all(top).forEach { assertNull(it.written) }
        assertSame(top, inForce(top))
    }

    /** The unit tests draw nothing: the renderer asks, once the blocks are known, and before it reads the box. */
    @Test fun `the renderer asks`() {
        val file = generateSequence(File(System.getProperty("user.dir") ?: ".").absoluteFile) { it.parentFile }
            .map { File(it, "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt") }.first { it.isFile }
        val text = file.readText()
        val asks = text.indexOf("LengthsInForce.of(treeBox)")
        assertTrue(asks > 0 && asks < text.indexOf("val mediaProperties = if (!hasSelectorBuckets"))
    }
}
