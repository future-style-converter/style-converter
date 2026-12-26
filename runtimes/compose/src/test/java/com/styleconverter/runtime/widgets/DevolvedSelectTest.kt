package com.styleconverter.runtime.widgets

// Wave 58 (L6) — wire: the select of css-writing-modes/forms/
// select-appearance-none-vertical-lr.optional. Swift twin: DevolvedSelectTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DevolvedSelectTest {

    private val select = SlotComposer.compose(IRDocumentDecoder.decode(WIRE)).single()

    private fun IRComponent.word(type: String) = (properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.content

    @Test
    fun `one option shows in a box as long as the longest`() {
        val out = DevolvedSelect.resolve(select)
        assertEquals("SOLID", out.word("BorderTopStyle"))
        assertEquals("INLINE_BLOCK", out.word("Display"))
        val kids = out.children!!
        assertEquals(listOf("Option 1"), kids.map { it._text })
        // Chrome: 17 x 53 with the border; lines run down the page.
        assertEquals(listOf(51.0, 15.0), listOf("Height", "Width").map { t ->
            ValueExtractors.extractDp(out.properties.last { it.type == t }.data)!!.value.toDouble() })
        assertSame(out, DevolvedSelect.resolve(out))                            // once
    }

    @Test
    fun `the selected option and the author's own border win`() {
        val border = IRProperty("BorderTopStyle", JsonPrimitive("DASHED"))
        val chosen = select.copy(properties = select.properties + border, children = select.children!!.mapIndexed { i, o ->
            if (i == 2) o.copy(attrs = com.styleconverter.runtime.core.ir.IRAttrs(selected = true)) else o })
        val out = DevolvedSelect.resolve(chosen)
        assertEquals(listOf(border), out.properties.filter { it.type == "BorderTopStyle" })
        assertEquals("Option 3", out.children!!.single()._text)
    }

    @Test
    fun `a native, a multiple and any other box stay`() {
        val native = select.copy(properties = select.properties.filter { it.type != "Appearance" } +
            IRProperty("Appearance", buildJsonObject { put("type", "auto") }))
        val list = select.copy(attrs = com.styleconverter.runtime.core.ir.IRAttrs(multiple = true))
        val sized = select.copy(properties = select.properties + IRProperty("FontSize", JsonPrimitive("INHERIT")))
        for (c in listOf(native, list, sized, select.copy(_tag = "div"))) assertSame(c, DevolvedSelect.resolve(c))
    }

    @Test
    fun `a select that shows several rows stays`() {
        fun sized(size: String) = select.copy(attrs = com.styleconverter.runtime.core.ir.IRAttrs(size = size))
        for (size in listOf("2", " 4", "+3", "12 rows")) {
            val list = sized(size)
            assertSame(size, list, DevolvedSelect.resolve(list))
        }
        for (size in listOf("1", "0", "", "all", "-3")) assertEquals(size, 1, DevolvedSelect.resolve(sized(size)).children!!.size)
    }

    @Test
    fun `the renderer asks before it reads the children`() {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        assertTrue(File(requireNotNull(dir), anchor).readText().contains(".let(com.styleconverter.runtime.widgets.DevolvedSelect::resolve)"))
    }

    private companion object {
        const val WIRE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Appearance","data":{"type":"none"}}],"meta":{"sourceTag":"select"}},{"id":"n1","name":"n1","properties":[],"slot":{"parent":"n0"},"text":"Option 1","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n2","name":"n2","properties":[],"slot":{"parent":"n0"},"text":"Option 2","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n3","name":"n3","properties":[],"slot":{"parent":"n0"},"text":"Option 3","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n4","name":"n4","properties":[],"slot":{"parent":"n0"},"text":"Option 4","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n5","name":"n5","properties":[],"slot":{"parent":"n0"},"text":"Option 5","meta":{"sourceTag":"option"}}]}"""
    }
}
