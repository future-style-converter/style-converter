package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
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
        assertSame(box, HoistedInheritance.carrying(box, listOf(IRProperty("Direction", JsonPrimitive("RTL")))))
        val own = box.copy(properties = box.properties + IRProperty("WritingMode", JsonPrimitive("HORIZONTAL_TB")))
        assertEquals(own.properties, HoistedInheritance.carrying(own, listOf(writingMode)).properties)
    }

    private companion object {
        const val M008 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"ColumnCount","data":1},{"type":"InlineSize","data":{"px":100}},{"type":"ColumnFill","data":"AUTO"},{"type":"BorderBlockEndWidth","data":{"px":20}},{"type":"BorderBlockEndStyle","data":"SOLID"},{"type":"BorderBlockEndColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}},{"type":"BlockSize","data":{"px":70}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":20}},{"type":"Top","data":{"px":72}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2__0","name":"t__1__0__2__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"InlineSize","data":{"px":100}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__2"}}]}"""
    }
}
