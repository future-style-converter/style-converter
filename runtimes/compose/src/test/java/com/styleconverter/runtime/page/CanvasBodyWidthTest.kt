package com.styleconverter.runtime.page

// Wave 57 lane L7 (U1-body-width) — a px `width` on the body sizes the box its
// top-level blocks are laid out in. Same rows as the web harness's
// CanvasBodyWidth.test.tsx and the SwiftUI runtime's CanvasBodyWidthTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasBodyWidthTest {

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private val box = IRComponent(id = "c", name = "c")

    /** The document's roots: the corpus body with [extra] declarations, then a box. */
    private fun roots(vararg extra: IRProperty, without: String = ""): List<IRComponent> {
        val own = Json.parseToJsonElement(BODY_300).jsonObject.getValue("properties").jsonArray
            .map { it.jsonObject }.map { IRProperty(it.getValue("type").jsonPrimitive.content, it.getValue("data")) }
        return listOf(IRComponent(id = "b", name = "b", role = "body-root",
            properties = own.filter { it.type != without } + extra), box)
    }

    @Test
    fun `the content is laid out in the body's width`() =
        assertEquals(300f, resolveComposedCanvasBodyWidthPx(roots())!!, 0f)

    @Test
    fun `only a concrete px width counts`() {
        assertNull(resolveComposedCanvasBodyWidthPx(emptyList()))
        assertNull(resolveComposedCanvasBodyWidthPx(roots(without = "Width")))
        assertNull(resolveComposedCanvasBodyWidthPx(
            roots(prop("MaxWidth", """{"type":"length","px":700}"""), without = "Width")))
        assertNull(resolveComposedCanvasBodyWidthPx(roots(prop("Width", """{"original":{"v":10,"u":"EM"}}"""))))
    }

    @Test
    fun `a body that holds its children keeps its own box`() =
        assertNull(resolveComposedCanvasBodyWidthPx(roots().take(1).map { it.copy(children = listOf(box)) }))

    @Test
    fun `a table body is sized by the table`() =
        assertNull(resolveComposedCanvasBodyWidthPx(roots(prop("Display", "\"TABLE_CELL\""))))

    @Test
    fun `the padding comes out of the width unless content-box`() {
        val pad = arrayOf(prop("PaddingLeft", """{"px":40}"""), prop("PaddingRight", """{"px":10}"""))
        assertEquals(250f, resolveComposedCanvasBodyWidthPx(roots(*pad))!!, 0f)
        assertEquals(300f, resolveComposedCanvasBodyWidthPx(
            roots(*pad, prop("BoxSizing", "\"CONTENT_BOX\"")))!!, 0f)
    }

    @Test
    fun `the canvas lays its flow out in it and resolves percentages against it`() {
        val page = "runtimes/compose/src/main/java/com/styleconverter/runtime/page"
        val source = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, page) }.first { it.exists() }
            .let { File(it, "StylePageValues.kt").readText() + File(it, "StylePageFlow.kt").readText() }
        assertTrue(source.contains(".canvasBodyWidth(canvasBodyWidthPx)\n        .then(turns.shownBy(turns.BODY))) {"))
        assertTrue(source.contains("widthPx = layout.flowWidth.value"))
    }

    private companion object {
        /** css-break block-max-height-001 root 0, verbatim (run wave57-open; name shortened). */
        const val BODY_300 = """{"id":"t__0-203","name":"t__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["monospace"]},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Width","data":{"type":"length","px":300}}],"meta":{"role":"body-root"}}"""
    }
}
