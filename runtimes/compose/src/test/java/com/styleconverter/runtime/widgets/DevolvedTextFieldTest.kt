package com.styleconverter.runtime.widgets

// Wave 58 (L6) — wire: the field of css-writing-modes/forms/
// number-input-vertical-overflow. Swift twin: DevolvedTextFieldTests.swift.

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

class DevolvedTextFieldTest {

    private val field = SlotComposer.compose(IRDocumentDecoder.decode(WIRE)).single()

    private fun IRComponent.word(type: String) = (properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.content

    private fun IRComponent.px(vararg types: String) = types.map { t ->
        ValueExtractors.extractDp(properties.last { it.type == t }.data)!!.value.toDouble() }

    @Test
    fun `a vertical field keeps its frame, its padding and its value`() {
        val out = DevolvedTextField.resolve(field)
        assertEquals("SOLID", out.word("BorderTopStyle"))
        assertEquals("PRE", out.word("WhiteSpace"))
        assertEquals("1".repeat(35), out._text)
        // Chrome: 21 px wide, 141.33 px tall with a 2 px frame; 2 px of padding along the line.
        assertEquals(listOf(15.0, 2.0, 1.0, 2.0), out.px("Width", "PaddingTop", "PaddingLeft", "BorderLeftWidth"))
        // The declared 10em stands as the height, and only once.
        assertEquals(field.properties.single { it.type == "InlineSize" }.data, out.properties.single { it.type == "Height" }.data)
        assertEquals(field.properties.single { it.type == "Color" }, out.properties.single { it.type == "Color" })
        assertSame(out, DevolvedTextField.resolve(out))                         // once
    }

    @Test
    fun `a horizontal field runs along its width`() {
        val out = DevolvedTextField.resolve(field.copy(properties = field.properties.filter { it.type == "Appearance" }))
        assertEquals(listOf(145.0, 15.0, 1.0, 2.0), out.px("Width", "Height", "PaddingTop", "PaddingLeft"))
    }

    @Test
    fun `a password shows dots`() {
        val out = DevolvedTextField.resolve(field.copy(attrs = field.attrs!!.copy(type = "password", value = "pass")))
        assertEquals("\u2022\u2022\u2022\u2022", out._text)
        // Without a value there is nothing to hide.
        val empty = field.copy(_text = "Your password", attrs = field.attrs!!.copy(type = "password", value = ""))
        assertEquals("Your password", DevolvedTextField.resolve(empty)._text)
    }

    @Test
    fun `a native field, a check box and any other element stay`() {
        val native = field.copy(properties = field.properties.filter { it.type != "Appearance" } +
            IRProperty("Appearance", buildJsonObject { put("type", "auto") }))
        val box = field.copy(attrs = field.attrs!!.copy(type = "checkbox"))
        for (c in listOf(native, box, field.copy(_tag = "div"))) assertSame(c, DevolvedTextField.resolve(c))
    }

    @Test
    fun `the renderer asks before it draws`() {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        assertTrue(File(requireNotNull(dir), anchor).readText().contains(".let(com.styleconverter.runtime.widgets.DevolvedTextField::resolve)"))
    }

    private companion object {
        const val WIRE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Appearance","data":{"type":"none"}},{"type":"InlineSize","data":{"original":{"v":10,"u":"EM"}}}],"meta":{"sourceTag":"input","attrs":{"type":"number","value":"11111111111111111111111111111111111"}}}]}"""
    }
}
