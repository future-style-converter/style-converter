package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRMedia
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Wave 59 lane L1 — a box that is lifted to the page keeps what it inherits
 * ([HoistedInheritance]). Document: css-anchor-position/anchor-position-multicol-008
 * as the page reader writes it, without the prose line, the first inner box and
 * declarations at their initial values; the test's name in ids shortened to "t".
 */
class HoistedInheritanceTest {

    private val roots = SlotComposer.compose(IRDocumentDecoder.decode(M008))
    private val writingMode = IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL"))

    @Test
    fun `the lifted box brings the writing mode of its multicol parent along`() {
        val lifted = CanvasRootHoist.collectCanvasHoisted(roots).single()
        assertEquals("t__1__0__2", lifted.id)
        assertEquals(listOf(writingMode), lifted.properties.filter { it.type == "WritingMode" })
    }

    @Test
    fun `direction stays behind and an own declaration wins`() {
        val box = roots.single().children!!.single().children!!.last()
        assertSame(box, HoistedInheritance(listOf(IRProperty("Direction", JsonPrimitive("RTL")))).carrying(box))
        val own = box.copy(properties = box.properties + IRProperty("WritingMode", JsonPrimitive("HORIZONTAL_TB")))
        assertEquals(own.properties, HoistedInheritance(listOf(writingMode)).carrying(own).properties)
    }

    /** Wave 63: a size in `em` counts from the size around it (css-fonts-4 §2.5), which the page does not know; the bold and
     *  the slant of a tag inherit like a declared one. Same numbers as AbsposPageHoistTests.swift. */
    @Test
    fun `the lifted box keeps sizes in em and the style of tags`() {
        fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
        fun em(v: Double) = p("FontSize", """{"original":{"type":"length","original":{"v":$v,"u":"EM"}}}""")
        val twenty = p("FontSize", """{"px":20}""")
        fun box(id: String, tag: String, own: List<IRProperty>, inside: IRComponent? = null) =
            IRComponent(id = id, name = id, properties = own, children = listOfNotNull(inside), _tag = tag)
        fun lifted(root: IRProperty?, wrapper: IRProperty?, own: IRProperty? = null, tags: List<String> = listOf("div", "div", "div")) =
            CanvasRootHoist.collectCanvasHoisted(listOf(box("r", tags[0], listOfNotNull(root), box("w", tags[1], listOfNotNull(wrapper),
                box("f", tags[2], listOfNotNull(p("Position", "\"FIXED\""), p("Top", """{"px":1}"""), own)))))).single().properties
        fun size(all: List<IRProperty>) = DynamicValueResolver.fontSizePxOf(all)
        assertEquals(16f, size(lifted(twenty, em(0.8))))
        assertEquals(10f, size(lifted(twenty, null, em(0.5))))
        assertEquals(5f, size(lifted(twenty, em(0.5), em(0.5))))
        assertEquals(30f, size(lifted(twenty, null, tags = listOf("div", "h2", "span"))))
        assertEquals(30f, size(lifted(twenty, null, tags = listOf("div", "div", "h2"))))
        assertNull("nothing above says a size: the renderer knows the tag of the box", size(lifted(null, null, tags = listOf("div", "div", "h2"))))
        val bold = lifted(null, null, tags = listOf("b", "i", "span"))
        fun weight(all: List<IRProperty>) = ValueExtractors.extractFontWeight(all.last { it.type == "FontWeight" }.data)
        assertEquals(700, weight(bold))
        assertEquals("italic", ValueExtractors.extractKeyword(bold.last { it.type == "FontStyle" }.data)?.lowercase())
        assertEquals(400, weight(lifted(null, null, p("FontWeight", """{"weight":400}"""), listOf("h1", "div", "span"))))
    }

    @Test
    fun `nothing is lifted out of a box that is not there`() {
        fun p(type: String, word: String) = IRProperty(type, JsonPrimitive(word))
        val fixed = IRComponent(id = "f", name = "f", properties = listOf(p("Position", "FIXED"), IRProperty("Top", JsonPrimitive(0))))
        val none = IRComponent(id = "r", name = "r", properties = listOf(p("Display", "NONE")), children = listOf(fixed))
        assertEquals(emptyList<String>(), CanvasRootHoist.collectCanvasHoisted(listOf(none)).map { it.id })
        val shown = none.copy(media = listOf(IRMedia(query = "(min-width: 1px)", properties = listOf(p("Display", "BLOCK")))))
        assertEquals(listOf("f"), CanvasRootHoist.collectCanvasHoisted(listOf(shown)).map { it.id })
    }

    private companion object {
        const val M008 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"ColumnCount","data":1},{"type":"InlineSize","data":{"px":100}},{"type":"ColumnFill","data":"AUTO"},{"type":"BorderBlockEndWidth","data":{"px":20}},{"type":"BorderBlockEndStyle","data":"SOLID"},{"type":"BorderBlockEndColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}},{"type":"BlockSize","data":{"px":70}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":20}},{"type":"Top","data":{"px":72}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2__0","name":"t__1__0__2__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"InlineSize","data":{"px":100}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__2"}}]}"""
    }
}
