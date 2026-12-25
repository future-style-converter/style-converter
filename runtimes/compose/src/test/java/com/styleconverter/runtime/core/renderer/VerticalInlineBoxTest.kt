package com.styleconverter.runtime.core.renderer

// Wave 57 (L6 U1) — wire: css-writing-modes/inline-box-border-vlr-001, whole.
// Swift twin: VerticalInlineBoxTests.swift (which also rasters it).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalInlineBoxTest {

    private val root: IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$WIRE]}""")).single()

    /** Every box of the page that holds text itself. */
    private fun leaves(c: IRComponent = root): List<IRComponent> =
        c.children.orEmpty().flatMap(::leaves) + listOfNotNull(c.takeIf { !it._text.isNullOrEmpty() })

    private fun bordered() = leaves().single { l -> l.properties.any { it.type == "BorderLeftWidth" } }

    @Test
    fun `a bare vertical line does not fill the page`() {
        // Both lines of the page: the first one stretched its box to 316 px.
        assertEquals(2, leaves().size)
        leaves().forEach {
            assertTrue(VerticalInlineBox.hugsLine(it, verticalWritingMode = true))
            assertFalse(VerticalInlineBox.hugsLine(it, verticalWritingMode = false))
        }
        // A box with boxes in it keeps the old rule.
        assertFalse(VerticalInlineBox.hugsLine(root, verticalWritingMode = true))
    }

    @Test
    fun `the side border of an inline box stays outside its vertical line`() {
        val band = VerticalInlineBox.overhang(bordered(), verticalWritingMode = true)!!
        assertEquals(20f, band.left.value, 0f)
        assertEquals(0f, band.right.value, 0f)
        // In a horizontal line the same border lies ON the line and counts.
        assertNull(VerticalInlineBox.overhang(bordered(), verticalWritingMode = false))
        // A block's border sizes its block axis.
        assertNull(VerticalInlineBox.overhang(bordered().copy(_tag = "p"), verticalWritingMode = true))
        // No band, no change to the modifier chain.
        val plain = leaves().single { it !== bordered() && it.properties.none { p -> p.type == "BorderLeftWidth" } }
        assertNull(VerticalInlineBox.overhang(plain, verticalWritingMode = true))
    }

    @Test
    fun `the renderer asks both questions`() {
        // A composable cannot run here, so the two call sites are pinned as text.
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir), anchor).readText()
        val asked = source.indexOf("!VerticalInlineBox.hugsLine(component, verticalWm) &&")
        assertTrue(asked in 1 until source.indexOf("                !hugsText)\n                Modifier.fillMaxWidth()\n"))
        assertTrue(source.contains("if (composedWpt) VerticalInlineBox.overhang(component, verticalWm) else null)"))
    }

    private companion object {
        const val WIRE = """{"id":"a","name":"a","properties":[{"type":"MarginTop","data":{"px":20}},{"type":"MarginRight","data":{"px":20}},{"type":"MarginBottom","data":{"px":20}},{"type":"MarginLeft","data":{"px":20}},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"MinHeight","data":{"type":"length","px":568}},{"type":"BoxSizing","data":"BORDER_BOX"}],"meta":{"role":"body-root"}},
{"id":"b","name":"b","properties":[{"type":"MarginBottom","data":{"original":{"v":2,"u":"EM"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}}],"slot":{"parent":"a"},"meta":{"role":"ws-after"}},
{"id":"c","name":"c","properties":[],"slot":{"parent":"b"},"text":"a"},
{"id":"d","name":"d","properties":[{"type":"MarginBottom","data":{"original":{"v":2,"u":"EM"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}}],"slot":{"parent":"a"}},
{"id":"e","name":"e","properties":[],"slot":{"parent":"d"}},
{"id":"f","name":"f","properties":[{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"e"},"text":"a","meta":{"sourceTag":"span"}}"""
    }
}
