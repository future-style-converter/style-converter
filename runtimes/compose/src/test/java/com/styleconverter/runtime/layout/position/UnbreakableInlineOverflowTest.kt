package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 (lane L4, unit U3) — the painted inline box of css-view-transitions/
 * inline-child-with-overflow-shadow (five no-break spaces at 100px in a 100px
 * box) is claimed, and the renderer mounts the modifier.
 */
class UnbreakableInlineOverflowTest {

    /** The `<span>` inside the 100px box, as the renderer receives it. */
    private fun span(doc: String): IRComponent {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode(doc))
        return roots.first { !it.children.isNullOrEmpty() }.children!!.single()
    }

    private fun claims(c: IRComponent) =
        InlineTagShrinkToFit.hugs(c, c.properties, verticalWritingMode = false) &&
            UnbreakableInlineOverflow.applies(c, c.properties)

    @Test
    fun `five no-break spaces are one unbreakable run`() = assertTrue(claims(span(SHADOW)))

    @Test
    fun `an ordinary space lets the run wrap inside its parent`() =
        assertFalse(claims(span(SHADOW.replaceFirst("\u00A0\u00A0", "a b"))))

    @Test
    fun `the block-flow width chain mounts the modifier`() {
        // A composable cannot run in this suite, so the seam is read from source.
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val source = File(dir!!, path).readText().replace(Regex("\\s+"), "")
        assertTrue(source.contains("UnbreakableInlineOverflow.applies("))
        assertTrue(source.contains("UnbreakableInlineOverflow.modifier"))
    }

    private companion object {
        const val SHADOW = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-view-transitions__inline-child-with-overflow-shadow__0-302","name":"wpt__css-view-transitions__inline-child-with-overflow-shadow__0","properties":[{"type":"ViewTransitionName","data":{"type":"none"}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.4,"g":0.2,"b":0.6},"original":{"r":102,"g":51,"b":153}}}],"meta":{"role":"body-root"}},{"id":"wpt__css-view-transitions__inline-child-with-overflow-shadow__1-303","name":"wpt__css-view-transitions__inline-child-with-overflow-shadow__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":200}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":100}},{"type":"Left","data":{"px":100}},{"type":"ViewTransitionName","data":{"type":"named","name":"target"}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},{"id":"inline-child-with-overflow-shadow__0__0-304","name":"inline-child-with-overflow-shadow__0__0","properties":[{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}},{"type":"BoxShadow","data":[{"x":{"px":-20},"y":{"px":-20},"c":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-view-transitions__inline-child-with-overflow-shadow__1-303"},"text":"     ","meta":{"sourceTag":"span"}}]}"""
    }
}
